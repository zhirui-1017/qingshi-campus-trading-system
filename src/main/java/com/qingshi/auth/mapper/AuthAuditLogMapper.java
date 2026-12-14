package com.qingshi.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.auth.entity.AuthAuditLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuthAuditLogMapper extends BaseMapper<AuthAuditLog> {
}
