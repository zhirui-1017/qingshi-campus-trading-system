package com.qingshi.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.common.BusinessException;
import com.qingshi.user.entity.CreditLog;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.CreditLogMapper;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CreditService {

    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 200;
    public static final int INITIAL_SCORE = 100;
    public static final String REASON_CAMPUS_VERIFIED = "CAMPUS_VERIFIED";
    public static final String REASON_CERTIFICATION_BONUS = REASON_CAMPUS_VERIFIED;
    public static final String REASON_REVIEW_4_5 = "REVIEW_RATING_4_5";
    public static final String REASON_REVIEW_3 = "REVIEW_RATING_3";
    public static final String REASON_REVIEW_1_2 = "REVIEW_RATING_1_2";

    private final UserMapper userMapper;
    private final CreditLogMapper creditLogMapper;

    @Transactional
    public int grantCertificationBonus(Long userId, Long refId) {
        User user = lockUser(userId);
        if (!AuthStatus.VERIFIED.equals(user.getAuthStatus())) {
            return 0;
        }
        return applyIdempotentScore(user, 10, REASON_CAMPUS_VERIFIED, refId);
    }

    @Transactional
    public int addScore(Long userId, int delta, String reason, Long refId) {
        String normalizedReason = normalizeReason(reason);
        User user = lockUser(userId);
        return applyIdempotentScore(user, delta, normalizedReason, refId);
    }

    private int applyIdempotentScore(User user, int delta, String reason, Long refId) {
        if (refId == null) {
            return applyScore(user, delta, reason, null);
        }
        Long existing = creditLogMapper.selectCount(new LambdaQueryWrapper<CreditLog>()
                .eq(CreditLog::getUserId, user.getId())
                .eq(CreditLog::getReason, reason)
                .eq(CreditLog::getRefId, refId));
        if (existing != null && existing > 0) {
            return 0;
        }
        return applyScore(user, delta, reason, refId);
    }

    @Transactional
    public int applyReviewScore(Long userId, Integer rating, Long reviewId) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessException(400, "评分必须在 1 到 5 之间");
        }
        int delta;
        String reason;
        if (rating >= 4) {
            delta = 2;
            reason = REASON_REVIEW_4_5;
        } else if (rating == 3) {
            delta = 0;
            reason = REASON_REVIEW_3;
        } else {
            delta = -5;
            reason = REASON_REVIEW_1_2;
        }
        return changeScore(userId, delta, reason, reviewId);
    }

    @Transactional
    public int changeScore(Long userId, int delta, String reason, Long refId) {
        return applyScore(lockUser(userId), delta, normalizeReason(reason), refId);
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 255) {
            throw new BusinessException(400, "信用变更原因不能为空且不能超过 255 个字符");
        }
        return reason.trim();
    }

    private int applyScore(User user, int delta, String reason, Long refId) {
        int before = user.getCreditScore() == null ? INITIAL_SCORE : user.getCreditScore();
        long target = (long) before + delta;
        int after = (int) Math.max(MIN_SCORE, Math.min(MAX_SCORE, target));
        int actualDelta = after - before;

        if (actualDelta != 0) {
            User update = new User();
            update.setId(user.getId());
            update.setCreditScore(after);
            userMapper.updateById(update);
        }

        CreditLog creditLog = new CreditLog();
        creditLog.setUserId(user.getId());
        creditLog.setDelta(actualDelta);
        creditLog.setReason(reason);
        creditLog.setRefId(refId);
        creditLog.setCreateTime(LocalDateTime.now());
        creditLogMapper.insert(creditLog);
        return actualDelta;
    }

    private User lockUser(Long userId) {
        if (userId == null) {
            throw new BusinessException(400, "用户 ID 不能为空");
        }
        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return user;
    }
}
