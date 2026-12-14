package com.qingshi.admin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.qingshi.admin.dto.AdjustCreditRequest;
import com.qingshi.admin.dto.UpdateUserStatusRequest;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.common.PageResult;
import com.qingshi.user.converter.UserConverter;
import com.qingshi.user.dto.UserDTO;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import com.qingshi.user.service.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String ACTIVE = "ACTIVE";
    private static final String DISABLED = "DISABLED";

    private final AdminService adminService;
    private final UserMapper userMapper;
    private final UserConverter userConverter;
    private final CreditService creditService;
    private final AdminOperationLogService operationLogService;
    private final InputSafetyService inputSafetyService;

    @Transactional(readOnly = true)
    public PageResult<UserDTO> list(
            User currentUser,
            String keyword,
            String status,
            Integer page,
            Integer size) {
        adminService.requireAdmin(currentUser);
        String normalizedKeyword = normalizeOptionalText(keyword, "关键词", 64);
        String normalizedStatus = normalizeOptionalStatus(status);
        int pageNumber = normalizePage(page);
        int pageSize = normalizeSize(size);

        Page<User> pageResult = userMapper.searchAdmin(
                new Page<>(pageNumber, pageSize),
                escapeLike(normalizedKeyword),
                normalizedStatus
        );
        if (pageResult == null) {
            return PageResult.of(List.of(), 0, pageNumber, pageSize);
        }
        List<UserDTO> records = pageResult.getRecords() == null
                ? List.of()
                : pageResult.getRecords().stream().map(userConverter::toDto).toList();
        return PageResult.of(
                records,
                pageResult.getTotal(),
                pageResult.getCurrent() > 0 ? pageResult.getCurrent() : pageNumber,
                pageResult.getSize() > 0 ? pageResult.getSize() : pageSize
        );
    }

    @Transactional
    public UserDTO adjustCredit(
            User currentUser,
            Long userId,
            AdjustCreditRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null || request.getDelta() == null) {
            throw new BusinessException(400, "信用分变动值不能为空");
        }
        if (request.getDelta() == 0) {
            throw new BusinessException(400, "信用分变动值不能为 0");
        }
        if (request.getDelta() < -200 || request.getDelta() > 200) {
            throw new BusinessException(400, "单次信用分调整必须在 -200 到 200 之间");
        }
        String reason = normalizeRequiredText(request.getReason(), "调整原因", 255);
        inputSafetyService.assertSafeText(reason, "调整原因");

        int actualDelta = creditService.changeScore(userId, request.getDelta(), reason, null);
        User updated = userMapper.selectById(userId);
        if (updated == null) {
            throw new BusinessException(404, "用户不存在");
        }
        operationLogService.record(
                currentUser,
                "USER_CREDIT_ADJUST",
                "USER",
                userId,
                "requestedDelta=" + request.getDelta()
                        + ", actualDelta=" + actualDelta
                        + ", reason=" + reason
        );
        return userConverter.toDto(updated);
    }

    @Transactional
    public UserDTO updateStatus(
            User currentUser,
            Long userId,
            UpdateUserStatusRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "用户状态不能为空");
        }
        String status = normalizeRequiredStatus(request.getStatus());
        User target = userMapper.selectById(userId);
        if (target == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (DISABLED.equals(status)
                && (userId.equals(currentUser.getId()) || UserRole.ADMIN.equals(target.getRole()))) {
            throw new BusinessException(409, "不能封禁当前管理员或其他管理员账号");
        }

        String reason = normalizeOptionalText(request.getReason(), "状态变更原因", 512);
        if (reason == null) {
            reason = DISABLED.equals(status) ? "管理员封禁" : "管理员解封";
        }
        inputSafetyService.assertSafeText(reason, "状态变更原因");

        User update = new User();
        update.setId(userId);
        update.setStatus(status);
        update.setStatusReason(reason);
        update.setStatusUpdatedBy(currentUser.getId());
        update.setStatusUpdatedAt(LocalDateTime.now());
        userMapper.updateById(update);

        operationLogService.record(
                currentUser,
                "USER_STATUS_UPDATE",
                "USER",
                userId,
                "status=" + status + ", reason=" + reason
        );
        return userConverter.toDto(userMapper.selectById(userId));
    }

    private String normalizeOptionalStatus(String value) {
        String normalized = normalizeOptionalText(value, "用户状态", 20);
        if (normalized == null) {
            return null;
        }
        String upper = normalized.toUpperCase(Locale.ROOT);
        if (!ACTIVE.equals(upper) && !DISABLED.equals(upper)) {
            throw new BusinessException(400, "status 仅支持 ACTIVE 或 DISABLED");
        }
        return upper;
    }

    private String normalizeRequiredStatus(String value) {
        String normalized = normalizeOptionalStatus(value);
        if (normalized == null) {
            throw new BusinessException(400, "用户状态不能为空");
        }
        return normalized;
    }

    private String normalizeOptionalText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new BusinessException(400, fieldName + "不能超过 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        String normalized = normalizeOptionalText(value, fieldName, maxLength);
        if (normalized == null) {
            throw new BusinessException(400, fieldName + "不能为空");
        }
        return normalized;
    }

    private String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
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
}
