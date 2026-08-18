package com.laundry.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.laundry.common.OrderStatus;
import com.laundry.dto.OrderDetailResponse;
import com.laundry.entity.LaundryOrder;
import com.laundry.entity.LaundryService;
import com.laundry.mapper.LaundryOrderMapper;
import com.laundry.service.LaundryOrderService;
import com.laundry.service.LaundryServiceService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LaundryOrderServiceImpl extends ServiceImpl<LaundryOrderMapper, LaundryOrder> implements LaundryOrderService {

    private final LaundryServiceService laundryServiceService;

    public LaundryOrderServiceImpl(LaundryServiceService laundryServiceService) {
        this.laundryServiceService = laundryServiceService;
    }
//    展示订单
    @Override
    public IPage<OrderDetailResponse> pageOrders(int page, int size, String status, String keyword) {
        Page<OrderDetailResponse> p = new Page<>(page, size);
        return baseMapper.selectOrderPage(p, status, keyword);
    }//想一下这应该是分页自带的类
//创建订单
    @Override
    public LaundryOrder createOrder(Long userId, Long serviceId) {
        LaundryService service = laundryServiceService.getById(serviceId);
        if (service == null) {
            throw new RuntimeException("服务不存在");
        }

        LaundryOrder order = new LaundryOrder();
        order.setUserId(userId);
        order.setServiceId(serviceId);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalPrice(service.getPrice());
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        save(order);
        return order;
    }
//查看我的订单
    @Override
    public List<LaundryOrder> listByUserId(Long userId) {
        return list(new LambdaQueryWrapper<LaundryOrder>()
                .eq(LaundryOrder::getUserId, userId)
                .orderByDesc(LaundryOrder::getCreateTime));
    }
//按洗涤情况筛选
    @Override
    public List<LaundryOrder> listAllByStatus(String status) {
        LambdaQueryWrapper<LaundryOrder> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.trim().isEmpty()) {
            wrapper.eq(LaundryOrder::getStatus, status);
        }
        wrapper.orderByDesc(LaundryOrder::getCreateTime);
        return list(wrapper);
    }
//确认取件
    @Override
    public LaundryOrder updateStatus(Long orderId, String status) {
        if (!isValidStatus(status)) {
            throw new RuntimeException("状态不合法");
        }
        LaundryOrder order = getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        order.setStatus(status);
        order.setUpdateTime(LocalDateTime.now());
        updateById(order);
        return order;
    }
//本日订单
    public long countTodayOrders() {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = LocalDate.now().atTime(LocalTime.MAX);
        return count(new LambdaQueryWrapper<LaundryOrder>().between(LaundryOrder::getCreateTime, start, end));
    }
//本月订单
    public long countCurrentMonthOrders() {
        LocalDate firstDay = LocalDate.now().withDayOfMonth(1);
        LocalDateTime start = firstDay.atStartOfDay();
        LocalDateTime end = LocalDateTime.now();
        return count(new LambdaQueryWrapper<LaundryOrder>().between(LaundryOrder::getCreateTime, start, end));
    }
//按洗涤情况计数
    public Map<String, Long> countByStatus() {
        Map<String, Long> result = new HashMap<>();
        result.put(OrderStatus.PENDING, count(new LambdaQueryWrapper<LaundryOrder>().eq(LaundryOrder::getStatus, OrderStatus.PENDING)));
        result.put(OrderStatus.WASHING, count(new LambdaQueryWrapper<LaundryOrder>().eq(LaundryOrder::getStatus, OrderStatus.WASHING)));
        result.put(OrderStatus.WAIT_PICKUP, count(new LambdaQueryWrapper<LaundryOrder>().eq(LaundryOrder::getStatus, OrderStatus.WAIT_PICKUP)));
        result.put(OrderStatus.COMPLETED, count(new LambdaQueryWrapper<LaundryOrder>().eq(LaundryOrder::getStatus, OrderStatus.COMPLETED)));
        return result;
    }
//是否为合理的状态
    private boolean isValidStatus(String status) {
        return Arrays.asList(OrderStatus.PENDING, OrderStatus.WASHING, OrderStatus.WAIT_PICKUP, OrderStatus.COMPLETED)
                .contains(status);
    }
}
