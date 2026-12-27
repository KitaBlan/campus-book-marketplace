package com.campus.bookmarket.channel.identity;

/** 实名认证渠道适配器。真实对接公安三要素/运营商二要素时实现本接口。 */
public interface IdentityGateway {

    String provider();

    VerifyResult verify(VerifyCommand command);

    record VerifyCommand(Long userId, String realName, String idNo) {
    }

    record VerifyResult(boolean passed, String referenceNo, String message) {
    }
}
