package com.qingshi.user.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.user.dto.ConversationDTO;
import com.qingshi.user.dto.CreateConversationRequest;
import com.qingshi.user.entity.User;
import com.qingshi.user.service.ConversationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/conversation")
@RequiredArgsConstructor
public class ConversationController {

    private final AuthService authService;
    private final ConversationService conversationService;

    @PostMapping
    public Result<ConversationDTO> getOrCreate(
            HttpServletRequest request,
            @Valid @RequestBody CreateConversationRequest createRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(conversationService.getOrCreate(currentUser, createRequest));
    }

    @GetMapping("/my")
    public Result<List<ConversationDTO>> myConversations(HttpServletRequest request) {
        User currentUser = authService.currentUser(request);
        return Result.success(conversationService.listMine(currentUser));
    }
}
