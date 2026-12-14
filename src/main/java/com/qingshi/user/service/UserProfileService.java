package com.qingshi.user.service;

import com.qingshi.common.BusinessException;
import com.qingshi.auth.domain.SmsPurpose;
import com.qingshi.auth.dto.SmsCodeRequest;
import com.qingshi.auth.dto.SmsCodeResponse;
import com.qingshi.auth.service.InputSafetyService;
import com.qingshi.auth.service.SmsService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qingshi.user.converter.UserConverter;
import com.qingshi.user.dto.ContactUpdateRequest;
import com.qingshi.user.dto.ProfileUpdateRequest;
import com.qingshi.user.dto.UserDTO;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserMapper userMapper;
    private final UserConverter userConverter;
    private final SmsService smsService;
    private final InputSafetyService inputSafetyService;

    public UserDTO getProfile(User currentUser) {
        return userConverter.toDto(currentUser);
    }

    public UserDTO updateProfile(User currentUser, ProfileUpdateRequest request) {
        boolean changed = false;
        User update = new User();
        update.setId(currentUser.getId());

        if (request.getNickname() != null) {
            inputSafetyService.assertSafeText(request.getNickname(), "昵称");
            update.setNickname(request.getNickname());
            changed = true;
        }
        if (request.getAvatarUrl() != null) {
            update.setAvatarUrl(request.getAvatarUrl());
            changed = true;
        }
        if (request.getGrade() != null) {
            inputSafetyService.assertSafeText(request.getGrade(), "年级");
            update.setGrade(request.getGrade());
            changed = true;
        }
        if (request.getDepartment() != null) {
            inputSafetyService.assertSafeText(request.getDepartment(), "院系");
            update.setDepartment(request.getDepartment());
            changed = true;
        }
        if (request.getCampusId() != null) {
            update.setCampusId(request.getCampusId());
            changed = true;
        }
        if (request.getBio() != null) {
            inputSafetyService.assertSafeText(request.getBio(), "简介");
            update.setBio(request.getBio());
            changed = true;
        }

        if (!changed) {
            throw new BusinessException(400, "没有需要更新的资料项");
        }

        userMapper.updateById(update);
        return userConverter.toDto(userMapper.selectById(currentUser.getId()));
    }

    public SmsCodeResponse sendPhoneBindCode(User currentUser, SmsCodeRequest request) {
        if (request.getPhone().equals(currentUser.getPhone())) {
            throw new BusinessException(40905, "该手机号已绑定当前账号");
        }
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, request.getPhone())
                .ne(User::getId, currentUser.getId()));
        if (count > 0) {
            throw new BusinessException(40906, "该手机号已绑定其他账号");
        }
        return smsService.send(request.getPhone(), SmsPurpose.BIND_PHONE);
    }

    public UserDTO updateContact(User currentUser, ContactUpdateRequest request) {
        boolean phoneChanged = !request.getPhone().equals(currentUser.getPhone());
        if (phoneChanged) {
            if (request.getSmsCode() == null || request.getSmsCode().isBlank()) {
                throw new BusinessException(40104, "更换手机号需要短信验证码");
            }
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, request.getPhone())
                    .ne(User::getId, currentUser.getId()));
            if (count > 0) {
                throw new BusinessException(40906, "该手机号已绑定其他账号");
            }
            smsService.verify(request.getPhone(), SmsPurpose.BIND_PHONE, request.getSmsCode());
        }

        User update = new User();
        update.setId(currentUser.getId());
        boolean changed = false;
        if (phoneChanged) {
            update.setPhone(request.getPhone());
            changed = true;
        }
        if (request.getDeliveryLocation() != null) {
            inputSafetyService.assertSafeText(request.getDeliveryLocation(), "交付地点");
            update.setDeliveryLocation(request.getDeliveryLocation());
            changed = true;
        }
        if (!changed) {
            throw new BusinessException(400, "没有需要更新的联系方式");
        }
        userMapper.updateById(update);
        return userConverter.toDto(userMapper.selectById(currentUser.getId()));
    }
}
