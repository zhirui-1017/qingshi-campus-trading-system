package com.qingshi.order.controller;

import com.qingshi.auth.service.AuthService;
import com.qingshi.common.PageResult;
import com.qingshi.common.Result;
import com.qingshi.order.dto.AfterSaleRequest;
import com.qingshi.order.dto.CancelOrderRequest;
import com.qingshi.order.dto.CreateOrderRequest;
import com.qingshi.order.dto.DeliverOrderRequest;
import com.qingshi.order.dto.RejectOrderRequest;
import com.qingshi.order.dto.TradeOrderDTO;
import com.qingshi.order.dto.TradeOrderDetailDTO;
import com.qingshi.order.service.OrderPaymentService;
import com.qingshi.order.service.TradeOrderService;
import com.qingshi.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class TradeOrderController {

    private final AuthService authService;
    private final TradeOrderService tradeOrderService;
    private final OrderPaymentService orderPaymentService;

    @PostMapping
    public Result<TradeOrderDTO> create(
            HttpServletRequest request,
            @Valid @RequestBody CreateOrderRequest createRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.create(currentUser, createRequest));
    }

    @PostMapping("/{id}/confirm")
    public Result<TradeOrderDTO> confirm(HttpServletRequest request, @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.confirm(currentUser, id));
    }

    @PostMapping("/{id}/reject")
    public Result<TradeOrderDTO> reject(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectOrderRequest rejectRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.reject(currentUser, id, rejectRequest));
    }

    @PostMapping("/{id}/deliver")
    public Result<TradeOrderDTO> deliver(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody DeliverOrderRequest deliverRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.deliver(currentUser, id, deliverRequest));
    }

    @PostMapping("/{id}/delivery-record")
    public Result<TradeOrderDTO> recordBuyerDelivery(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody DeliverOrderRequest deliverRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.recordBuyerDelivery(
                currentUser,
                id,
                deliverRequest
        ));
    }

    @PostMapping("/{id}/confirm-receipt")
    public Result<TradeOrderDTO> confirmReceipt(
            HttpServletRequest request,
            @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.confirmReceipt(currentUser, id));
    }

    @PostMapping("/{id}/cancel")
    public Result<TradeOrderDTO> cancel(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody CancelOrderRequest cancelRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.cancel(currentUser, id, cancelRequest));
    }

    @PostMapping("/{id}/after-sale")
    public Result<TradeOrderDTO> afterSale(
            HttpServletRequest request,
            @PathVariable Long id,
            @Valid @RequestBody AfterSaleRequest afterSaleRequest) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.afterSale(currentUser, id, afterSaleRequest));
    }

    @PostMapping("/{id}/pay")
    public Result<Void> pay(HttpServletRequest request, @PathVariable Long id) {
        authService.currentUser(request);
        orderPaymentService.createPayment(id);
        return Result.success();
    }

    @PostMapping("/{id}/refund")
    public Result<Void> refund(HttpServletRequest request, @PathVariable Long id) {
        authService.currentUser(request);
        orderPaymentService.refund(id);
        return Result.success();
    }

    @PostMapping("/{id}/escrow")
    public Result<Void> createEscrow(HttpServletRequest request, @PathVariable Long id) {
        authService.currentUser(request);
        orderPaymentService.createEscrow(id);
        return Result.success();
    }

    @GetMapping("/my")
    public Result<PageResult<TradeOrderDTO>> myOrders(
            HttpServletRequest request,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long campusId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.listMyOrders(
                currentUser,
                role,
                status,
                campusId,
                startTime,
                endTime,
                page,
                size
        ));
    }

    @GetMapping("/{id}")
    public Result<TradeOrderDetailDTO> getDetail(
            HttpServletRequest request,
            @PathVariable Long id) {
        User currentUser = authService.currentUser(request);
        return Result.success(tradeOrderService.getDetail(currentUser, id));
    }
}
