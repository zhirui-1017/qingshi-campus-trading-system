package com.qingshi.item.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.qingshi.item.entity.Item;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

@Mapper
public interface ItemMapper extends BaseMapper<Item> {

    Page<Item> searchOnSale(
            Page<Item> page,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            @Param("campusId") Long campusId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("condition") String condition,
            @Param("currentCampusId") Long currentCampusId,
            @Param("sort") String sort);
}
