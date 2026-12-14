package com.qingshi.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.review.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    @Select("""
            SELECT AVG(rating)
            FROM review
            WHERE reviewee_id = #{userId}
              AND display_status = 'VISIBLE'
            """)
    BigDecimal averageVisibleRating(@Param("userId") Long userId);
}
