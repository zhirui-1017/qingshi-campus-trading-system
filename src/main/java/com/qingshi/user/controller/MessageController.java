package com.qingshi.user.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.user.dto.MessageDTO;
import com.qingshi.user.dto.MessageReminderDTO;
import com.qingshi.user.dto.ReminderPreferenceDTO;
import com.qingshi.user.dto.ReminderPreferenceRequest;
import com.qingshi.user.dto.SendMessageRequest;
import com.qingshi.user.entity.User;
import com.qingshi.user.service.MessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
public class MessageController {

    private final AuthService authService;
    private final MessageService messageService;

    @PostMapping
    public Result<MessageDTO> send(
            HttpServletRequest request,
            @Valid @RequestBody SendMessageRequest sendRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(messageService.send(currentUser, sendRequest));
    }

    @GetMapping("/list")
    public Result<List<MessageDTO>> list(
            HttpServletRequest request,
            @RequestParam Long conversationId,
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(messageService.list(currentUser, conversationId, afterId, size));
    }

    @GetMapping("/unread")
    public Result<MessageReminderDTO> unreadSummary(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(messageService.getUnreadSummary(currentUser));
    }

    @PutMapping("/reminder")
    public Result<ReminderPreferenceDTO> updateReminderPreference(
            HttpServletRequest request,
            @Valid @RequestBody ReminderPreferenceRequest reminderRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(messageService.updateReminderPreference(currentUser, reminderRequest));
    }
}
