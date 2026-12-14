package com.qingshi.user.service;

import com.qingshi.user.entity.CreditLog;
import com.qingshi.user.entity.User;
import com.qingshi.user.mapper.CreditLogMapper;
import com.qingshi.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CreditServiceTest {

    @Test
    void addScoreWritesCampusVerifiedLogWithApplyId() {
        UserMapper userMapper = mock(UserMapper.class);
        CreditLogMapper creditLogMapper = mock(CreditLogMapper.class);
        User user = user(7L, 100);
        when(userMapper.selectByIdForUpdate(7L)).thenReturn(user);
        when(creditLogMapper.selectCount(any())).thenReturn(0L);
        CreditService service = new CreditService(userMapper, creditLogMapper);

        int actualDelta = service.addScore(
                7L,
                10,
                CreditService.REASON_CAMPUS_VERIFIED,
                88L
        );

        assertThat(actualDelta).isEqualTo(10);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(userCaptor.capture());
        assertThat(userCaptor.getValue().getCreditScore()).isEqualTo(110);

        ArgumentCaptor<CreditLog> logCaptor = ArgumentCaptor.forClass(CreditLog.class);
        verify(creditLogMapper).insert(logCaptor.capture());
        CreditLog log = logCaptor.getValue();
        assertThat(log.getUserId()).isEqualTo(7L);
        assertThat(log.getDelta()).isEqualTo(10);
        assertThat(log.getReason()).isEqualTo("CAMPUS_VERIFIED");
        assertThat(log.getRefId()).isEqualTo(88L);
    }

    @Test
    void addScoreSkipsDuplicateReasonAndReference() {
        UserMapper userMapper = mock(UserMapper.class);
        CreditLogMapper creditLogMapper = mock(CreditLogMapper.class);
        when(userMapper.selectByIdForUpdate(7L)).thenReturn(user(7L, 110));
        when(creditLogMapper.selectCount(any())).thenReturn(1L);
        CreditService service = new CreditService(userMapper, creditLogMapper);

        int actualDelta = service.addScore(
                7L,
                10,
                CreditService.REASON_CAMPUS_VERIFIED,
                88L
        );

        assertThat(actualDelta).isZero();
        verify(userMapper, never()).updateById(any(User.class));
        verify(creditLogMapper, never()).insert(any(CreditLog.class));
    }

    private User user(Long id, int creditScore) {
        User user = new User();
        user.setId(id);
        user.setCreditScore(creditScore);
        return user;
    }
}
