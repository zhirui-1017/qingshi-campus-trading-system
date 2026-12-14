package com.qingshi.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.auth.domain.AuthApplyStatus;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.domain.LoginType;
import com.qingshi.auth.domain.SmsPurpose;
import com.qingshi.auth.domain.UserRole;
import com.qingshi.auth.dto.AuthApplyDTO;
import com.qingshi.auth.dto.ChangePasswordRequest;
import com.qingshi.auth.dto.LoginRecordDTO;
import com.qingshi.auth.dto.LoginRequest;
import com.qingshi.auth.dto.LoginResponse;
import com.qingshi.auth.dto.PasswordLoginRequest;
import com.qingshi.auth.dto.PhoneLoginRequest;
import com.qingshi.auth.dto.RejectRequest;
import com.qingshi.auth.dto.SmsCodeRequest;
import com.qingshi.auth.dto.SmsCodeResponse;
import com.qingshi.auth.dto.VerificationApplyRequest;
import com.qingshi.auth.entity.AuthApply;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.LoginAttemptLimitException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.auth.mapper.AuthApplyMapper;
import com.qingshi.common.BusinessException;
import com.qingshi.user.converter.UserConverter;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import com.qingshi.user.service.CreditService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String ACTIVE = "ACTIVE";
    private static final int MAX_LOGIN_FAILURES = 5;

    private final UserMapper userMapper;
    private final AuthApplyMapper authApplyMapper;
    private final UserConverter userConverter;
    private final WechatService wechatService;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;
    private final LoginSecurityService loginSecurityService;
    private final SmsService smsService;
    private final AuthAuditService authAuditService;
    private final InputSafetyService inputSafetyService;
    private final PasswordEncoder passwordEncoder;
    private final CreditService creditService;

    public LoginResponse loginWechat(LoginRequest request, HttpServletRequest httpRequest) {
        String openid = wechatService.exchangeOpenid(request.getCode());
        String subject = openid;
        loginAttemptService.assertNotBlocked(subject);
        User user = findOrCreateWechatUser(openid);
        if (!isActive(user)) {
            failLogin(user, subject, LoginType.WECHAT, "账号已被禁用",
                    40302, "账号已被禁用，无法登录", httpRequest);
        }
        return completeLogin(user, subject, LoginType.WECHAT, httpRequest);
    }

    public SmsCodeResponse sendLoginSmsCode(SmsCodeRequest request) {
        return smsService.send(request.getPhone(), SmsPurpose.LOGIN);
    }

    public LoginResponse loginPhone(PhoneLoginRequest request, HttpServletRequest httpRequest) {
        String subject = loginAttemptService.phoneSubject(request.getPhone());
        loginAttemptService.assertNotBlocked(subject);
        User user = findByPhone(request.getPhone());
        try {
            smsService.verify(request.getPhone(), SmsPurpose.LOGIN, request.getSmsCode());
        } catch (BusinessException exception) {
            failLogin(user, subject, LoginType.PHONE_CODE, "短信验证码错误或已过期",
                    40103, "短信验证码错误或已过期", httpRequest);
        }

        if (user == null) {
            user = createPhoneUser(request.getPhone());
        }
        if (!isActive(user)) {
            failLogin(user, subject, LoginType.PHONE_CODE, "账号已被禁用",
                    40302, "账号已被禁用，无法登录", httpRequest);
        }
        return completeLogin(user, subject, LoginType.PHONE_CODE, httpRequest);
    }

    public LoginResponse loginPassword(PasswordLoginRequest request, HttpServletRequest httpRequest) {
        String subject = loginAttemptService.phoneSubject(request.getPhone());
        loginAttemptService.assertNotBlocked(subject);
        User user = findByPhone(request.getPhone());
        if (user == null || user.getPassword() == null
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            failLogin(user, subject, LoginType.PHONE_PASSWORD, "手机号或密码错误",
                    40105, "手机号或密码错误", httpRequest);
        }
        if (!isActive(user)) {
            failLogin(user, subject, LoginType.PHONE_PASSWORD, "账号已被禁用",
                    40302, "账号已被禁用，无法登录", httpRequest);
        }
        return completeLogin(user, subject, LoginType.PHONE_PASSWORD, httpRequest);
    }

    public User currentUser(HttpServletRequest request) {
        TokenService.TokenAuthentication authentication = tokenService.parseRequest(request);
        User user = userMapper.selectById(authentication.userId());
        if (user == null || !isActive(user)) {
            throw new UnauthorizedException("用户不存在或账号不可用");
        }
        return user;
    }

    public User optionalCurrentUser(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || authorization.isBlank()) {
            return null;
        }
        return currentUser(request);
    }

    public void logout(HttpServletRequest request) {
        TokenService.TokenAuthentication authentication = tokenService.parseRequest(request);
        User user = userMapper.selectById(authentication.userId());
        if (user == null || !isActive(user)) {
            throw new UnauthorizedException("用户不存在或账号不可用");
        }
        tokenService.revoke(authentication);
    }

    @Transactional
    public void changePassword(User currentUser, ChangePasswordRequest request, HttpServletRequest httpRequest) {
        TokenService.TokenAuthentication authentication = tokenService.parseRequest(httpRequest);
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw new BusinessException(400, "新密码不能与原密码相同");
        }
        User user = userMapper.selectById(currentUser.getId());
        if (user.getPassword() != null && !user.getPassword().isBlank()) {
            if (request.getOldPassword() == null || request.getOldPassword().isBlank()
                    || !passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
                throw new BusinessException(40106, "原密码错误");
            }
        }

        User update = new User();
        update.setId(user.getId());
        update.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(update);
        tokenService.revoke(authentication);
    }

    public List<LoginRecordDTO> loginRecords(User currentUser, int limit) {
        return loginSecurityService.list(currentUser, limit);
    }

    @Transactional
    public void submitVerification(User currentUser, VerificationApplyRequest request) {
        if (AuthStatus.VERIFIED.equals(currentUser.getAuthStatus())) {
            throw new BusinessException(40901, "当前账号已完成校园认证");
        }
        if (AuthStatus.PENDING.equals(currentUser.getAuthStatus())) {
            throw new BusinessException(40902, "已有待审核的认证申请，请勿重复提交");
        }

        String studentNo = trimToNull(request.getStudentNo());
        String campusEmail = trimToNull(request.getCampusEmail());
        String evidenceUrl = trimToNull(request.getEvidenceUrl());
        if (studentNo == null && campusEmail == null) {
            throw new BusinessException(400, "学号和校内邮箱至少填写一项");
        }
        if (campusEmail == null && evidenceUrl == null) {
            throw new BusinessException(400, "使用学号认证时必须提供认证材料地址");
        }
        inputSafetyService.assertSafeText(request.getRealName(), "真实姓名");
        inputSafetyService.assertSafeText(studentNo, "学号");

        Long pendingCount = authApplyMapper.selectCount(new LambdaQueryWrapper<AuthApply>()
                .eq(AuthApply::getUserId, currentUser.getId())
                .eq(AuthApply::getStatus, AuthApplyStatus.PENDING));
        if (pendingCount > 0) {
            throw new BusinessException(40902, "已有待审核的认证申请，请勿重复提交");
        }

        if (studentNo != null) {
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getStudentNo, studentNo)
                    .ne(User::getId, currentUser.getId()));
            if (count > 0) {
                throw new BusinessException(40903, "该学号已被其他账号认证");
            }
        }
        if (campusEmail != null) {
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getCampusEmail, campusEmail)
                    .ne(User::getId, currentUser.getId()));
            if (count > 0) {
                throw new BusinessException(40907, "该校内邮箱已被其他账号认证");
            }
        }

        AuthApply apply = new AuthApply();
        apply.setUserId(currentUser.getId());
        apply.setStudentNo(studentNo);
        apply.setCampusEmail(campusEmail);
        apply.setRealName(request.getRealName().trim());
        apply.setEvidenceUrl(evidenceUrl);
        apply.setStatus(AuthApplyStatus.PENDING);
        try {
            authApplyMapper.insert(apply);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(40902, "已有待审核的认证申请，请勿重复提交");
        }

        User update = new User();
        update.setId(currentUser.getId());
        update.setAuthStatus(AuthStatus.PENDING);
        userMapper.updateById(update);
    }

    public List<AuthApplyDTO> listPending(User currentUser) {
        requireAdmin(currentUser);
        return authApplyMapper.selectList(new LambdaQueryWrapper<AuthApply>()
                        .eq(AuthApply::getStatus, AuthApplyStatus.PENDING)
                        .orderByAsc(AuthApply::getSubmittedAt))
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public void approve(User currentUser, Long applyId, HttpServletRequest request) {
        requireAdmin(currentUser);
        AuthApply apply = getPendingApply(applyId);
        User applicant = userMapper.selectById(apply.getUserId());
        if (applicant == null) {
            throw new BusinessException(40401, "认证申请对应用户不存在");
        }
        validateUniqueVerification(apply, applicant.getId());

        AuthApply updateApply = new AuthApply();
        updateApply.setId(apply.getId());
        updateApply.setStatus(AuthApplyStatus.APPROVED);
        updateApply.setReviewerId(currentUser.getId());
        updateApply.setReviewedAt(LocalDateTime.now());
        authApplyMapper.updateById(updateApply);

        User updateUser = new User();
        updateUser.setId(applicant.getId());
        updateUser.setStudentNo(apply.getStudentNo());
        updateUser.setCampusEmail(apply.getCampusEmail());
        updateUser.setRealName(apply.getRealName());
        updateUser.setAuthStatus(AuthStatus.VERIFIED);
        userMapper.updateById(updateUser);
        creditService.addScore(
                applicant.getId(),
                10,
                CreditService.REASON_CAMPUS_VERIFIED,
                applyId
        );

        authAuditService.record(currentUser, "APPROVE", applyId,
                "通过用户 " + applicant.getId() + " 的校园认证申请", request);
    }

    @Transactional
    public void reject(User currentUser, Long applyId, RejectRequest rejectRequest,
                       HttpServletRequest request) {
        requireAdmin(currentUser);
        inputSafetyService.assertSafeText(rejectRequest.getReason(), "驳回原因");
        AuthApply apply = getPendingApply(applyId);
        if (userMapper.selectById(apply.getUserId()) == null) {
            throw new BusinessException(40401, "认证申请对应用户不存在");
        }

        AuthApply updateApply = new AuthApply();
        updateApply.setId(apply.getId());
        updateApply.setStatus(AuthApplyStatus.REJECTED);
        updateApply.setRejectReason(rejectRequest.getReason());
        updateApply.setReviewerId(currentUser.getId());
        updateApply.setReviewedAt(LocalDateTime.now());
        authApplyMapper.updateById(updateApply);

        User updateUser = new User();
        updateUser.setId(apply.getUserId());
        updateUser.setAuthStatus(AuthStatus.REJECTED);
        userMapper.updateById(updateUser);

        authAuditService.record(currentUser, "REJECT", applyId,
                "驳回用户 " + apply.getUserId() + " 的校园认证申请", request);
    }

    private LoginResponse completeLogin(User user, String subject, String loginType,
                                        HttpServletRequest request) {
        loginAttemptService.clearFailures(subject);
        String ip = loginSecurityService.clientIp(request);
        boolean abnormal = loginSecurityService.isAbnormalLogin(user, ip);
        loginSecurityService.recordSuccess(user, loginType, abnormal, request);

        LoginResponse response = new LoginResponse();
        response.setToken(tokenService.generateToken(user));
        response.setTokenType("Bearer");
        response.setExpiresIn(tokenService.getExpirationSeconds());
        response.setRiskWarning(abnormal ? "检测到本次登录来自新的网络地址，请注意账号安全" : null);
        response.setUser(userConverter.toDto(user));
        return response;
    }

    private void failLogin(User user, String subject, String loginType, String reason,
                           int code, String message, HttpServletRequest request) {
        long failures = loginAttemptService.recordFailure(subject);
        loginSecurityService.recordFailure(user, loginType, reason, request);
        if (failures >= MAX_LOGIN_FAILURES) {
            throw new LoginAttemptLimitException();
        }
        throw new BusinessException(code, message);
    }

    private User findOrCreateWechatUser(String openid) {
        User existing = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getOpenid, openid)
                .last("LIMIT 1"));
        if (existing != null) {
            return existing;
        }

        User user = newUser();
        user.setOpenid(openid);
        user.setNickname("微信用户");
        try {
            userMapper.insert(user);
            return userMapper.selectById(user.getId());
        } catch (DuplicateKeyException exception) {
            return userMapper.selectOne(new LambdaQueryWrapper<User>()
                    .eq(User::getOpenid, openid)
                    .last("LIMIT 1"));
        }
    }

    private User createPhoneUser(String phone) {
        User existing = findByPhone(phone);
        if (existing != null) {
            return existing;
        }
        User user = newUser();
        user.setPhone(phone);
        user.setNickname("青石用户");
        try {
            userMapper.insert(user);
            return userMapper.selectById(user.getId());
        } catch (DuplicateKeyException exception) {
            return findByPhone(phone);
        }
    }

    private User newUser() {
        User user = new User();
        user.setAuthStatus(AuthStatus.UNVERIFIED);
        user.setCreditScore(100);
        user.setRole(UserRole.USER);
        user.setStatus(ACTIVE);
        return user;
    }

    private User findByPhone(String phone) {
        return userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, phone)
                .last("LIMIT 1"));
    }

    private boolean isActive(User user) {
        return user != null && ACTIVE.equals(user.getStatus());
    }

    private void validateUniqueVerification(AuthApply apply, Long applicantId) {
        if (apply.getStudentNo() != null) {
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getStudentNo, apply.getStudentNo())
                    .ne(User::getId, applicantId));
            if (count > 0) {
                throw new BusinessException(40903, "该学号已被其他账号认证，无法通过");
            }
        }
        if (apply.getCampusEmail() != null) {
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getCampusEmail, apply.getCampusEmail())
                    .ne(User::getId, applicantId));
            if (count > 0) {
                throw new BusinessException(40907, "该校内邮箱已被其他账号认证，无法通过");
            }
        }
    }

    private AuthApply getPendingApply(Long applyId) {
        AuthApply apply = authApplyMapper.selectById(applyId);
        if (apply == null) {
            throw new BusinessException(404, "认证申请不存在");
        }
        if (!AuthApplyStatus.PENDING.equals(apply.getStatus())) {
            throw new BusinessException(40904, "该认证申请已处理");
        }
        return apply;
    }

    private void requireAdmin(User currentUser) {
        if (!UserRole.ADMIN.equals(currentUser.getRole())) {
            throw new AuthForbiddenException("仅管理员可执行该操作");
        }
    }

    private AuthApplyDTO toDto(AuthApply apply) {
        AuthApplyDTO dto = new AuthApplyDTO();
        dto.setId(apply.getId());
        dto.setUserId(apply.getUserId());
        dto.setStudentNo(apply.getStudentNo());
        dto.setCampusEmail(apply.getCampusEmail());
        dto.setRealName(apply.getRealName());
        dto.setEvidenceUrl(apply.getEvidenceUrl());
        dto.setStatus(apply.getStatus());
        dto.setRejectReason(apply.getRejectReason());
        dto.setSubmittedAt(apply.getSubmittedAt());
        dto.setReviewedAt(apply.getReviewedAt());
        return dto;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
