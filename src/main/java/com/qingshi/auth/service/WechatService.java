package com.qingshi.auth.service;

import com.qingshi.auth.config.WechatProperties;
import com.qingshi.auth.dto.WechatSessionResponse;
import com.qingshi.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
public class WechatService {

    private static final String DEFAULT_JSCODE2SESSION_URL =
            "https://api.weixin.qq.com/sns/jscode2session";
    private static final String DEFAULT_ACCESS_TOKEN_URL =
            "https://api.weixin.qq.com/cgi-bin/token";
    private static final String DEFAULT_SUBSCRIBE_MESSAGE_URL =
            "https://api.weixin.qq.com/cgi-bin/message/subscribe/send";
    private static final String TOKEN_CACHE_PREFIX = "wechat:access_token:";
    private static final DateTimeFormatter MESSAGE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final WechatProperties properties;
    private final RestClient restClient;
    private final StringRedisTemplate stringRedisTemplate;

    public WechatService(
            WechatProperties properties,
            RestClient.Builder restClientBuilder,
            StringRedisTemplate stringRedisTemplate) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public String exchangeOpenid(String code) {
        if (properties.isMock()) {
            String mockOpenid = "mock_" + code;
            if (mockOpenid.length() > 128) {
                throw new BusinessException(400, "微信 openid 长度超出数据库限制");
            }
            return mockOpenid;
        }
        if (isBlank(properties.getAppid()) || isBlank(properties.getSecret())) {
            throw new BusinessException(50001, "微信登录参数未配置");
        }

        String url = UriComponentsBuilder.fromUriString(
                        defaultIfBlank(properties.getJscode2sessionUrl(), DEFAULT_JSCODE2SESSION_URL))
                .queryParam("appid", properties.getAppid())
                .queryParam("secret", properties.getSecret())
                .queryParam("js_code", code)
                .queryParam("grant_type", "authorization_code")
                .build()
                .encode()
                .toUriString();

        try {
            WechatSessionResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(WechatSessionResponse.class);
            if (response == null || isBlank(response.getOpenid())) {
                String errorMessage = response == null ? "empty response" : response.getErrmsg();
                log.warn("WeChat jscode2session failed: errcode={}, errmsg={}",
                        response == null ? null : response.getErrcode(), errorMessage);
                throw new BusinessException(40102, "微信登录凭证无效或已过期");
            }
            if (response.getOpenid().length() > 128) {
                throw new BusinessException(400, "微信 openid 长度超出数据库限制");
            }
            return response.getOpenid();
        } catch (BusinessException exception) {
            throw exception;
        } catch (RestClientException exception) {
            log.error("WeChat jscode2session request failed", exception);
            throw new BusinessException(502, "微信登录服务暂不可用");
        }
    }

    public void sendSubscribeMessage(String openid, String conversationName, String messagePreview) {
        if (isBlank(openid) || isBlank(properties.getSubscribeMessageTemplateId())) {
            return;
        }
        String conversation = truncate(defaultIfBlank(conversationName, "青拾校园闲置交易"), 20);
        String preview = truncate(defaultIfBlank(messagePreview, "您有一条新消息"), 20);
        if (properties.isMock()) {
            log.info("Mock WeChat subscribe message: openid={}, conversation={}, preview={}",
                    openid, conversation, preview);
            return;
        }
        if (isBlank(properties.getAppid()) || isBlank(properties.getSecret())) {
            log.warn("Skip WeChat subscribe message because appid or secret is not configured");
            return;
        }

        try {
            String accessToken = getAccessToken();
            String url = UriComponentsBuilder.fromUriString(
                            defaultIfBlank(properties.getSubscribeMessageUrl(), DEFAULT_SUBSCRIBE_MESSAGE_URL))
                    .queryParam("access_token", accessToken)
                    .build()
                    .encode()
                    .toUriString();

            Map<String, Object> data = new LinkedHashMap<>();
            putTemplateValue(data, properties.getSubscribeConversationField(), conversation);
            putTemplateValue(data, properties.getSubscribeContentField(), preview);
            putTemplateValue(data, properties.getSubscribeTimeField(),
                    MESSAGE_TIME_FORMAT.format(LocalDateTime.now()));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("touser", openid);
            payload.put("template_id", properties.getSubscribeMessageTemplateId().trim());
            if (!isBlank(properties.getSubscribeMessagePage())) {
                payload.put("page", properties.getSubscribeMessagePage().trim());
            }
            payload.put("lang", "zh_CN");
            payload.put("data", data);

            restClient.post()
                    .uri(url)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception exception) {
            // Message persistence must not fail because an external subscription push failed.
            log.warn("WeChat subscribe message failed: openid={}, reason={}",
                    openid, exception.getMessage());
        }
    }

    private String getAccessToken() {
        String appid = properties.getAppid();
        String cacheKey = TOKEN_CACHE_PREFIX + appid;
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);
        if (!isBlank(cached)) {
            return cached;
        }

        String url = UriComponentsBuilder.fromUriString(
                        defaultIfBlank(properties.getAccessTokenUrl(), DEFAULT_ACCESS_TOKEN_URL))
                .queryParam("grant_type", "client_credential")
                .queryParam("appid", appid)
                .queryParam("secret", properties.getSecret())
                .build()
                .encode()
                .toUriString();
        Map<String, Object> response = restClient.get()
                .uri(url)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        Object tokenValue = response == null ? null : response.get("access_token");
        if (tokenValue == null || isBlank(String.valueOf(tokenValue))) {
            throw new BusinessException(502, "获取微信接口凭证失败");
        }
        String accessToken = String.valueOf(tokenValue);
        long expiresIn = parseLong(response.get("expires_in"), 7200L);
        long cacheSeconds = Math.max(60L, expiresIn - 300L);
        stringRedisTemplate.opsForValue()
                .set(cacheKey, accessToken, Duration.ofSeconds(cacheSeconds));
        return accessToken;
    }

    private void putTemplateValue(Map<String, Object> data, String field, String value) {
        if (!isBlank(field)) {
            data.put(field.trim(), Map.of("value", value));
        }
    }

    private long parseLong(Object value, long fallback) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private String truncate(String value, int maxLength) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength);
    }

    private String defaultIfBlank(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
