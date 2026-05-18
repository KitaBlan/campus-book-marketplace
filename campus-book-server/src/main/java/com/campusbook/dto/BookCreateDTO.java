package com.campusbook.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class BookCreateDTO {
    @NotBlank(message = "书名不能为空")
    @Size(max = 200, message = "书名不能超过200个字符")
    private String title;

    @NotBlank(message = "作者不能为空")
    @Size(max = 100, message = "作者不能超过100个字符")
    private String author;

    @Size(max = 20, message = "ISBN不能超过20个字符")
    private String isbn;

    @DecimalMin(value = "0.01", message = "原价必须大于0")
    private BigDecimal originalPrice;

    @NotNull(message = "售价不能为空")
    @DecimalMin(value = "0.01", message = "售价必须大于0")
    private BigDecimal price;

    @NotNull(message = "成色不能为空")
    @Min(value = 1, message = "成色取值范围为1-5")
    @Max(value = 5, message = "成色取值范围为1-5")
    private Integer conditionLevel;

    @NotNull(message = "分类不能为空")
    private Integer categoryId;

    @Size(max = 2000, message = "描述不能超过2000个字符")
    private String description;

    @Size(max = 255, message = "封面图片地址不能超过255个字符")
    private String coverImage;

    @Size(max = 9, message = "最多上传9张图片")
    private List<String> imageUrls;
}
