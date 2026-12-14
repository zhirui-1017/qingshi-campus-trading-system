package com.qingshi.auth.dto;

import com.qingshi.user.dto.UserDTO;
import lombok.Data;

@Data
public class LoginResponse {

    private String token;
    private String tokenType;
    private long expiresIn;
    private String riskWarning;
    private UserDTO user;
}
