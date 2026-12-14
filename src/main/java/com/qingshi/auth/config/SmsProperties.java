package com.qingshi.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "sms")
public class SmsProperties {

    private boolean mock = true;
    private String mockCode = "123456";
    private long codeExpirationSeconds = 300;
    private long sendCooldownSeconds = 60;
}
