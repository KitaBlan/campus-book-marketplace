package com.campus.bookmarket.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SensitiveWordRequest {

    @NotBlank(message = "敏感词不能为空")
    @Size(max = 50, message = "敏感词过长")
    private String word;

    @NotNull(message = "敏感等级不能为空")
    @Min(value = 1, message = "敏感等级为1-3")
    @Max(value = 3, message = "敏感等级为1-3")
    private Integer level;

    @Size(max = 30, message = "分类过长")
    private String category;
}
