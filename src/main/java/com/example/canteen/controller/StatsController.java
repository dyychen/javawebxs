package com.example.canteen.controller;

import com.example.canteen.common.Result;
import com.example.canteen.common.UserSession;
import com.example.canteen.entity.Dish;
import com.example.canteen.entity.User;
import com.example.canteen.entity.Order;
import com.example.canteen.service.DishService;
import com.example.canteen.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 营业统计与数据导出
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final OrderService orderService;
    private final UserSession userSession;
    private final DishService dishService;

    public StatsController(OrderService orderService, UserSession userSession, DishService dishService) {
        this.orderService = orderService;
        this.userSession = userSession;
        this.dishService = dishService;
    }

    /**
     * 营业统计概览（商家或管理员）
     * @return 订单数、营收、状态分布、销量排行、错峰时段分布
     */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview(HttpServletRequest request) {
        userSession.requireRole(request, "admin", "merchant");
        return Result.ok(orderService.statistics());
    }

    /**
     * 导出订单 CSV：管理员导出全部，商家导出本窗口订单
     * @return CSV 文本
     */
    @GetMapping("/export")
    public Result<String> export(HttpServletRequest request) {
        User current = userSession.requireUser(request);
        userSession.requireRole(request, "admin", "merchant");
        List<Order> orders = "admin".equals(current.getRole())
                ? orderService.listAll()
                : orderService.listForMerchant(current.getId());
        StringBuilder sb = new StringBuilder();
        sb.append("订单号,编号,学生,窗口,金额,状态,取餐码,预约取餐时间,下单时间\n");
        for (Order o : orders) {
            sb.append(o.getOrderNo()).append(',')
                    .append(o.getId()).append(',')
                    .append(nullToEmpty(o.getUserName())).append(',')
                    .append(nullToEmpty(o.getWindowName())).append(',')
                    .append(o.getAmount()).append(',')
                    .append(statusText(o.getStatus())).append(',')
                    .append(nullToEmpty(o.getPickupCode())).append(',')
                    .append(nullToEmpty(o.getPickupTime())).append(',')
                    .append(o.getCreateTime()).append('\n');
        }
        return Result.ok(sb.toString());
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /**
     * 导出菜品 CSV：管理员导出全部菜品，商家导出本窗口菜品
     * @return CSV 文本，含名称、分类、窗口、价格、库存、销量、状态
     */
    @GetMapping("/dishes/export")
    public Result<String> exportDishes(HttpServletRequest request) {
        User current = userSession.requireUser(request);
        userSession.requireRole(request, "admin", "merchant");
        List<Dish> dishes = "admin".equals(current.getRole())
                ? dishService.list(null, null, null, null)
                : dishService.list(null, null, null, current.getId());
        StringBuilder sb = new StringBuilder();
        sb.append("菜品编号,菜品名称,分类,所属窗口,价格,库存,销量,状态\n");
        for (Dish d : dishes) {
            sb.append(d.getId()).append(',')
                    .append(nullToEmpty(d.getName())).append(',')
                    .append(nullToEmpty(d.getCategoryName())).append(',')
                    .append(nullToEmpty(d.getWindowName())).append(',')
                    .append(d.getPrice()).append(',')
                    .append(d.getStock()).append(',')
                    .append(d.getSales()).append(',')
                    .append(d.getStatus() != null && d.getStatus() == 1 ? "在售" : "下架")
                    .append('\n');
        }
        return Result.ok(sb.toString());
    }

    private String statusText(String status) {
        switch (status == null ? "" : status) {
            case "PENDING_PAY": return "待支付";
            case "PAID": return "待取餐";
            case "PICKED": return "已完成";
            case "CANCELLED": return "已取消";
            default: return status;
        }
    }
}
