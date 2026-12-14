package com.qingshi.user.controller;

import com.qingshi.auth.dto.LoginRecordDTO;
import com.qingshi.auth.service.AuthService;
import com.qingshi.user.entity.User;
import com.qingshi.user.service.UserProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserProfileControllerTest {

    private AuthService authService;
    private MockMvc mockMvc;
    private User currentUser;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        UserProfileService userProfileService = mock(UserProfileService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new UserProfileController(authService, userProfileService)
        ).build();
        currentUser = new User();
        currentUser.setId(7L);
        when(authService.currentUser(any(HttpServletRequest.class))).thenReturn(currentUser);
    }

    @Test
    void changePasswordIsAvailableUnderUserPasswordPath() throws Exception {
        mockMvc.perform(put("/api/user/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"oldpass123","newPassword":"newpass123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(authService).changePassword(
                eq(currentUser),
                any(),
                any(HttpServletRequest.class)
        );
    }

    @Test
    void loginLogsAreAvailableUnderUserLoginLogsPath() throws Exception {
        LoginRecordDTO loginRecord = new LoginRecordDTO();
        loginRecord.setLoginType("PHONE_CODE");
        loginRecord.setSuccess(true);
        loginRecord.setLoginAt(LocalDateTime.of(2026, 12, 14, 21, 0));
        when(authService.loginRecords(currentUser, 5)).thenReturn(List.of(loginRecord));

        mockMvc.perform(get("/api/user/login-logs").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].loginType").value("PHONE_CODE"))
                .andExpect(jsonPath("$.data[0].success").value(true));
    }
}
