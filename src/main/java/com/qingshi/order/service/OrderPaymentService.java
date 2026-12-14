package com.qingshi.order.service;

import com.qingshi.common.BusinessException;
import org.springframework.stereotype.Service;

/**
 * Reserved payment extension points. The MVP does not move real funds.
 */
@Service
public class OrderPaymentService {

    private static final String UNSUPPORTED_MESSAGE =
            "MVP 暂未接入在线支付、退款与担保交易";

    public void createPayment(Long orderId) {
        throw unsupported();
    }

    public void refund(Long orderId) {
        throw unsupported();
    }

    public void createEscrow(Long orderId) {
        throw unsupported();
    }

    private BusinessException unsupported() {
        return new BusinessException(501, UNSUPPORTED_MESSAGE);
    }
}
