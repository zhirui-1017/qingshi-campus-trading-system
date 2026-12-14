package com.qingshi.item.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.Result;
import com.qingshi.item.dto.ItemImageUploadDTO;
import com.qingshi.item.service.ItemImageStorageService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final AuthService authService;
    private final ItemImageStorageService itemImageStorageService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ItemImageUploadDTO> upload(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file) {
        User currentUser = authService.currentUser(request);
        return Result.success(itemImageStorageService.uploadEvidence(currentUser, file));
    }
}
