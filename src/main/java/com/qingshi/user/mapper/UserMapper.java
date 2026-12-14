package com.qingshi.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.user.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    @Select("""
            SELECT id, openid, student_no, real_name, campus_email, nickname, avatar_url,
                   phone, password, grade, department, campus_id, delivery_location, bio,
                   certification_status AS authStatus, credit_score, message_reminder_enabled,
                   role, status,
                   created_at, updated_at
            FROM `user`
            WHERE id = #{id}
            FOR UPDATE
            """)
    User selectByIdForUpdate(@Param("id") Long id);
}
