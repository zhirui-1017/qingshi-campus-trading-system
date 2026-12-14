package com.qingshi.item.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.item.entity.Item;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ItemMapper extends BaseMapper<Item> {
}
