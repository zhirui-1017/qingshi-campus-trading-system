package com.qingshi.admin.service;

import com.qingshi.admin.entity.AdminOperationLog;
import com.qingshi.admin.mapper.AdminOperationLogMapper;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AdminOperationLogService {

    private static final int MAX_DETAIL_LENGTH = 1000;

    private final AdminOperationLogMapper adminOperationLogMapper;

    public void record(User operator, String action, String targetType, Long targetId, String detail) {
        AdminOperationLog log = new AdminOperationLog();
        log.setOperatorId(operator.getId());
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(truncate(detail, MAX_DETAIL_LENGTH));
        log.setCreatedAt(LocalDateTime.now());
        adminOperationLogMapper.insert(log);
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
