package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AuditRequest {

    @NotBlank(message = "审核动作不能为空")
    @Pattern(regexp = "approve|reject|republish", message = "审核动作不合法")
    private String action;

    @Size(max = 200, message = "原因过长")
    private String reason;
}
