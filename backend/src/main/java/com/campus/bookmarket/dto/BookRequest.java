package com.campus.bookmarket.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class BookRequest {

    @NotBlank(message = "书名不能为空")
    @Size(max = 200, message = "书名过长")
    private String title;

    @Size(max = 100, message = "作者过长")
    private String author;

    @Pattern(regexp = "^$|^[0-9Xx-]{10,17}$", message = "ISBN格式不正确")
    private String isbn;

    @Size(max = 100, message = "出版社过长")
    private String publisher;

    @Size(max = 50, message = "专业名称过长")
    private String major;

    @Size(max = 100, message = "课程名称过长")
    private String course;

    @DecimalMin(value = "0.00", message = "原价不能为负")
    private BigDecimal originalPrice;

    @NotNull(message = "售价不能为空")
    @DecimalMin(value = "0.01", message = "售价必须大于0")
    private BigDecimal price;

    @NotNull(message = "成色不能为空")
    @Min(value = 1, message = "成色为1-5级")
    @Max(value = 5, message = "成色为1-5级")
    private Integer conditionLevel;

    @NotNull(message = "分类不能为空")
    private Integer categoryId;

    @Size(max = 2000, message = "描述不能超过2000字")
    private String description;

    private List<String> images;
}
