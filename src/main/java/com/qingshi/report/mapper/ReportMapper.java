package com.qingshi.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.report.entity.Report;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReportMapper extends BaseMapper<Report> {

    @Select("""
            SELECT id, reporter_id, target_type, target_id, campus_id, reason, description,
                   evidence_urls, status, handle_action, handler_id, handle_result, handled_at,
                   created_at
            FROM report
            WHERE id = #{id}
            FOR UPDATE
            """)
    Report selectByIdForUpdate(@Param("id") Long id);
}
