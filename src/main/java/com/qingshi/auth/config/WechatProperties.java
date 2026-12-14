package com.qingshi.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "wechat")
public class WechatProperties {

    private String appid;
    private String secret;
    private boolean mock;
    private String jscode2sessionUrl;
    private String accessTokenUrl;
    private String subscribeMessageUrl;
    private String subscribeMessageTemplateId;
    private String subscribeMessagePage;
    private String subscribeConversationField = "thing1";
    private String subscribeContentField = "thing2";
    private String subscribeTimeField = "time3";
}
