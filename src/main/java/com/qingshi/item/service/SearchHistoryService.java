package com.qingshi.item.service;

import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchHistoryService {

    private static final String KEY_PREFIX = "item:search:history:";
    private static final int MAX_HISTORY_SIZE = 10;
    private static final Duration HISTORY_TTL = Duration.ofDays(30);

    private final StringRedisTemplate stringRedisTemplate;

    public void record(User currentUser, String keyword) {
        if (currentUser == null || currentUser.getId() == null || keyword == null || keyword.isBlank()) {
            return;
        }
        String normalized = keyword.trim();
        String key = key(currentUser.getId());
        try {
            stringRedisTemplate.opsForList().remove(key, 0, normalized);
            stringRedisTemplate.opsForList().leftPush(key, normalized);
            stringRedisTemplate.opsForList().trim(key, 0, MAX_HISTORY_SIZE - 1);
            stringRedisTemplate.expire(key, HISTORY_TTL);
        } catch (RuntimeException exception) {
            log.warn("Failed to record item search history for user {}", currentUser.getId(), exception);
        }
    }

    public List<String> list(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return List.of();
        }
        try {
            List<String> history = stringRedisTemplate.opsForList().range(key(currentUser.getId()), 0, MAX_HISTORY_SIZE - 1);
            return history == null ? List.of() : history;
        } catch (RuntimeException exception) {
            log.warn("Failed to read item search history for user {}", currentUser.getId(), exception);
            return List.of();
        }
    }

    public void clear(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return;
        }
        try {
            stringRedisTemplate.delete(key(currentUser.getId()));
        } catch (RuntimeException exception) {
            log.warn("Failed to clear item search history for user {}", currentUser.getId(), exception);
        }
    }

    private String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
