package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ReportRequest {

    @NotBlank(message = "举报对象类型不能为空")
    @Pattern(regexp = "^(book|review|message|user)$", message = "举报对象类型不合法")
    private String targetType;

    @NotNull(message = "举报对象不能为空")
    private Long targetId;

    @NotBlank(message = "举报原因不能为空")
    private String reasonCode;

    @Size(max = 500, message = "补充说明不能超过500字")
    private String description;

    @Size(max = 9, message = "最多上传9张凭证")
    private List<String> images;
}
