package com.qingshi.report.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.admin.service.AdminOperationLogService;
import com.qingshi.admin.service.AdminService;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.report.domain.ReportAction;
import com.qingshi.report.domain.ReportStatus;
import com.qingshi.report.domain.ReportTargetType;
import com.qingshi.report.dto.HandleReportRequest;
import com.qingshi.report.dto.ReportDTO;
import com.qingshi.report.dto.SubmitReportRequest;
import com.qingshi.report.entity.Report;
import com.qingshi.report.mapper.ReportMapper;
import com.qingshi.user.entity.Conversation;
import com.qingshi.user.entity.Message;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.ConversationMapper;
import com.qingshi.user.mapper.MessageMapper;
import com.qingshi.user.mapper.UserMapper;
import com.qingshi.user.service.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ReportService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EVIDENCE_URLS = 3;
    private static final int MAX_URL_LENGTH = 512;
    private static final int WARN_CREDIT_PENALTY = -10;
    private static final Pattern EVIDENCE_URL_PATTERN =
            Pattern.compile("^(https?://\\S+|/(?:api/)?uploads/\\S+)$");

    private final ReportMapper reportMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final MessageMapper messageMapper;
    private final ConversationMapper conversationMapper;
    private final ObjectMapper objectMapper;
    private final CreditService creditService;
    private final AdminService adminService;
    private final AdminOperationLogService operationLogService;
    private final InputSafetyService inputSafetyService;

    @Transactional
    public ReportDTO submit(User currentUser, SubmitReportRequest request) {
        requireAuthenticated(currentUser);
        if (request == null) {
            throw new BusinessException(400, "举报参数不能为空");
        }
        ReportTargetType targetType = ReportTargetType.parse(request.getTargetType());
        if (request.getTargetId() == null || request.getTargetId() <= 0) {
            throw new BusinessException(400, "举报对象 ID 必须大于 0");
        }
        String reason = normalizeRequiredText(request.getReason(), "举报原因", 128);
        String description = normalizeRequiredText(request.getDescription(), "举报说明", 1000);
        inputSafetyService.assertSafeText(reason, "举报原因");
        inputSafetyService.assertSafeText(description, "举报说明");
        List<String> evidenceUrls = normalizeEvidenceUrls(request.getEvidenceUrls());

        TargetContext target = inspectTargetForSubmit(
                targetType,
                request.getTargetId(),
                currentUser
        );

        Report report = new Report();
        report.setReporterId(currentUser.getId());
        report.setTargetType(targetType.name());
        report.setTargetId(request.getTargetId());
        report.setCampusId(target.campusId());
        report.setReason(reason);
        report.setDescription(description);
        report.setEvidenceUrls(serializeEvidenceUrls(evidenceUrls));
        report.setStatus(ReportStatus.PENDING.name());
        report.setCreatedAt(LocalDateTime.now());
        reportMapper.insert(report);
        return toDto(report);
    }

    @Transactional(readOnly = true)
    public PageResult<ReportDTO> listMine(User currentUser, Integer page, Integer size) {
        requireAuthenticated(currentUser);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);
        LambdaQueryWrapper<Report> query = new LambdaQueryWrapper<Report>()
                .eq(Report::getReporterId, currentUser.getId())
                .orderByDesc(Report::getCreatedAt)
                .orderByDesc(Report::getId);
        return queryPage(pageNumber, pageSize, query);
    }

    @Transactional(readOnly = true)
    public PageResult<ReportDTO> listForAdmin(
            User currentUser,
            String status,
            Integer page,
            Integer size) {
        adminService.requireAdmin(currentUser);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);
        LambdaQueryWrapper<Report> query = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            query.eq(Report::getStatus, ReportStatus.parse(status).name());
        }
        query.orderByDesc(Report::getCreatedAt)
                .orderByDesc(Report::getId);
        return queryPage(pageNumber, pageSize, query);
    }

    @Transactional
    public ReportDTO handle(User currentUser, Long reportId, HandleReportRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "举报处理参数不能为空");
        }
        ReportAction action = ReportAction.parse(request.getAction());
        String reason = normalizeRequiredText(request.getReason(), "处理结果", 1000);
        inputSafetyService.assertSafeText(reason, "处理结果");

        Report report = reportMapper.selectByIdForUpdate(reportId);
        if (report == null) {
            throw new BusinessException(404, "举报记录不存在");
        }
        if (!ReportStatus.PENDING.name().equals(report.getStatus())) {
            throw new BusinessException(409, "该举报已处理，请勿重复操作");
        }

        TargetContext target = resolveLinkedTarget(report);
        LocalDateTime now = LocalDateTime.now();
        switch (action) {
            case IGNORE -> {
                // Ignore only closes the report; no linked entity is changed.
            }
            case WARN, LIMIT -> applyCreditPenalty(
                    target.relatedUserId(),
                    action,
                    reason,
                    report.getId()
            );
            case TAKEDOWN -> applyItemTakedown(
                    target.relatedItemId(),
                    reason,
                    currentUser,
                    now
            );
            case BAN -> applyUserBan(
                    target.relatedUserId(),
                    reason,
                    currentUser,
                    now
            );
        }

        report.setStatus(ReportStatus.HANDLED.name());
        report.setHandleAction(action.name());
        report.setHandleResult(reason);
        report.setHandlerId(currentUser.getId());
        report.setHandledAt(now);
        reportMapper.updateById(report);

        operationLogService.record(
                currentUser,
                "REPORT_" + action.name(),
                "REPORT",
                reportId,
                "targetType=" + report.getTargetType()
                        + ", targetId=" + report.getTargetId()
                        + ", action=" + action.name()
                        + ", reason=" + reason
        );
        return toDto(report);
    }

    private TargetContext inspectTargetForSubmit(
            ReportTargetType targetType,
            Long targetId,
            User reporter) {
        if (targetType == ReportTargetType.ITEM) {
            Item item = itemMapper.selectById(targetId);
            if (item == null) {
                throw new BusinessException(404, "被举报商品不存在");
            }
            if (Objects.equals(item.getSellerId(), reporter.getId())) {
                throw new BusinessException(400, "不能举报自己发布的商品");
            }
            return new TargetContext(
                    item.getSellerId(),
                    item.getId(),
                    firstNonNull(item.getCampusId(), reporter.getCampusId())
            );
        }
        if (targetType == ReportTargetType.USER) {
            User targetUser = userMapper.selectById(targetId);
            if (targetUser == null) {
                throw new BusinessException(404, "被举报用户不存在");
            }
            if (Objects.equals(targetUser.getId(), reporter.getId())) {
                throw new BusinessException(400, "不能举报自己");
            }
            return new TargetContext(
                    targetUser.getId(),
                    null,
                    firstNonNull(targetUser.getCampusId(), reporter.getCampusId())
            );
        }

        Message message = messageMapper.selectById(targetId);
        if (message == null) {
            throw new BusinessException(404, "被举报消息不存在");
        }
        if (Objects.equals(message.getSenderId(), reporter.getId())) {
            throw new BusinessException(400, "不能举报自己发送的消息");
        }
        Long relatedItemId = null;
        Long campusId = reporter.getCampusId();
        Conversation conversation = conversationMapper.selectById(message.getConversationId());
        if (conversation != null) {
            relatedItemId = conversation.getItemId();
            Item item = relatedItemId == null ? null : itemMapper.selectById(relatedItemId);
            if (item != null) {
                campusId = firstNonNull(item.getCampusId(), campusId);
            }
        }
        return new TargetContext(message.getSenderId(), relatedItemId, campusId);
    }

    private TargetContext resolveLinkedTarget(Report report) {
        ReportTargetType targetType = ReportTargetType.parse(report.getTargetType());
        if (targetType == ReportTargetType.ITEM) {
            Item item = itemMapper.selectById(report.getTargetId());
            if (item == null) {
                return new TargetContext(null, null, report.getCampusId());
            }
            return new TargetContext(item.getSellerId(), item.getId(), item.getCampusId());
        }
        if (targetType == ReportTargetType.USER) {
            User user = userMapper.selectById(report.getTargetId());
            if (user == null) {
                return new TargetContext(null, null, report.getCampusId());
            }
            return new TargetContext(user.getId(), null, user.getCampusId());
        }

        Message message = messageMapper.selectById(report.getTargetId());
        if (message == null) {
            return new TargetContext(null, null, report.getCampusId());
        }
        Long relatedItemId = null;
        Long campusId = report.getCampusId();
        Conversation conversation = conversationMapper.selectById(message.getConversationId());
        if (conversation != null) {
            relatedItemId = conversation.getItemId();
            Item item = relatedItemId == null ? null : itemMapper.selectById(relatedItemId);
            if (item != null) {
                campusId = firstNonNull(item.getCampusId(), campusId);
            }
        }
        return new TargetContext(message.getSenderId(), relatedItemId, campusId);
    }

    private void applyCreditPenalty(
            Long targetUserId,
            ReportAction action,
            String reason,
            Long reportId) {
        if (targetUserId == null) {
            throw new BusinessException(409, "举报对象关联用户不存在，无法执行该处理");
        }
        String creditReason = truncate(
                "举报处理[" + action.name() + "]：" + reason,
                255
        );
        creditService.changeScore(targetUserId, WARN_CREDIT_PENALTY, creditReason, reportId);
    }

    private void applyItemTakedown(
            Long itemId,
            String reason,
            User currentUser,
            LocalDateTime now) {
        if (itemId == null) {
            throw new BusinessException(409, "该举报未关联可下架商品，无法执行 TAKEDOWN");
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new BusinessException(404, "关联商品不存在，无法执行 TAKEDOWN");
        }
        String auditReason = truncate("举报处理：" + reason, 512);
        itemMapper.updateAuditState(
                itemId,
                ItemStatus.VIOLATION,
                "REJECTED",
                auditReason,
                currentUser.getId(),
                now
        );
    }

    private void applyUserBan(
            Long targetUserId,
            String reason,
            User currentUser,
            LocalDateTime now) {
        if (targetUserId == null) {
            throw new BusinessException(409, "举报对象关联用户不存在，无法执行 BAN");
        }
        User targetUser = userMapper.selectById(targetUserId);
        if (targetUser == null) {
            throw new BusinessException(404, "关联用户不存在，无法执行 BAN");
        }
        if (Objects.equals(targetUser.getId(), currentUser.getId())
                || UserRole.ADMIN.equals(targetUser.getRole())) {
            throw new BusinessException(409, "不能封禁当前管理员或其他管理员账号");
        }

        User update = new User();
        update.setId(targetUserId);
        update.setStatus("DISABLED");
        update.setStatusReason(truncate(reason, 512));
        update.setStatusUpdatedBy(currentUser.getId());
        update.setStatusUpdatedAt(now);
        userMapper.updateById(update);
    }

    private List<String> normalizeEvidenceUrls(List<String> evidenceUrls) {
        if (evidenceUrls == null || evidenceUrls.isEmpty()) {
            return List.of();
        }
        if (evidenceUrls.size() > MAX_EVIDENCE_URLS) {
            throw new BusinessException(400, "证据图片最多上传 " + MAX_EVIDENCE_URLS + " 张");
        }
        List<String> normalized = new ArrayList<>(evidenceUrls.size());
        for (String evidenceUrl : evidenceUrls) {
            if (evidenceUrl == null || evidenceUrl.isBlank()) {
                throw new BusinessException(400, "证据图片地址不能为空");
            }
            String value = evidenceUrl.trim();
            if (value.length() > MAX_URL_LENGTH) {
                throw new BusinessException(400, "证据图片地址不能超过 " + MAX_URL_LENGTH + " 个字符");
            }
            if (!EVIDENCE_URL_PATTERN.matcher(value).matches()) {
                throw new BusinessException(400, "证据图片地址必须为 HTTP/HTTPS URL 或系统上传地址");
            }
            inputSafetyService.assertSafeText(value, "证据图片地址");
            normalized.add(value);
        }
        return normalized;
    }

    private PageResult<ReportDTO> queryPage(
            int pageNumber,
            int pageSize,
            LambdaQueryWrapper<Report> query) {
        Page<Report> pageResult = reportMapper.selectPage(
                new Page<>(pageNumber, pageSize),
                query
        );
        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }
        List<ReportDTO> records = pageResult.getRecords() == null
                ? List.of()
                : pageResult.getRecords().stream().map(this::toDto).toList();
        return PageResult.of(
                records,
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    private ReportDTO toDto(Report report) {
        ReportDTO dto = new ReportDTO();
        dto.setId(report.getId());
        dto.setReporterId(report.getReporterId());
        dto.setTargetType(report.getTargetType());
        dto.setTargetId(report.getTargetId());
        dto.setCampusId(report.getCampusId());
        dto.setReason(report.getReason());
        dto.setDescription(report.getDescription());
        dto.setEvidenceUrls(deserializeEvidenceUrls(report.getEvidenceUrls()));
        dto.setStatus(report.getStatus());
        dto.setHandleAction(report.getHandleAction());
        dto.setHandlerId(report.getHandlerId());
        dto.setHandleResult(report.getHandleResult());
        dto.setHandledAt(report.getHandledAt());
        dto.setCreatedAt(report.getCreatedAt());
        return dto;
    }

    private String serializeEvidenceUrls(List<String> evidenceUrls) {
        try {
            return objectMapper.writeValueAsString(evidenceUrls);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize report evidence URLs", exception);
        }
    }

    private List<String> deserializeEvidenceUrls(String evidenceUrls) {
        if (evidenceUrls == null || evidenceUrls.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(evidenceUrls);
            if (node.isArray()) {
                List<String> values = new ArrayList<>();
                node.forEach(element -> {
                    if (element.isTextual()) {
                        values.add(element.asText());
                    }
                });
                return values;
            }
            if (node.isTextual()) {
                return List.of(node.asText());
            }
            return List.of(evidenceUrls);
        } catch (JsonProcessingException exception) {
            return List.of(evidenceUrls);
        }
    }

    private Long firstNonNull(Long first, Long second) {
        return first != null ? first : second;
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }

    private int normalizePage(Integer page) {
        if (page == null) {
            return 1;
        }
        if (page < 1) {
            throw new BusinessException(400, "页码必须大于 0");
        }
        return page;
    }

    private int normalizeSize(Integer size) {
        if (size == null) {
            return DEFAULT_PAGE_SIZE;
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(400, "每页数量必须在 1 到 " + MAX_PAGE_SIZE + " 之间");
        }
        return size;
    }

    private record TargetContext(Long relatedUserId, Long relatedItemId, Long campusId) {
    }
}
