package com.qingshi.auth.service;

import com.qingshi.auth.config.SmsProperties;
import com.qingshi.auth.domain.SmsPurpose;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmsServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void loginCodeUsesPhoneKeyAndConfiguredMockCode() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class))).thenReturn(true);

        SmsProperties properties = new SmsProperties();
        properties.setMock(true);
        properties.setMockCode("123456");
        properties.setCodeExpirationSeconds(300);
        SmsService service = new SmsService(redisTemplate, properties);

        service.send("13800138000", SmsPurpose.LOGIN);

        verify(valueOperations).set(
                "sms:code:13800138000",
                "123456",
                Duration.ofSeconds(300)
        );

        when(valueOperations.get("sms:code:13800138000")).thenReturn("123456");
        service.verify("13800138000", SmsPurpose.LOGIN, "123456");

        verify(redisTemplate).delete("sms:code:13800138000");
        assertThat(properties.getMockCode()).isEqualTo("123456");
    }
}
