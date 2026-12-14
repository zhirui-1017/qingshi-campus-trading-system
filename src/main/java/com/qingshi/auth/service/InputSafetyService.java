package com.qingshi.auth.service;

import com.qingshi.common.BusinessException;
import org.springframework.stereotype.Service;

@Service
public class InputSafetyService {

    public void assertSafeText(String value, String fieldName) {
        if (value == null) {
            return;
        }
        if (value.indexOf('<') >= 0 || value.indexOf('>') >= 0
                || value.toLowerCase().contains("javascript:")) {
            throw new BusinessException(400, fieldName + "包含不安全字符");
        }
    }
}
