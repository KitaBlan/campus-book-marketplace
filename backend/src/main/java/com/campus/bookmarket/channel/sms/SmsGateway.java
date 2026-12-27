package com.campus.bookmarket.channel.sms;

/** 短信渠道适配器。真实对接阿里云/腾讯云短信时实现本接口。 */
public interface SmsGateway {

    String provider();

    SmsSendResult send(SmsMessage message);

    record SmsMessage(String phone, String scene, String code, String templateId) {
    }

    record SmsSendResult(boolean success, String providerMessageId, String message) {
    }
}
