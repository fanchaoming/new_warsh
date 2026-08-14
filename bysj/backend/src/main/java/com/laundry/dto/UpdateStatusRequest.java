package com.laundry.dto;

import javax.validation.constraints.NotBlank;

public class UpdateStatusRequest {
    @NotBlank(message = "status不能为空")
    private String status;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
