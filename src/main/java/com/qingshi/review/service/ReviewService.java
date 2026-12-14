package com.qingshi.review.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.common.BusinessException;
import com.qingshi.item.service.ItemContentSafetyService;
import com.qingshi.order.entity.TradeOrder;
import com.qingshi.order.mapper.TradeOrderMapper;
import com.qingshi.review.dto.ReviewCreateRequest;
import com.qingshi.review.dto.ReviewDTO;
import com.qingshi.review.dto.ReviewSummaryDTO;
import com.qingshi.review.dto.UserCreditDTO;
import com.qingshi.review.entity.Review;
import com.qingshi.review.mapper.ReviewMapper;
import com.qingshi.user.domain.CreditLevel;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import com.qingshi.user.service.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final String ORDER_COMPLETED = "COMPLETED";
    private static final String DISPLAY_VISIBLE = "VISIBLE";
    private static final int REVIEW_WINDOW_DAYS = 7;
    private static final int MAX_TAGS = 5;
    private static final int MAX_TAG_LENGTH = 32;
    private static final int MAX_CONTENT_LENGTH = 1000;
    private static final int DEFAULT_RECENT_LIMIT = 10;
    private static final int MAX_RECENT_LIMIT = 50;

    private final ReviewMapper reviewMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final UserMapper userMapper;
    private final CreditService creditService;
    private final ObjectMapper objectMapper;
    private final ItemContentSafetyService contentSafetyService;

    @Transactional
    public ReviewDTO create(User currentUser, ReviewCreateRequest request) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
        if (request == null || request.getOrderId() == null) {
            throw new BusinessException(400, "订单 ID 不能为空");
        }
        validateRating(request.getRating());

        TradeOrder order = tradeOrderMapper.selectById(request.getOrderId());
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        Long reviewerId = currentUser.getId();
        Long revieweeId = resolveReviewee(order, reviewerId);
        validateReviewable(order);

        Long existing = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, order.getId())
                .eq(Review::getReviewerId, reviewerId));
        if (existing != null && existing > 0) {
            throw new BusinessException(409, "您已评价过该订单");
        }

        List<String> tags = normalizeTags(request.getTags());
        String content = normalizeContent(request.getContent());
        LocalDateTime now = LocalDateTime.now();

        Review review = new Review();
        review.setOrderId(order.getId());
        review.setReviewerId(reviewerId);
        review.setRevieweeId(revieweeId);
        review.setRating(request.getRating());
        review.setTags(serializeTags(tags));
        review.setContent(content);
        review.setDisplayStatus(DISPLAY_VISIBLE);
        review.setCreatedAt(now);
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(409, "您已评价过该订单");
        }

        creditService.applyReviewScore(revieweeId, review.getRating(), review.getId());
        return toDto(review, Map.of(currentUser.getId(), currentUser));
    }

    public UserCreditDTO getUserCredit(Long userId, Integer limit) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        int normalizedLimit = normalizeLimit(limit);
        ReviewSummaryDTO summary = getReviewSummary(userId);

        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getRevieweeId, userId)
                .eq(Review::getDisplayStatus, DISPLAY_VISIBLE)
                .orderByDesc(Review::getCreatedAt)
                .orderByDesc(Review::getId)
                .last("LIMIT " + normalizedLimit));
        if (reviews == null) {
            reviews = List.of();
        }
        List<Long> reviewerIds = reviews.stream()
                .map(Review::getReviewerId)
                .distinct()
                .toList();
        Map<Long, User> reviewers = reviewerIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(reviewerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (left, right) -> left));

        UserCreditDTO dto = new UserCreditDTO();
        dto.setUserId(user.getId());
        dto.setNickname(user.getNickname());
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setCreditScore(user.getCreditScore());
        dto.setAuthStatus(user.getAuthStatus());
        dto.setCertified(AuthStatus.VERIFIED.equals(user.getAuthStatus()));
        CreditLevel creditLevel = CreditLevel.fromScore(user.getCreditScore());
        dto.setCreditLevel(creditLevel.name());
        dto.setCreditLevelLabel(creditLevel.getLabel());
        dto.setAverageRating(summary.getAverageRating());
        dto.setReviewCount(summary.getReviewCount());
        dto.setRecentReviews(reviews.stream()
                .map(review -> toDto(review, reviewers))
                .toList());
        return dto;
    }

    public ReviewSummaryDTO getReviewSummary(Long userId) {
        if (userId == null) {
            return emptySummary(null);
        }
        return getReviewSummaries(List.of(userId))
                .getOrDefault(userId, emptySummary(userId));
    }

    public Map<Long, ReviewSummaryDTO> getReviewSummaries(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctIds = userIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctIds.isEmpty()) {
            return Map.of();
        }
        List<ReviewSummaryDTO> rows = reviewMapper.selectVisibleSummaries(distinctIds);
        Map<Long, ReviewSummaryDTO> summaries = new LinkedHashMap<>();
        if (rows != null) {
            for (ReviewSummaryDTO row : rows) {
                normalizeSummary(row);
                summaries.put(row.getUserId(), row);
            }
        }
        return summaries;
    }

    private void validateReviewable(TradeOrder order) {
        if (!ORDER_COMPLETED.equals(order.getStatus())) {
            throw new BusinessException(409, "仅已完成订单可以评价");
        }
        if (order.getCompletedAt() == null) {
            throw new BusinessException(409, "订单缺少完成时间，暂不能评价");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(order.getCompletedAt())) {
            throw new BusinessException(409, "订单完成时间异常，暂不能评价");
        }
        if (now.isAfter(order.getCompletedAt().plusDays(REVIEW_WINDOW_DAYS))) {
            throw new BusinessException(409, "订单完成已超过 7 天，不能评价");
        }
    }

    private Long resolveReviewee(TradeOrder order, Long reviewerId) {
        if (Objects.equals(order.getBuyerId(), reviewerId)) {
            return order.getSellerId();
        }
        if (Objects.equals(order.getSellerId(), reviewerId)) {
            return order.getBuyerId();
        }
        throw new AuthForbiddenException("仅订单买卖双方可以评价");
    }

    private void validateRating(Integer rating) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessException(400, "评分必须在 1 到 5 之间");
        }
    }

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        if (tags.size() > MAX_TAGS) {
            throw new BusinessException(400, "评价标签最多 " + MAX_TAGS + " 个");
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String tag : tags) {
            String normalized = trimToNull(tag);
            if (normalized == null) {
                throw new BusinessException(400, "评价标签不能为空");
            }
            if (normalized.length() > MAX_TAG_LENGTH) {
                throw new BusinessException(400, "单个评价标签不能超过 " + MAX_TAG_LENGTH + " 个字符");
            }
            contentSafetyService.assertUserGeneratedText(normalized, "评价标签");
            unique.add(normalized);
        }
        return new ArrayList<>(unique);
    }

    private String normalizeContent(String content) {
        String normalized = trimToNull(content);
        if (normalized == null) {
            return null;
        }
        if (normalized.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(400, "评价内容不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        contentSafetyService.assertUserGeneratedText(normalized, "评价内容");
        return normalized;
    }

    private void normalizeSummary(ReviewSummaryDTO summary) {
        BigDecimal average = summary.getAverageRating() == null
                ? BigDecimal.ZERO
                : summary.getAverageRating();
        summary.setAverageRating(average.setScale(2, RoundingMode.HALF_UP));
        summary.setReviewCount(summary.getReviewCount() == null ? 0L : summary.getReviewCount());
    }

    private ReviewSummaryDTO emptySummary(Long userId) {
        ReviewSummaryDTO summary = new ReviewSummaryDTO();
        summary.setUserId(userId);
        summary.setAverageRating(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        summary.setReviewCount(0L);
        return summary;
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_RECENT_LIMIT;
        }
        if (limit < 1 || limit > MAX_RECENT_LIMIT) {
            throw new BusinessException(400, "limit 必须在 1 到 " + MAX_RECENT_LIMIT + " 之间");
        }
        return limit;
    }

    private String serializeTags(List<String> tags) {
        try {
            String serialized = objectMapper.writeValueAsString(tags);
            if (serialized.length() > 512) {
                throw new BusinessException(400, "评价标签总长度不能超过 512 个字符");
            }
            return serialized;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize review tags", exception);
        }
    }

    private List<String> deserializeTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(tags);
            if (node.isArray()) {
                List<String> values = new ArrayList<>();
                node.forEach(element -> {
                    if (element.isTextual()) {
                        values.add(element.asText());
                    }
                });
                return values;
            }
        } catch (JsonProcessingException ignored) {
            // Keep older comma-separated values readable if they exist.
        }
        return List.of(tags.split("\\s*,\\s*"));
    }

    private ReviewDTO toDto(Review review, Map<Long, User> reviewers) {
        ReviewDTO dto = new ReviewDTO();
        dto.setId(review.getId());
        dto.setOrderId(review.getOrderId());
        dto.setReviewerId(review.getReviewerId());
        User reviewer = reviewers.get(review.getReviewerId());
        if (reviewer != null) {
            dto.setReviewerNickname(reviewer.getNickname());
            dto.setReviewerAvatarUrl(reviewer.getAvatarUrl());
        }
        dto.setRevieweeId(review.getRevieweeId());
        dto.setRating(review.getRating());
        dto.setTags(deserializeTags(review.getTags()));
        dto.setContent(review.getContent());
        dto.setDisplayStatus(review.getDisplayStatus());
        dto.setCreatedAt(review.getCreatedAt());
        return dto;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
