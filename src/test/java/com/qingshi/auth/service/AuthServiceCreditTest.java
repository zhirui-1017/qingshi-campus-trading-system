package com.qingshi.auth.service;

import com.qingshi.auth.config.SmsProperties;
import com.qingshi.auth.domain.AuthApplyStatus;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.entity.AuthApply;
import com.qingshi.auth.mapper.AuthApplyMapper;
import com.qingshi.user.converter.UserConverter;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import com.qingshi.user.service.CreditService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceCreditTest {

    @Mock
    private UserMapper userMapper;
    @Mock
    private AuthApplyMapper authApplyMapper;
    @Mock
    private UserConverter userConverter;
    @Mock
    private WechatService wechatService;
    @Mock
    private TokenService tokenService;
    @Mock
    private LoginAttemptService loginAttemptService;
    @Mock
    private LoginSecurityService loginSecurityService;
    @Mock
    private SmsService smsService;
    @Mock
    private AuthAuditService authAuditService;
    @Mock
    private InputSafetyService inputSafetyService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private CreditService creditService;
    @Mock
    private HttpServletRequest httpServletRequest;

    @InjectMocks
    private AuthService authService;

    @Test
    void approveGrantsCreditWithCampusVerifiedReasonAndApplyId() {
        User admin = user(1L, UserRole.ADMIN);
        User applicant = user(7L, UserRole.USER);
        AuthApply apply = new AuthApply();
        apply.setId(88L);
        apply.setUserId(applicant.getId());
        apply.setStudentNo("20260001");
        apply.setRealName("测试用户");
        apply.setStatus(AuthApplyStatus.PENDING);

        when(authApplyMapper.selectById(88L)).thenReturn(apply);
        when(userMapper.selectById(applicant.getId())).thenReturn(applicant);
        when(userMapper.selectCount(any())).thenReturn(0L);

        authService.approve(admin, 88L, httpServletRequest);

        verify(creditService).addScore(
                applicant.getId(),
                10,
                CreditService.REASON_CAMPUS_VERIFIED,
                apply.getId()
        );
    }

    private User user(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setStatus("ACTIVE");
        user.setAuthStatus("VERIFIED");
        user.setCreditScore(100);
        return user;
    }
}
