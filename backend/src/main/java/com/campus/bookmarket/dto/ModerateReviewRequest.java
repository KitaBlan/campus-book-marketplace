package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ModerateReviewRequest {

    @NotBlank(message = "审核动作不能为空")
    @Pattern(regexp = "^(approve|reject)$", message = "审核动作不合法")
    private String action;

    @Size(max = 200, message = "审核说明不能超过200字")
    private String note;
}
