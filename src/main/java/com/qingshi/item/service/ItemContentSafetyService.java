package com.qingshi.item.service;

import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.common.BusinessException;
import com.qingshi.item.config.ItemAuditProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ItemContentSafetyService {

    private final InputSafetyService inputSafetyService;
    private final ItemAuditProperties auditProperties;

    public void assertBasicSafeText(String value, String fieldName) {
        inputSafetyService.assertSafeText(value, fieldName);
    }

    public void assertProductText(String value, String fieldName) {
        assertBasicSafeText(value, fieldName);
        if (value == null || value.isBlank()) {
            return;
        }

        String normalized = value.toLowerCase(Locale.ROOT);
        List<String> sensitiveWords = auditProperties.getSensitiveWords();
        if (sensitiveWords == null) {
            return;
        }
        for (String sensitiveWord : sensitiveWords) {
            if (sensitiveWord == null || sensitiveWord.isBlank()) {
                continue;
            }
            if (normalized.contains(sensitiveWord.trim().toLowerCase(Locale.ROOT))) {
                throw new BusinessException(400, fieldName + "包含敏感内容");
            }
        }
    }

    public void assertUserGeneratedText(String value, String fieldName) {
        assertProductText(value, fieldName);
    }
}
