package com.qingshi.item.service;

import com.qingshi.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SearchHistoryServiceTest {

    @Test
    void recordDeduplicatesAndListsLatestTenKeywords() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(redisTemplate.opsForList()).thenReturn(listOperations);
        when(listOperations.range("item:search:history:1", 0, 9))
                .thenReturn(List.of("教材", "耳机"));
        SearchHistoryService service = new SearchHistoryService(redisTemplate);
        User user = new User();
        user.setId(1L);

        service.record(user, " 教材 ");
        List<String> history = service.list(user);
        service.clear(user);

        verify(listOperations).remove("item:search:history:1", 0, "教材");
        verify(listOperations).leftPush("item:search:history:1", "教材");
        verify(listOperations).trim("item:search:history:1", 0, 9);
        verify(redisTemplate).expire("item:search:history:1", Duration.ofDays(30));
        assertThat(history).containsExactly("教材", "耳机");
        verify(redisTemplate).delete("item:search:history:1");
    }
}
