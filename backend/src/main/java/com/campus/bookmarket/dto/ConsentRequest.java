package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class ConsentRequest {

    @NotBlank(message = "协议类型不能为空")
    @Pattern(regexp = "^(terms|privacy|marketing)$", message = "协议类型不合法")
    private String policyType;

    /** 客户端上报仅作参考，服务端始终使用配置中的当前政策版本。 */
    private String policyVersion;

    @NotNull(message = "请选择是否同意")
    private Boolean accept;
}
