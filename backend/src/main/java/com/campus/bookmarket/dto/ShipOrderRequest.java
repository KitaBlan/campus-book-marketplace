package com.campus.bookmarket.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShipOrderRequest {

    @Pattern(regexp = "^(mock|sf|yt|jd|zto)$", message = "暂不支持该快递公司")
    private String carrierCode = "mock";

    @Size(max = 64, message = "运单号过长")
    private String trackingNo;
}
