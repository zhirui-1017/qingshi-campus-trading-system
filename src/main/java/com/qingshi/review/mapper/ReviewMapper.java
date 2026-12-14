package com.qingshi.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.review.dto.ReviewSummaryDTO;
import com.qingshi.review.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    @Select("""
            SELECT AVG(rating)
            FROM review
            WHERE reviewee_id = #{userId}
              AND display_status = 'VISIBLE'
            """)
    BigDecimal averageVisibleRating(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT reviewee_id AS userId,
                   AVG(rating) AS averageRating,
                   COUNT(*) AS reviewCount
            FROM review
            WHERE display_status = 'VISIBLE'
              AND reviewee_id IN
              <foreach collection="userIds" item="id" open="(" separator="," close=")">
                #{id}
              </foreach>
            GROUP BY reviewee_id
            </script>
            """)
    List<ReviewSummaryDTO> selectVisibleSummaries(@Param("userIds") List<Long> userIds);
}
