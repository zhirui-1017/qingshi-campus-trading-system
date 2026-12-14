package com.qingshi.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.auth.service.WechatService;
import com.qingshi.common.BusinessException;
import com.qingshi.user.dto.ConversationUnreadDTO;
import com.qingshi.user.dto.MessageDTO;
import com.qingshi.user.dto.MessageReminderDTO;
import com.qingshi.user.dto.ReminderPreferenceDTO;
import com.qingshi.user.dto.ReminderPreferenceRequest;
import com.qingshi.user.dto.SendMessageRequest;
import com.qingshi.user.entity.Conversation;
import com.qingshi.user.entity.Message;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.ConversationMapper;
import com.qingshi.user.mapper.MessageMapper;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class MessageService {

    private static final String MSG_TYPE_TEXT = "TEXT";
    private static final String MSG_TYPE_IMAGE = "IMAGE";
    private static final int DEFAULT_LIST_SIZE = 50;
    private static final int MAX_LIST_SIZE = 100;
    private static final int MAX_TEXT_LENGTH = 2000;
    private static final int MAX_IMAGE_URL_LENGTH = 2048;
    private static final String WECHAT_HIDDEN = "[微信号已隐藏]";

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern MASKED_PHONE_PATTERN =
            Pattern.compile("(?<!\\d)1[3-9]\\d\\*{4}\\d{4}(?!\\d)");
    private static final Pattern WECHAT_PATTERN = Pattern.compile(
            "(?i)((?:微信(?:号)?|weixin|wechat|wx|vx|v信|薇信|威信)"
                    + "\\s*(?:号|id)?\\s*(?:是|为|is|[:：=])?\\s*)"
                    + "([a-zA-Z][a-zA-Z0-9_-]{5,19})");

    private final MessageMapper messageMapper;
    private final ConversationMapper conversationMapper;
    private final UserMapper userMapper;
    private final InputSafetyService inputSafetyService;
    private final WechatService wechatService;

    @Transactional
    public MessageDTO send(User currentUser, SendMessageRequest request) {
        requireAuthenticated(currentUser);
        Conversation conversation = requireConversation(request.getConversationId());
        requireParticipant(conversation, currentUser.getId());

        String msgType = normalizeMsgType(request.getMsgType());
        String rawContent = trimToNull(request.getContent());
        if (rawContent == null) {
            throw new BusinessException(400, "消息内容不能为空");
        }

        String storedContent;
        if (MSG_TYPE_TEXT.equals(msgType)) {
            if (rawContent.length() > MAX_TEXT_LENGTH) {
                throw new BusinessException(400, "文本消息不能超过 " + MAX_TEXT_LENGTH + " 个字符");
            }
            inputSafetyService.assertSafeText(rawContent, "消息内容");
            storedContent = maskContact(rawContent);
        } else {
            if (rawContent.length() > MAX_IMAGE_URL_LENGTH) {
                throw new BusinessException(400, "图片地址不能超过 " + MAX_IMAGE_URL_LENGTH + " 个字符");
            }
            if (!rawContent.matches("^https?://\\S+$")) {
                throw new BusinessException(400, "图片消息内容必须为 HTTP 或 HTTPS URL");
            }
            inputSafetyService.assertSafeText(rawContent, "图片地址");
            storedContent = rawContent;
        }

        LocalDateTime now = LocalDateTime.now();
        Message message = new Message();
        message.setConversationId(conversation.getId());
        message.setSenderId(currentUser.getId());
        message.setReceiverId(peerId(conversation, currentUser.getId()));
        message.setContent(storedContent);
        message.setMsgType(msgType);
        message.setReadStatus(false);
        message.setCreateTime(now);
        messageMapper.insert(message);

        Conversation conversationUpdate = new Conversation();
        conversationUpdate.setId(conversation.getId());
        conversationUpdate.setLastMessage(MSG_TYPE_IMAGE.equals(msgType) ? "[图片]" : storedContent);
        conversationUpdate.setLastMessageTime(now);
        conversationMapper.updateById(conversationUpdate);

        User receiver = userMapper.selectById(message.getReceiverId());
        if (receiver != null && isReminderEnabled(receiver)) {
            String preview = MSG_TYPE_IMAGE.equals(msgType) ? "[图片]" : storedContent;
            wechatService.sendSubscribeMessage(
                    receiver.getOpenid(), "青拾校园闲置交易", preview);
        }

        return toDto(message);
    }

    @Transactional
    public List<MessageDTO> list(
            User currentUser,
            Long conversationId,
            Long afterId,
            Integer size) {
        requireAuthenticated(currentUser);
        Conversation conversation = requireConversation(conversationId);
        requireParticipant(conversation, currentUser.getId());
        if (afterId != null && afterId < 0) {
            throw new BusinessException(400, "afterId 不能小于 0");
        }
        int normalizedSize = normalizeSize(size);

        messageMapper.markConversationRead(conversation.getId(), currentUser.getId());

        LambdaQueryWrapper<Message> query = new LambdaQueryWrapper<Message>()
                .eq(Message::getConversationId, conversation.getId());
        if (afterId != null && afterId > 0) {
            query.gt(Message::getId, afterId);
        }
        query.orderByAsc(Message::getCreateTime)
                .orderByAsc(Message::getId)
                .last("LIMIT " + normalizedSize);

        List<Message> messages = messageMapper.selectList(query);
        if (messages == null || messages.isEmpty()) {
            return List.of();
        }
        return messages.stream()
                .map(this::toDto)
                .toList();
    }

    public MessageReminderDTO getUnreadSummary(User currentUser) {
        requireAuthenticated(currentUser);
        List<ConversationUnreadDTO> conversations =
                messageMapper.countUnreadByReceiver(currentUser.getId());
        if (conversations == null) {
            conversations = List.of();
        }
        long totalUnread = conversations.stream()
                .map(ConversationUnreadDTO::getUnreadCount)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();

        MessageReminderDTO dto = new MessageReminderDTO();
        dto.setTotalUnread(totalUnread);
        dto.setReminderEnabled(isReminderEnabled(currentUser));
        dto.setConversations(conversations);
        return dto;
    }

    public ReminderPreferenceDTO updateReminderPreference(
            User currentUser,
            ReminderPreferenceRequest request) {
        requireAuthenticated(currentUser);
        if (request == null || request.getEnabled() == null) {
            throw new BusinessException(400, "提醒开关不能为空");
        }
        User update = new User();
        update.setId(currentUser.getId());
        update.setMessageReminderEnabled(request.getEnabled());
        userMapper.updateById(update);
        currentUser.setMessageReminderEnabled(request.getEnabled());
        return new ReminderPreferenceDTO(request.getEnabled());
    }

    private Conversation requireConversation(Long conversationId) {
        Conversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null) {
            throw new BusinessException(404, "会话不存在");
        }
        return conversation;
    }

    private void requireParticipant(Conversation conversation, Long userId) {
        if (!Objects.equals(conversation.getBuyerId(), userId)
                && !Objects.equals(conversation.getSellerId(), userId)) {
            throw new AuthForbiddenException("仅会话参与方可执行该操作");
        }
    }

    private Long peerId(Conversation conversation, Long currentUserId) {
        return Objects.equals(conversation.getBuyerId(), currentUserId)
                ? conversation.getSellerId()
                : conversation.getBuyerId();
    }

    private String normalizeMsgType(String msgType) {
        if (msgType == null || msgType.isBlank()) {
            return MSG_TYPE_TEXT;
        }
        String normalized = msgType.trim().toUpperCase(Locale.ROOT);
        if (!MSG_TYPE_TEXT.equals(normalized) && !MSG_TYPE_IMAGE.equals(normalized)) {
            throw new BusinessException(400, "msgType 仅支持 TEXT 或 IMAGE");
        }
        return normalized;
    }

    private int normalizeSize(Integer size) {
        if (size == null) {
            return DEFAULT_LIST_SIZE;
        }
        if (size < 1 || size > MAX_LIST_SIZE) {
            throw new BusinessException(400, "size 必须在 1 到 " + MAX_LIST_SIZE + " 之间");
        }
        return size;
    }

    /**
     * Contact information is masked before persistence, so every read path is safe.
     */
    private String maskContact(String content) {
        String maskedPhone = PHONE_PATTERN.matcher(content).replaceAll("$1****$2");
        Matcher matcher = WECHAT_PATTERN.matcher(maskedPhone);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String replacement = matcher.group(1) + WECHAT_HIDDEN;
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private boolean containsMaskedContact(String content) {
        return content != null
                && (content.contains(WECHAT_HIDDEN)
                || MASKED_PHONE_PATTERN.matcher(content).find());
    }

    private MessageDTO toDto(Message message) {
        String originalContent = message.getContent();
        String displayContent = MSG_TYPE_TEXT.equals(message.getMsgType())
                ? maskContact(originalContent)
                : originalContent;
        boolean contactMasked = !displayContent.equals(originalContent)
                || containsMaskedContact(displayContent);
        MessageDTO dto = new MessageDTO();
        dto.setId(message.getId());
        dto.setConversationId(message.getConversationId());
        dto.setSenderId(message.getSenderId());
        dto.setReceiverId(message.getReceiverId());
        dto.setContent(displayContent);
        dto.setMsgType(message.getMsgType());
        dto.setIsRead(Boolean.TRUE.equals(message.getReadStatus()));
        dto.setCreateTime(message.getCreateTime());
        dto.setContactMasked(contactMasked);
        dto.setSafetyTip(contactMasked ? "检测到联系方式，已自动脱敏" : null);
        dto.setReportable(true);
        return dto;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private boolean isReminderEnabled(User user) {
        return user == null || !Boolean.FALSE.equals(user.getMessageReminderEnabled());
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }
}
