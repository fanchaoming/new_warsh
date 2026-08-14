package com.laundry.controller;

import com.laundry.common.ApiResponse;
import com.laundry.security.UserContext;
import com.laundry.service.impl.LaundryOrderServiceImpl;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class   StatController {

    private final LaundryOrderServiceImpl laundryOrderService;
//

    public StatController(LaundryOrderServiceImpl laundryOrderService) {
        this.laundryOrderService = laundryOrderService;
    }

//已实现：管理员判断统一提取到 UserContext.isAdmin()，见 security/UserContext.java
    @GetMapping("/summary")
    public ApiResponse<?> summary() {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可查看统计");
        }
        Map<String, Long> data = new HashMap<>();
        data.put("todayOrders", laundryOrderService.countTodayOrders());
        data.put("monthOrders", laundryOrderService.countCurrentMonthOrders());
        return ApiResponse.success(data);
    }
    @GetMapping("/order-status-distribution")
    public ApiResponse<?> orderStatusDistribution() {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可查看统计");
        }
        return ApiResponse.success(laundryOrderService.countByStatus());
    }
}
