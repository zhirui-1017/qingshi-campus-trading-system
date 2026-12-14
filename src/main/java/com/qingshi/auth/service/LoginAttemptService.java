package com.qingshi.auth.service;

import com.qingshi.auth.exception.LoginAttemptLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final String KEY_PREFIX = "login:fail:";

    private final StringRedisTemplate stringRedisTemplate;

    public void assertNotBlocked(String subject) {
        String value = stringRedisTemplate.opsForValue().get(key(subject));
        if (value != null && parseCount(value) >= MAX_ATTEMPTS) {
            throw new LoginAttemptLimitException();
        }
    }

    public long recordFailure(String subject) {
        String key = key(subject);
        Long failures = stringRedisTemplate.opsForValue().increment(key);
        stringRedisTemplate.expire(key, WINDOW);
        if (failures == null) {
            throw new IllegalStateException("Redis INCR returned null for key " + key);
        }
        return failures;
    }

    public void clearFailures(String subject) {
        stringRedisTemplate.delete(key(subject));
    }

    public String phoneSubject(String phone) {
        return "phone:" + sha256(phone);
    }

    private String key(String subject) {
        return KEY_PREFIX + subject;
    }

    private long parseCount(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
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
