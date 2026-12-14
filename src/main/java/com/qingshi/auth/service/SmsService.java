package com.qingshi.auth.service;

import com.qingshi.auth.config.SmsProperties;
import com.qingshi.auth.domain.SmsPurpose;
import com.qingshi.auth.dto.SmsCodeResponse;
import com.qingshi.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class SmsService {

    private static final String CODE_KEY_PREFIX = "sms:code:";
    private static final String COOLDOWN_KEY_PREFIX = "sms:cooldown:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate stringRedisTemplate;
    private final SmsProperties properties;

    public SmsCodeResponse send(String phone, String purpose) {
        String cooldownKey = cooldownKey(phone, purpose);
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", Duration.ofSeconds(properties.getSendCooldownSeconds()));
        if (!Boolean.TRUE.equals(acquired)) {
            throw new BusinessException(42902, "验证码发送过于频繁，请稍后再试");
        }
        if (!properties.isMock()) {
            stringRedisTemplate.delete(cooldownKey);
            throw new BusinessException(50003, "短信供应商尚未配置，请启用 sms.mock");
        }

        String code = properties.getMockCode();
        if (code == null || code.isBlank()) {
            code = String.format("%06d", RANDOM.nextInt(1_000_000));
        }
        stringRedisTemplate.opsForValue().set(
                codeKey(phone, purpose),
                code,
                Duration.ofSeconds(properties.getCodeExpirationSeconds()));
        return new SmsCodeResponse(true, properties.getCodeExpirationSeconds(), code);
    }

    public void verify(String phone, String purpose, String code) {
        String stored = stringRedisTemplate.opsForValue().get(codeKey(phone, purpose));
        if (stored == null || !stored.equals(code)) {
            throw new BusinessException(40103, "短信验证码错误或已过期");
        }
        stringRedisTemplate.delete(codeKey(phone, purpose));
    }

    private String codeKey(String phone, String purpose) {
        if (SmsPurpose.LOGIN.equals(purpose)) {
            return CODE_KEY_PREFIX + phone;
        }
        return CODE_KEY_PREFIX + purpose + ":" + phoneHash(phone);
    }

    private String cooldownKey(String phone, String purpose) {
        return COOLDOWN_KEY_PREFIX + purpose + ":" + phoneHash(phone);
    }

    private String phoneHash(String phone) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(phone.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                builder.append(String.format("%02x", item));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
