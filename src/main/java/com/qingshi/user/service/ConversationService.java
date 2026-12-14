package com.qingshi.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.common.BusinessException;
import com.qingshi.item.entity.Item;
import com.qingshi.item.mapper.ItemMapper;
import com.qingshi.review.dto.ReviewSummaryDTO;
import com.qingshi.review.service.ReviewService;
import com.qingshi.user.dto.ConversationDTO;
import com.qingshi.user.dto.ConversationItemDTO;
import com.qingshi.user.dto.ConversationPeerDTO;
import com.qingshi.user.dto.ConversationUnreadDTO;
import com.qingshi.user.dto.CreateConversationRequest;
import com.qingshi.user.domain.CreditLevel;
import com.qingshi.user.entity.Conversation;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.ConversationMapper;
import com.qingshi.user.mapper.MessageMapper;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final ReviewService reviewService;

    @Transactional
    public ConversationDTO getOrCreate(User currentUser, CreateConversationRequest request) {
        requireAuthenticated(currentUser);
        Item item = itemMapper.selectById(request.getItemId());
        if (item == null) {
            throw new BusinessException(404, "商品不存在");
        }
        if (Objects.equals(item.getSellerId(), currentUser.getId())) {
            throw new BusinessException(400, "MVP 暂仅支持买方发起会话");
        }

        Conversation conversation = findConversation(
                item.getId(), currentUser.getId(), item.getSellerId());
        if (conversation == null) {
            Conversation created = new Conversation();
            created.setItemId(item.getId());
            created.setBuyerId(currentUser.getId());
            created.setSellerId(item.getSellerId());
            created.setCreateTime(LocalDateTime.now());
            try {
                conversationMapper.insert(created);
                conversation = created;
            } catch (DuplicateKeyException exception) {
                conversation = findConversation(
                        item.getId(), currentUser.getId(), item.getSellerId());
                if (conversation == null) {
                    throw exception;
                }
            }
        }

        Map<Long, Item> items = new HashMap<>();
        items.put(item.getId(), item);
        Map<Long, User> users = new HashMap<>();
        User seller = userMapper.selectById(item.getSellerId());
        if (seller != null) {
            users.put(seller.getId(), seller);
        }
        Map<Long, ReviewSummaryDTO> reviewSummaries = seller == null
                ? Map.of()
                : Map.of(seller.getId(), reviewService.getReviewSummary(seller.getId()));
        return toDto(
                conversation, items, users, reviewSummaries, Map.of(), currentUser.getId());
    }

    public List<ConversationDTO> listMine(User currentUser) {
        requireAuthenticated(currentUser);
        Long userId = currentUser.getId();
        List<Conversation> conversations = conversationMapper.selectList(
                new LambdaQueryWrapper<Conversation>()
                        .and(wrapper -> wrapper
                                .eq(Conversation::getBuyerId, userId)
                                .or()
                                .eq(Conversation::getSellerId, userId))
                        .orderByDesc(Conversation::getLastMessageTime)
                        .orderByDesc(Conversation::getCreateTime)
                        .orderByDesc(Conversation::getId));
        if (conversations == null || conversations.isEmpty()) {
            return List.of();
        }

        List<Long> conversationIds = conversations.stream().map(Conversation::getId).toList();
        List<Long> itemIds = conversations.stream()
                .map(Conversation::getItemId)
                .distinct()
                .toList();
        List<Long> peerIds = conversations.stream()
                .map(conversation -> peerId(conversation, userId))
                .distinct()
                .toList();

        Map<Long, Item> items = itemMapper.selectBatchIds(itemIds).stream()
                .collect(Collectors.toMap(Item::getId, Function.identity(), (left, right) -> left));
        Map<Long, User> users = userMapper.selectBatchIds(peerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (left, right) -> left));
        Map<Long, ReviewSummaryDTO> reviewSummaries = reviewService.getReviewSummaries(peerIds);
        Map<Long, Long> unreadCounts = loadUnreadCounts(userId, conversationIds);

        return conversations.stream()
                .map(conversation -> toDto(
                        conversation, items, users, reviewSummaries, unreadCounts, userId))
                .toList();
    }

    private Conversation findConversation(Long itemId, Long buyerId, Long sellerId) {
        return conversationMapper.selectOne(new LambdaQueryWrapper<Conversation>()
                .eq(Conversation::getItemId, itemId)
                .eq(Conversation::getBuyerId, buyerId)
                .eq(Conversation::getSellerId, sellerId)
                .last("LIMIT 1"));
    }

    private Map<Long, Long> loadUnreadCounts(Long userId, List<Long> conversationIds) {
        List<ConversationUnreadDTO> rows =
                messageMapper.countUnreadByConversationIds(userId, conversationIds);
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(
                ConversationUnreadDTO::getConversationId,
                ConversationUnreadDTO::getUnreadCount,
                Long::sum));
    }

    private ConversationDTO toDto(
            Conversation conversation,
            Map<Long, Item> items,
            Map<Long, User> users,
            Map<Long, ReviewSummaryDTO> reviewSummaries,
            Map<Long, Long> unreadCounts,
            Long currentUserId) {
        ConversationDTO dto = new ConversationDTO();
        dto.setId(conversation.getId());
        dto.setItemId(conversation.getItemId());
        dto.setBuyerId(conversation.getBuyerId());
        dto.setSellerId(conversation.getSellerId());
        dto.setLastMessage(conversation.getLastMessage());
        dto.setLastMessageTime(conversation.getLastMessageTime());
        dto.setCreateTime(conversation.getCreateTime());
        dto.setUnreadCount(unreadCounts.getOrDefault(conversation.getId(), 0L));
        dto.setItem(toItemDto(conversation.getItemId(), items.get(conversation.getItemId())));
        Long currentPeerId = peerId(conversation, currentUserId);
        dto.setPeer(toPeerDto(
                currentPeerId,
                users.get(currentPeerId),
                reviewSummaries.get(currentPeerId)));
        return dto;
    }

    private Long peerId(Conversation conversation, Long currentUserId) {
        return Objects.equals(conversation.getBuyerId(), currentUserId)
                ? conversation.getSellerId()
                : conversation.getBuyerId();
    }

    private ConversationItemDTO toItemDto(Long itemId, Item item) {
        ConversationItemDTO dto = new ConversationItemDTO();
        dto.setId(itemId);
        if (item == null) {
            return dto;
        }
        dto.setTitle(item.getTitle());
        dto.setPrice(item.getPrice());
        dto.setImageUrl(parseFirstImage(item.getImageUrls()));
        dto.setStatus(item.getStatus() == null ? null : item.getStatus().name());
        return dto;
    }

    private ConversationPeerDTO toPeerDto(
            Long peerId,
            User peer,
            ReviewSummaryDTO reviewSummary) {
        ConversationPeerDTO dto = new ConversationPeerDTO();
        dto.setId(peerId);
        if (peer == null) {
            return dto;
        }
        dto.setNickname(peer.getNickname());
        dto.setAvatarUrl(peer.getAvatarUrl());
        dto.setCreditScore(peer.getCreditScore());
        dto.setAuthStatus(peer.getAuthStatus());
        dto.setCertified(AuthStatus.VERIFIED.equals(peer.getAuthStatus()));
        CreditLevel creditLevel = CreditLevel.fromScore(peer.getCreditScore());
        dto.setCreditLevel(creditLevel.name());
        dto.setCreditLevelLabel(creditLevel.getLabel());
        dto.setAverageRating(reviewSummary == null
                ? BigDecimal.ZERO.setScale(2)
                : reviewSummary.getAverageRating());
        dto.setReviewCount(reviewSummary == null ? 0L : reviewSummary.getReviewCount());
        return dto;
    }

    private String parseFirstImage(String imageUrls) {
        if (imageUrls == null || imageUrls.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(imageUrls);
            if (node.isArray()) {
                for (JsonNode element : node) {
                    if (element.isTextual()) {
                        return element.asText();
                    }
                }
            }
            if (node.isTextual()) {
                return node.asText();
            }
        } catch (JsonProcessingException ignored) {
            return imageUrls;
        }
        return null;
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }
}
