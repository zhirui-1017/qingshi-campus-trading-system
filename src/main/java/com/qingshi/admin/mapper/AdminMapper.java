package com.qingshi.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.admin.dto.AdminOverviewDTO;
import com.qingshi.admin.entity.Admin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminMapper extends BaseMapper<Admin> {

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM `user`) AS user_count,
                (SELECT COUNT(*) FROM `user` WHERE certification_status = 'VERIFIED') AS verified_user_count,
                (SELECT COUNT(*) FROM item) AS item_count,
                (SELECT COUNT(*) FROM item WHERE status = 'ON_SALE') AS on_sale_item_count,
                (SELECT COUNT(*) FROM trade_order) AS order_count,
                (SELECT COUNT(*) FROM trade_order WHERE status = 'COMPLETED') AS completed_order_count,
                COALESCE((SELECT SUM(amount) FROM trade_order WHERE status = 'COMPLETED'), 0) AS completed_amount,
                (SELECT COUNT(*) FROM report WHERE status = 'PENDING') AS pending_report_count,
                (SELECT COUNT(*) FROM item WHERE status = 'PENDING') AS pending_item_count
            """)
    AdminOverviewDTO selectOverview();
}
