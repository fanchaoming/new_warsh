package com.laundry.dto;

import javax.validation.constraints.NotNull;

public class CreateOrderRequest {
    @NotNull(message = "serviceId不能为空")
    private Long serviceId;

    public Long getServiceId() { return serviceId; }
    public void setServiceId(Long serviceId) { this.serviceId = serviceId; }
}
