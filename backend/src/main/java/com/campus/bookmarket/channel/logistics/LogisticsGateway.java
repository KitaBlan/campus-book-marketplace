package com.campus.bookmarket.channel.logistics;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 物流渠道适配器。真实对接（快递100 / 顺丰 / 京东物流）时新增实现，
 * 业务侧只依赖本接口与 {@link TrackingEvent} 标准模型。
 */
public interface LogisticsGateway {

    String provider();

    ShipmentResult create(ShipmentCreateCommand command);

    List<TrackingEvent> query(TrackingQuery query);

    record ShipmentCreateCommand(String orderNo, String carrierCode, String receiverName,
                                 String receiverPhone, String region, String detail) {
    }

    record ShipmentResult(String carrierCode, String carrierName, String trackingNo) {
    }

    record TrackingQuery(String carrierCode, String trackingNo, LocalDateTime shippedAt) {
    }

    record TrackingEvent(String status, String description, String location, LocalDateTime occurredAt) {
    }
}
