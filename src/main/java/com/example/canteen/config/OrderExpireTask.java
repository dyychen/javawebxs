package com.example.canteen.config;

import com.example.canteen.service.OrderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每 30 秒扫描超过支付时限的待支付订单，自动取消并回补库存。
 */
@Component
public class OrderExpireTask {

    private final OrderService orderService;

    public OrderExpireTask(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 30000)
    public void cancelOverdueOrders() {
        orderService.cancelOverdue();
    }
}
