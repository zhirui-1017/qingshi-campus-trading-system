package com.qingshi.admin.service;

import com.qingshi.admin.dto.AdminDTO;
import com.qingshi.admin.dto.AdminOverviewDTO;
import com.qingshi.admin.entity.Admin;
import com.qingshi.admin.mapper.AdminMapper;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.common.BusinessException;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminMapper adminMapper;

    public void requireAdmin(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
        if (!UserRole.ADMIN.equals(currentUser.getRole())) {
            throw new AuthForbiddenException("仅管理员可执行该操作");
        }
    }

    public AdminOverviewDTO getOverview(User currentUser) {
        requireAdmin(currentUser);
        AdminOverviewDTO overview = adminMapper.selectOverview();
        if (overview == null) {
            overview = new AdminOverviewDTO();
        }
        if (overview.getCompletedAmount() == null) {
            overview.setCompletedAmount(BigDecimal.ZERO);
        }
        return overview;
    }

    public AdminDTO getById(Long id) {
        Admin admin = adminMapper.selectById(id);
        if (admin == null) {
            throw new BusinessException(404, "管理员记录不存在");
        }
        AdminDTO dto = new AdminDTO();
        dto.setId(admin.getId());
        dto.setUserId(admin.getUserId());
        dto.setCreatedAt(admin.getCreatedAt());
        return dto;
    }
}
