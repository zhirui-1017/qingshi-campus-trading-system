package com.qingshi.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.user.entity.Message;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {
}
