package com.qingshi.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.admin.dto.AdminCampusRequest;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.item.dto.CampusDTO;
import com.qingshi.item.entity.Campus;
import com.qingshi.item.entity.Item;
import com.qingshi.item.mapper.CampusMapper;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminCampusService {

    private static final String ENABLED = "ENABLED";
    private static final String DISABLED = "DISABLED";

    private final AdminService adminService;
    private final CampusMapper campusMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final AdminOperationLogService operationLogService;
    private final InputSafetyService inputSafetyService;

    @Transactional(readOnly = true)
    public List<CampusDTO> list(User currentUser) {
        adminService.requireAdmin(currentUser);
        List<Campus> campuses = campusMapper.selectList(
                new LambdaQueryWrapper<Campus>()
                        .orderByAsc(Campus::getSortOrder)
                        .orderByAsc(Campus::getId)
        );
        return campuses == null
                ? List.of()
                : campuses.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CampusDTO getById(User currentUser, Long id) {
        adminService.requireAdmin(currentUser);
        return toDto(requireExisting(id));
    }

    @Transactional
    public CampusDTO create(User currentUser, AdminCampusRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "校区参数不能为空");
        }
        String name = normalizeRequiredText(request.getName(), "校区名称", 64);
        inputSafetyService.assertSafeText(name, "校区名称");
        assertNameUnique(name, null);

        Campus campus = new Campus();
        campus.setName(name);
        campus.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        campus.setStatus(normalizeStatus(request.getStatus(), ENABLED));
        campus.setCreatedAt(LocalDateTime.now());
        try {
            campusMapper.insert(campus);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(409, "校区名称已存在");
        }
        operationLogService.record(
                currentUser,
                "CAMPUS_CREATE",
                "CAMPUS",
                campus.getId(),
                "name=" + name + ", status=" + campus.getStatus()
        );
        return toDto(campus);
    }

    @Transactional
    public CampusDTO update(User currentUser, Long id, AdminCampusRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "校区参数不能为空");
        }
        Campus existing = requireExisting(id);
        String name = normalizeRequiredText(request.getName(), "校区名称", 64);
        inputSafetyService.assertSafeText(name, "校区名称");
        assertNameUnique(name, id);
        String status = request.getStatus() == null
                ? existing.getStatus()
                : normalizeStatus(request.getStatus(), ENABLED);

        Campus update = new Campus();
        update.setId(id);
        update.setName(name);
        update.setSortOrder(request.getSortOrder() == null
                ? existing.getSortOrder()
                : request.getSortOrder());
        update.setStatus(status);
        try {
            campusMapper.updateById(update);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(409, "校区名称已存在");
        }
        Campus updated = campusMapper.selectById(id);
        operationLogService.record(
                currentUser,
                "CAMPUS_UPDATE",
                "CAMPUS",
                id,
                "name=" + name + ", status=" + status
        );
        return toDto(updated == null ? update : updated);
    }

    @Transactional
    public void delete(User currentUser, Long id) {
        adminService.requireAdmin(currentUser);
        Campus existing = requireExisting(id);
        Long itemCount = itemMapper.selectCount(new LambdaQueryWrapper<Item>()
                .eq(Item::getCampusId, id));
        Long userCount = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getCampusId, id));

        if ((itemCount != null && itemCount > 0) || (userCount != null && userCount > 0)) {
            Campus update = new Campus();
            update.setId(id);
            update.setStatus(DISABLED);
            campusMapper.updateById(update);
            operationLogService.record(
                    currentUser,
                    "CAMPUS_DISABLE",
                    "CAMPUS",
                    id,
                    "被引用，执行逻辑停用；itemCount=" + itemCount + ", userCount=" + userCount
            );
            return;
        }

        campusMapper.deleteById(id);
        operationLogService.record(
                currentUser,
                "CAMPUS_DELETE",
                "CAMPUS",
                id,
                "校区未被引用，执行物理删除；name=" + existing.getName()
        );
    }

    private Campus requireExisting(Long id) {
        Campus campus = campusMapper.selectById(id);
        if (campus == null) {
            throw new BusinessException(404, "校区不存在");
        }
        return campus;
    }

    private void assertNameUnique(String name, Long excludeId) {
        LambdaQueryWrapper<Campus> query = new LambdaQueryWrapper<Campus>()
                .eq(Campus::getName, name);
        if (excludeId != null) {
            query.ne(Campus::getId, excludeId);
        }
        Long count = campusMapper.selectCount(query);
        if (count != null && count > 0) {
            throw new BusinessException(409, "校区名称已存在");
        }
    }

    private String normalizeStatus(String value, String defaultStatus) {
        if (value == null || value.isBlank()) {
            return defaultStatus;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!ENABLED.equals(normalized) && !DISABLED.equals(normalized)) {
            throw new BusinessException(400, "校区状态仅支持 ENABLED 或 DISABLED");
        }
        return normalized;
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

    private CampusDTO toDto(Campus campus) {
        CampusDTO dto = new CampusDTO();
        dto.setId(campus.getId());
        dto.setName(campus.getName());
        dto.setStatus(campus.getStatus());
        dto.setSortOrder(campus.getSortOrder());
        dto.setCreatedAt(campus.getCreatedAt());
        return dto;
    }
}
