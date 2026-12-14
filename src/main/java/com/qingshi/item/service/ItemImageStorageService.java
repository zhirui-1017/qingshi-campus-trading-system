package com.qingshi.item.service;

import com.qingshi.auth.domain.AuthStatus;
import com.qingshi.auth.exception.AuthForbiddenException;
import com.qingshi.auth.exception.UnauthorizedException;
import com.qingshi.common.BusinessException;
import com.qingshi.item.config.ItemImageProperties;
import com.qingshi.item.dto.ItemImageUploadDTO;
import com.qingshi.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ItemImageStorageService {

    private final ItemImageProperties properties;

    public ItemImageUploadDTO upload(User currentUser, MultipartFile file) {
        requireVerified(currentUser);
        return store(file);
    }

    public ItemImageUploadDTO uploadEvidence(User currentUser, MultipartFile file) {
        requireAuthenticated(currentUser);
        return store(file);
    }

    private ItemImageUploadDTO store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择需要上传的图片");
        }
        if (file.getSize() > properties.getMaxSizeBytes()) {
            throw new BusinessException(400, "单张图片不能超过 5 MB");
        }

        ImageFormat format = detectFormat(file);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + format.extension();
        Path storageDir = Paths.get(properties.getStorageDir()).toAbsolutePath().normalize();
        Path target = storageDir.resolve(fileName).normalize();
        if (!target.startsWith(storageDir)) {
            throw new BusinessException(400, "图片文件名不合法");
        }

        try {
            Files.createDirectories(storageDir);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, target);
            }
        } catch (IOException exception) {
            throw new BusinessException(500, "图片保存失败");
        }

        return new ItemImageUploadDTO(
                buildPublicUrl(fileName),
                fileName,
                format.contentType(),
                file.getSize()
        );
    }

    private ImageFormat detectFormat(MultipartFile file) {
        byte[] header;
        try (InputStream inputStream = file.getInputStream()) {
            header = inputStream.readNBytes(12);
        } catch (IOException exception) {
            throw new BusinessException(400, "无法读取图片内容");
        }

        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return new ImageFormat("jpg", "image/jpeg");
        }
        if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 0x50
                && header[2] == 0x4E
                && header[3] == 0x47
                && header[4] == 0x0D
                && header[5] == 0x0A
                && header[6] == 0x1A
                && header[7] == 0x0A) {
            return new ImageFormat("png", "image/png");
        }
        if (header.length >= 6
                && startsWith(header, new byte[]{'G', 'I', 'F', '8'})
                && (header[4] == '7' || header[4] == '9')
                && header[5] == 'a') {
            return new ImageFormat("gif", "image/gif");
        }
        if (header.length >= 12
                && startsWith(header, new byte[]{'R', 'I', 'F', 'F'})
                && isWebpAtOffsetEight(header)) {
            return new ImageFormat("webp", "image/webp");
        }
        throw new BusinessException(400, "仅支持 JPG、PNG、GIF、WEBP 格式图片");
    }

    private boolean startsWith(byte[] source, byte[] prefix) {
        for (int index = 0; index < prefix.length; index++) {
            if (source[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private boolean isWebpAtOffsetEight(byte[] header) {
        return header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
    }

    private String buildPublicUrl(String fileName) {
        String baseUrl = properties.getPublicBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = "/uploads/items";
        }
        baseUrl = baseUrl.trim();
        if (!baseUrl.startsWith("/") && !baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            baseUrl = "/" + baseUrl;
        }
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl + "/" + fileName;
    }

    private void requireVerified(User currentUser) {
        requireAuthenticated(currentUser);
        if (!AuthStatus.VERIFIED.equals(currentUser.getAuthStatus())) {
            throw new AuthForbiddenException("仅完成校园认证的用户可上传商品图片");
        }
    }

    private void requireAuthenticated(User currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("请先登录");
        }
    }

    private record ImageFormat(String extension, String contentType) {
    }
}
