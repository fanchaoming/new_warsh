package com.laundry.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.laundry.common.ApiResponse;
import com.laundry.common.OrderStatus;
import com.laundry.dto.CreateOrderRequest;
import com.laundry.dto.OrderDetailResponse;
import com.laundry.dto.UpdateStatusRequest;
import com.laundry.entity.LaundryOrder;
import com.laundry.entity.LaundryService;
import com.laundry.entity.User;
import com.laundry.security.LoginUser;
import com.laundry.security.UserContext;
import com.laundry.service.LaundryOrderService;
import com.laundry.service.LaundryServiceService;
import com.laundry.service.UserService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final LaundryOrderService laundryOrderService;
    private final LaundryServiceService laundryServiceService;
    private final UserService userService;
//实现了分页功能，同时还提供了查找功能
    public static void  main(){
//
    }
    public OrderController(LaundryOrderService laundryOrderService, LaundryServiceService laundryServiceService, UserService userService) {
        this.laundryOrderService = laundryOrderService;
        this.laundryServiceService = laundryServiceService;
        this.userService = userService;
    }
//这个@validated就是用来验证是否为返回对象类型的，还有非空判断
// @NotBlank(message = "username不能为空")也是在这里进行校检，若是校检失败因该会报错
    @PostMapping//@PostMapping 不写路径，默认就是OrderController类路径，即"/api/orders"路径
    public ApiResponse<?> createOrder(@Validated @RequestBody CreateOrderRequest request) {
        LoginUser loginUser = currentUser();
        if (!UserContext.isCustomer()) {
            return ApiResponse.forbidden("仅顾客可下单");
        }
        LaundryOrder order = laundryOrderService.createOrder(loginUser.getUserId(), request.getServiceId());
        return ApiResponse.success("下单成功", order);
    }//

    @GetMapping("/mine")
    public ApiResponse<List<LaundryOrder>> myOrders() {
        LoginUser loginUser = currentUser();
        if (!UserContext.isCustomer()) {
            return ApiResponse.forbidden("仅顾客可查看我的订单");
        }
        return ApiResponse.success(laundryOrderService.listByUserId(loginUser.getUserId()));
    }
//确认取件
    @PostMapping("/{id}/confirm")
    public ApiResponse<?> confirmPickup(@PathVariable Long id) {
        LoginUser loginUser = currentUser();
        if (!UserContext.isCustomer()) {
            return ApiResponse.forbidden("仅顾客可确认取件");
        }
        LaundryOrder order = laundryOrderService.getById(id);
        if (order == null || !order.getUserId().equals(loginUser.getUserId())) {
            return ApiResponse.fail("订单不存在");
        }
        if (!OrderStatus.WAIT_PICKUP.equals(order.getStatus())) {
            return ApiResponse.fail("只有待取件订单可确认");
        }
        return ApiResponse.success("确认取件成功", laundryOrderService.updateStatus(id, OrderStatus.COMPLETED));
    }

//    @GetMapping
//    public ApiResponse<?> listAll(@RequestParam(required = false) String status) {
//        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可查看全部订单");
//        return ApiResponse.success(laundryOrderService.listAllByStatus(status));
//    }
    @GetMapping
    public ApiResponse<IPage<OrderDetailResponse>> listAll(
            @RequestParam(defaultValue = "1") int page,//这里是从前端访问地址获取到的page参数，默认值是1
            @RequestParam(defaultValue = "10") int size,//这里是从前端访问地址获取到的size参数，默认值是10
            @RequestParam(required = false) String status,//这里是从前端访问地址获取到的"订单状态"参数，不是必须传的
            @RequestParam(required = false) String keyword) {//搜索框输入的查找词，不是必须传
        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可查看全部订单");
        return ApiResponse.success(laundryOrderService.pageOrders(page, size, status, keyword));
    }

    @GetMapping("/{id}")
    public ApiResponse<?> detail(@PathVariable Long id) {
        LoginUser loginUser = currentUser();
        if (loginUser == null) {
            return ApiResponse.unauthorized("请先登录");
        }

        LaundryOrder order = laundryOrderService.getById(id);
        if (order == null) {
            return ApiResponse.fail("订单不存在");
        }

        boolean admin = UserContext.isAdmin();
        if (!admin && !order.getUserId().equals(loginUser.getUserId())) {
            return ApiResponse.forbidden("无权限查看该订单");
        }

        LaundryService service = laundryServiceService.getById(order.getServiceId());
        User user = userService.getById(order.getUserId());

        OrderDetailResponse detail = new OrderDetailResponse();
        detail.setId(order.getId());
        detail.setUserId(order.getUserId());
        detail.setUsername(user != null ? user.getUsername() : "-");
        detail.setPhone(user != null ? user.getPhone() : "-");
        detail.setServiceId(order.getServiceId());
        detail.setServiceName(service != null ? service.getName() : "-");
        detail.setServiceDescription(service != null ? service.getDescription() : "-");
        detail.setStatus(order.getStatus());
        detail.setTotalPrice(order.getTotalPrice());
        detail.setCreateTime(order.getCreateTime());
        detail.setUpdateTime(order.getUpdateTime());
        return ApiResponse.success(detail);
    }

    @PutMapping("/{id}/status")
    public ApiResponse<?> updateStatus(@PathVariable Long id, @Validated @RequestBody UpdateStatusRequest request) {
        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可更新状态");
        return ApiResponse.success("更新成功", laundryOrderService.updateStatus(id, request.getStatus()));
    }

    private LoginUser currentUser() {
        return UserContext.get();
    }
}
