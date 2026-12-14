package com.qingshi.auth.service;

import com.qingshi.auth.config.WechatProperties;
import com.qingshi.auth.dto.WechatSessionResponse;
import com.qingshi.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Service
public class WechatService {

    private final WechatProperties properties;
    private final RestClient restClient;

    public WechatService(WechatProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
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

        String url = UriComponentsBuilder.fromUriString(properties.getJscode2sessionUrl())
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

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
