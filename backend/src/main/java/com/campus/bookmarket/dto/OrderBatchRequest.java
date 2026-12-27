package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class OrderBatchRequest {

    @NotEmpty(message = "请选择要结算的书籍")
    @Size(max = 20, message = "单次最多结算20本书")
    private List<Long> bookIds;

    @Size(max = 200, message = "备注过长")
    private String remark;

    /** 收货地址ID；为空时自动使用默认地址，没有默认地址则视为当面交易 */
    private Long addressId;
}
