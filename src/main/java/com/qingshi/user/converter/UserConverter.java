package com.qingshi.user.converter;

import com.qingshi.user.dto.UserDTO;
import com.qingshi.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserConverter {

    public UserDTO toDto(User user) {
        if (user == null) {
            return null;
        }
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setStudentNo(maskStudentNo(user.getStudentNo()));
        dto.setRealName(user.getRealName());
        dto.setCampusEmail(maskEmail(user.getCampusEmail()));
        dto.setNickname(user.getNickname());
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setPhone(maskPhone(user.getPhone()));
        dto.setGrade(user.getGrade());
        dto.setDepartment(user.getDepartment());
        dto.setCampusId(user.getCampusId());
        dto.setDeliveryLocation(user.getDeliveryLocation());
        dto.setBio(user.getBio());
        dto.setAuthStatus(user.getAuthStatus());
        dto.setCreditScore(user.getCreditScore());
        dto.setRole(user.getRole());
        dto.setStatus(user.getStatus());
        dto.setStatusReason(user.getStatusReason());
        dto.setStatusUpdatedBy(user.getStatusUpdatedBy());
        dto.setStatusUpdatedAt(user.getStatusUpdatedAt());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setUpdatedAt(user.getUpdatedAt());
        return dto;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 8) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.isBlank()) {
            return studentNo;
        }
        if (studentNo.length() <= 4) {
            return "****";
        }
        return studentNo.substring(0, Math.min(4, studentNo.length() - 2))
                + "****"
                + studentNo.substring(studentNo.length() - 2);
    }

    private String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.substring(0, 1) + "***" + email.substring(at);
    }
}
