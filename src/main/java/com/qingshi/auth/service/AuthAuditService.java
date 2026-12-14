package com.qingshi.auth.service;

import com.qingshi.auth.entity.AuthAuditLog;
import com.qingshi.auth.mapper.AuthAuditLogMapper;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthAuditService {

    private final AuthAuditLogMapper authAuditLogMapper;
    private final LoginSecurityService loginSecurityService;

    public void record(User operator, String action, Long targetId, String detail,
                       HttpServletRequest request) {
        AuthAuditLog auditLog = new AuthAuditLog();
        auditLog.setOperatorId(operator.getId());
        auditLog.setAction(action);
        auditLog.setTargetType("AUTH_APPLY");
        auditLog.setTargetId(targetId);
        auditLog.setDetail(detail);
        auditLog.setIpAddress(loginSecurityService.clientIp(request));
        authAuditLogMapper.insert(auditLog);
    }
}
