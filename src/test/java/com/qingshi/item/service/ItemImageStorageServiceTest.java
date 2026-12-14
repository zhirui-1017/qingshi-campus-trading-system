package com.qingshi.item.service;

import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.common.BusinessException;
import com.qingshi.item.config.ItemImageProperties;
import com.qingshi.item.dto.ItemImageUploadDTO;
import com.qingshi.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ItemImageStorageServiceTest {

    @TempDir
    Path tempDir;

    private ItemImageProperties properties;
    private ItemImageStorageService storageService;

    @BeforeEach
    void setUp() {
        properties = new ItemImageProperties();
        properties.setStorageDir(tempDir.toString());
        properties.setPublicBaseUrl("/uploads/items");
        properties.setMaxSizeBytes(1024);
        storageService = new ItemImageStorageService(properties);
    }

    @Test
    void uploadStoresValidatedImageAndReturnsAccessibleUrl() throws Exception {
        byte[] png = new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0, 0, 0, 0
        };
        MockMultipartFile file = new MockMultipartFile("file", "book.png", "image/png", png);

        ItemImageUploadDTO result = storageService.upload(verifiedUser(), file);

        assertThat(result.getUrl()).startsWith("/uploads/items/").endsWith(".png");
        assertThat(result.getContentType()).isEqualTo("image/png");
        assertThat(result.getSize()).isEqualTo(png.length);
        assertThat(Files.exists(tempDir.resolve(result.getFileName()))).isTrue();
    }

    @Test
    void uploadRejectsUnverifiedUserAndNonImageContent() {
        MockMultipartFile png = new MockMultipartFile(
                "file",
                "book.png",
                "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}
        );
        User unverified = verifiedUser();
        unverified.setAuthStatus(AuthStatus.UNVERIFIED);

        assertThatThrownBy(() -> storageService.upload(unverified, png))
                .isInstanceOf(AuthForbiddenException.class);

        MockMultipartFile text = new MockMultipartFile("file", "fake.png", "image/png", "hello".getBytes());
        assertThatThrownBy(() -> storageService.upload(verifiedUser(), text))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("仅支持");
    }

    private User verifiedUser() {
        User user = new User();
        user.setId(1L);
        user.setAuthStatus(AuthStatus.VERIFIED);
        user.setStatus("ACTIVE");
        return user;
    }
}
