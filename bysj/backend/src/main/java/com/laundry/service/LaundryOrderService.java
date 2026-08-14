package com.laundry.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.laundry.entity.LaundryOrder;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.laundry.dto.OrderDetailResponse;



public interface LaundryOrderService extends IService<LaundryOrder> {
    LaundryOrder createOrder(Long userId, Long serviceId);

    List<LaundryOrder> listByUserId(Long userId);

    List<LaundryOrder> listAllByStatus(String status);

    LaundryOrder updateStatus(Long orderId, String status);

    IPage<OrderDetailResponse> pageOrders(int page, int size, String status, String keyword);
}
