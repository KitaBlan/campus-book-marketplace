package com.campusbook.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class BookQueryDTO {
    private Integer page = 1;
    private Integer pageSize = 10;
    private String keyword;
    private Integer categoryId;
    private Integer conditionLevel;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String sortBy;
}
