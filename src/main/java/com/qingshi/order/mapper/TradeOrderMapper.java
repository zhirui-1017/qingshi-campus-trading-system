package com.qingshi.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.qingshi.order.entity.TradeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {

    @Select("""
            SELECT id, order_no, item_id, buyer_id, seller_id, campus_id, amount,
                   delivery_method, delivery_info, buyer_delivery_info, buyer_delivery_time,
                   status, cancel_reason, remark, create_time, confirm_time, deliver_time,
                   complete_time
            FROM trade_order
            WHERE id = #{id}
            FOR UPDATE
            """)
    TradeOrder selectByIdForUpdate(@Param("id") Long id);
}
