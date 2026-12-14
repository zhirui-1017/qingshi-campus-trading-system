package com.qingshi.item.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.qingshi.item.entity.Item;
import com.qingshi.item.entity.ItemStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
            @Param("deliveryMethod") String deliveryMethod,
            @Param("currentCampusId") Long currentCampusId,
            @Param("sort") String sort);

    List<Item> selectRelated(
            @Param("excludeId") Long excludeId,
            @Param("categoryId") Long categoryId,
            @Param("currentCampusId") Long currentCampusId,
            @Param("limit") int limit);

    @Update("UPDATE item SET view_count = view_count + 1 WHERE id = #{id}")
    int incrementViewCount(@Param("id") Long id);

    @Update("""
            UPDATE item
            SET status = #{status},
                audit_status = #{auditStatus},
                reject_reason = #{rejectReason,jdbcType=VARCHAR},
                reviewer_id = #{reviewerId,jdbcType=BIGINT},
                reviewed_at = #{reviewedAt,jdbcType=TIMESTAMP},
                updated_at = CURRENT_TIMESTAMP
            WHERE id = #{id}
            """)
    int updateAuditState(
            @Param("id") Long id,
            @Param("status") ItemStatus status,
            @Param("auditStatus") String auditStatus,
            @Param("rejectReason") String rejectReason,
            @Param("reviewerId") Long reviewerId,
            @Param("reviewedAt") LocalDateTime reviewedAt);
}
