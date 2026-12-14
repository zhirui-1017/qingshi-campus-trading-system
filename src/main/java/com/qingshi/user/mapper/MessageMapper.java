package com.qingshi.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.user.dto.ConversationUnreadDTO;
import com.qingshi.user.entity.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {

    @Update("""
            UPDATE message
            SET is_read = 1
            WHERE conversation_id = #{conversationId}
              AND receiver_id = #{receiverId}
              AND is_read = 0
            """)
    int markConversationRead(
            @Param("conversationId") Long conversationId,
            @Param("receiverId") Long receiverId);

    @Select("""
            <script>
            SELECT conversation_id AS conversationId, COUNT(*) AS unreadCount
            FROM message
            WHERE receiver_id = #{userId}
              AND is_read = 0
              AND conversation_id IN
              <foreach collection="conversationIds" item="id" open="(" separator="," close=")">
                #{id}
              </foreach>
            GROUP BY conversation_id
            </script>
            """)
    List<ConversationUnreadDTO> countUnreadByConversationIds(
            @Param("userId") Long userId,
            @Param("conversationIds") List<Long> conversationIds);

    @Select("""
            SELECT conversation_id AS conversationId, COUNT(*) AS unreadCount
            FROM message
            WHERE receiver_id = #{userId}
              AND is_read = 0
            GROUP BY conversation_id
            ORDER BY unreadCount DESC, conversation_id DESC
            """)
    List<ConversationUnreadDTO> countUnreadByReceiver(@Param("userId") Long userId);
}
