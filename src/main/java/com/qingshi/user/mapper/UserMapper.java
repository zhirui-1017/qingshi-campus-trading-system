package com.qingshi.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
                   role, status, status_reason, status_updated_by, status_updated_at,
                   created_at, updated_at
            FROM `user`
            WHERE id = #{id}
            FOR UPDATE
            """)
    User selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            <script>
            SELECT id, openid, student_no, real_name, campus_email, nickname, avatar_url,
                   phone, grade, department, campus_id, delivery_location, bio,
                   certification_status AS authStatus, credit_score, message_reminder_enabled,
                   role, status, status_reason, status_updated_by, status_updated_at,
                   created_at, updated_at
            FROM `user`
            <where>
                <if test="keyword != null and keyword != ''">
                    AND (
                        nickname LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR real_name LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR student_no LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR phone LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR campus_email LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                    )
                </if>
                <if test="status != null and status != ''">
                    AND status = #{status}
                </if>
            </where>
            ORDER BY created_at DESC, id DESC
            </script>
            """)
    Page<User> searchAdmin(
            Page<User> page,
            @Param("keyword") String keyword,
            @Param("status") String status);
}
