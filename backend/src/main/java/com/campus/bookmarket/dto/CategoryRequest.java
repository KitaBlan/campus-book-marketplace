package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryRequest {

    private Integer id;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称过长")
    private String name;

    private Integer parentId = 0;

    private Integer sort = 0;

    private String icon;

    private Integer status = 1;
}
