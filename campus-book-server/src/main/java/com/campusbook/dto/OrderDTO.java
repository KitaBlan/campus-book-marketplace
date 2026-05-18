package com.campusbook.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OrderDTO {
    @NotNull(message = "书籍ID不能为空")
    private Long bookId;

    private String remark;

    private Long addressId;
}
