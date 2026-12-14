package com.qingshi.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.admin.dto.AdminCategoryRequest;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.item.dto.CategoryDTO;
import com.qingshi.item.entity.Category;
import com.qingshi.item.entity.Item;
import com.qingshi.item.mapper.CategoryMapper;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminCategoryService {

    private static final String ENABLED = "ENABLED";
    private static final String DISABLED = "DISABLED";

    private final AdminService adminService;
    private final CategoryMapper categoryMapper;
    private final ItemMapper itemMapper;
    private final AdminOperationLogService operationLogService;
    private final InputSafetyService inputSafetyService;

    @Transactional(readOnly = true)
    public List<CategoryDTO> list(User currentUser) {
        adminService.requireAdmin(currentUser);
        List<Category> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .orderByAsc(Category::getSortOrder)
                        .orderByAsc(Category::getId)
        );
        return categories == null
                ? List.of()
                : categories.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CategoryDTO getById(User currentUser, Long id) {
        adminService.requireAdmin(currentUser);
        return toDto(requireExisting(id));
    }

    @Transactional
    public CategoryDTO create(User currentUser, AdminCategoryRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "分类参数不能为空");
        }
        Long parentId = request.getParentId() == null ? 0L : request.getParentId();
        validateParent(null, parentId);
        String name = normalizeRequiredText(request.getName(), "分类名称", 64);
        String iconUrl = normalizeOptionalText(request.getIconUrl(), "分类图标地址", 512);
        inputSafetyService.assertSafeText(name, "分类名称");
        inputSafetyService.assertSafeText(iconUrl, "分类图标地址");
        assertSiblingNameUnique(parentId, name, null);

        Category category = new Category();
        category.setParentId(parentId);
        category.setName(name);
        category.setIconUrl(iconUrl);
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        category.setStatus(normalizeStatus(request.getStatus(), ENABLED));
        category.setCreatedAt(LocalDateTime.now());
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(409, "同级分类名称已存在");
        }
        operationLogService.record(
                currentUser,
                "CATEGORY_CREATE",
                "CATEGORY",
                category.getId(),
                "parentId=" + parentId + ", name=" + name + ", status=" + category.getStatus()
        );
        return toDto(category);
    }

    @Transactional
    public CategoryDTO update(User currentUser, Long id, AdminCategoryRequest request) {
        adminService.requireAdmin(currentUser);
        if (request == null) {
            throw new BusinessException(400, "分类参数不能为空");
        }
        Category existing = requireExisting(id);
        Long parentId = request.getParentId() == null
                ? existing.getParentId()
                : request.getParentId();
        validateParent(id, parentId);
        String name = normalizeRequiredText(request.getName(), "分类名称", 64);
        String iconUrl = request.getIconUrl() == null
                ? existing.getIconUrl()
                : normalizeOptionalText(request.getIconUrl(), "分类图标地址", 512);
        inputSafetyService.assertSafeText(name, "分类名称");
        inputSafetyService.assertSafeText(iconUrl, "分类图标地址");
        assertSiblingNameUnique(parentId, name, id);

        String status = request.getStatus() == null
                ? existing.getStatus()
                : normalizeStatus(request.getStatus(), ENABLED);
        Category update = new Category();
        update.setId(id);
        update.setParentId(parentId);
        update.setName(name);
        update.setIconUrl(iconUrl);
        update.setSortOrder(request.getSortOrder() == null
                ? existing.getSortOrder()
                : request.getSortOrder());
        update.setStatus(status);
        try {
            categoryMapper.updateById(update);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(409, "同级分类名称已存在");
        }

        Category updated = categoryMapper.selectById(id);
        operationLogService.record(
                currentUser,
                "CATEGORY_UPDATE",
                "CATEGORY",
                id,
                "parentId=" + parentId + ", name=" + name + ", status=" + status
        );
        return toDto(updated == null ? update : updated);
    }

    @Transactional
    public void delete(User currentUser, Long id) {
        adminService.requireAdmin(currentUser);
        Category existing = requireExisting(id);
        Long itemCount = itemMapper.selectCount(new LambdaQueryWrapper<Item>()
                .eq(Item::getCategoryId, id));
        Long childCount = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, id));

        if ((itemCount != null && itemCount > 0) || (childCount != null && childCount > 0)) {
            Category update = new Category();
            update.setId(id);
            update.setStatus(DISABLED);
            categoryMapper.updateById(update);
            operationLogService.record(
                    currentUser,
                    "CATEGORY_DISABLE",
                    "CATEGORY",
                    id,
                    "被引用或存在子分类，执行逻辑停用；itemCount=" + itemCount
                            + ", childCount=" + childCount
            );
            return;
        }

        categoryMapper.deleteById(id);
        operationLogService.record(
                currentUser,
                "CATEGORY_DELETE",
                "CATEGORY",
                id,
                "分类未被引用，执行物理删除；name=" + existing.getName()
        );
    }

    private Category requireExisting(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(404, "分类不存在");
        }
        return category;
    }

    private void validateParent(Long categoryId, Long parentId) {
        if (parentId == null || parentId < 0) {
            throw new BusinessException(400, "parentId 不能小于 0");
        }
        if (parentId == 0) {
            return;
        }
        if (categoryId != null && categoryId.equals(parentId)) {
            throw new BusinessException(400, "分类不能作为自己的父分类");
        }

        Set<Long> visited = new HashSet<>();
        Long cursor = parentId;
        while (cursor != null && cursor != 0) {
            if (!visited.add(cursor) || visited.size() > 64) {
                throw new BusinessException(400, "分类层级存在循环引用");
            }
            Category parent = categoryMapper.selectById(cursor);
            if (parent == null) {
                throw new BusinessException(404, "父分类不存在");
            }
            if (categoryId != null && categoryId.equals(parent.getId())) {
                throw new BusinessException(400, "分类层级不能形成循环");
            }
            cursor = parent.getParentId();
        }
    }

    private void assertSiblingNameUnique(Long parentId, String name, Long excludeId) {
        LambdaQueryWrapper<Category> query = new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, parentId)
                .eq(Category::getName, name);
        if (excludeId != null) {
            query.ne(Category::getId, excludeId);
        }
        Long count = categoryMapper.selectCount(query);
        if (count != null && count > 0) {
            throw new BusinessException(409, "同级分类名称已存在");
        }
    }

    private String normalizeStatus(String value, String defaultStatus) {
        if (value == null || value.isBlank()) {
            return defaultStatus;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!ENABLED.equals(normalized) && !DISABLED.equals(normalized)) {
            throw new BusinessException(400, "分类状态仅支持 ENABLED 或 DISABLED");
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

    private CategoryDTO toDto(Category category) {
        CategoryDTO dto = new CategoryDTO();
        dto.setId(category.getId());
        dto.setParentId(category.getParentId());
        dto.setName(category.getName());
        dto.setIconUrl(category.getIconUrl());
        dto.setSortOrder(category.getSortOrder());
        dto.setStatus(category.getStatus());
        dto.setCreatedAt(category.getCreatedAt());
        return dto;
    }
}
