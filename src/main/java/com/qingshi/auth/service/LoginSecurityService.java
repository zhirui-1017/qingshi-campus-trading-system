package com.qingshi.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.auth.dto.LoginRecordDTO;
import com.qingshi.auth.entity.LoginRecord;
import com.qingshi.auth.mapper.LoginRecordMapper;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LoginSecurityService {

    private final LoginRecordMapper loginRecordMapper;

    public boolean isAbnormalLogin(User user, String ipAddress) {
        LoginRecord lastSuccess = loginRecordMapper.selectOne(new LambdaQueryWrapper<LoginRecord>()
                .eq(LoginRecord::getUserId, user.getId())
                .eq(LoginRecord::getSuccess, true)
                .orderByDesc(LoginRecord::getLoginAt)
                .last("LIMIT 1"));
        return lastSuccess != null
                && lastSuccess.getIpAddress() != null
                && !lastSuccess.getIpAddress().equals(ipAddress);
    }

    public void recordSuccess(User user, String loginType, boolean risk, HttpServletRequest request) {
        LoginRecord record = baseRecord(user, loginType, true, request);
        record.setRiskFlag(risk);
        loginRecordMapper.insert(record);
    }

    public void recordFailure(User user, String loginType, String reason, HttpServletRequest request) {
        if (user == null) {
            return;
        }
        LoginRecord record = baseRecord(user, loginType, false, request);
        record.setRiskFlag(false);
        record.setFailureReason(truncate(reason, 255));
        loginRecordMapper.insert(record);
    }

    public List<LoginRecordDTO> list(User user, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return loginRecordMapper.selectList(new LambdaQueryWrapper<LoginRecord>()
                        .eq(LoginRecord::getUserId, user.getId())
                        .orderByDesc(LoginRecord::getLoginAt)
                        .last("LIMIT " + safeLimit))
                .stream()
                .map(this::toDto)
                .toList();
    }

    public String clientIp(HttpServletRequest request) {
        return truncate(request.getRemoteAddr(), 64);
    }

    private LoginRecord baseRecord(User user, String loginType, boolean success, HttpServletRequest request) {
        LoginRecord record = new LoginRecord();
        record.setUserId(user.getId());
        record.setLoginType(loginType);
        record.setSuccess(success);
        record.setIpAddress(clientIp(request));
        record.setUserAgent(truncate(request.getHeader("User-Agent"), 512));
        return record;
    }

    private LoginRecordDTO toDto(LoginRecord record) {
        LoginRecordDTO dto = new LoginRecordDTO();
        dto.setId(record.getId());
        dto.setLoginType(record.getLoginType());
        dto.setSuccess(record.getSuccess());
        dto.setRiskFlag(record.getRiskFlag());
        dto.setIpAddress(record.getIpAddress());
        dto.setUserAgent(record.getUserAgent());
        dto.setFailureReason(record.getFailureReason());
        dto.setLoginAt(record.getLoginAt());
        return dto;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
