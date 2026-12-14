package com.qingshi.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SmsCodeResponse {

    private boolean sent;
    private long expiresIn;
    private String mockCode;
}
