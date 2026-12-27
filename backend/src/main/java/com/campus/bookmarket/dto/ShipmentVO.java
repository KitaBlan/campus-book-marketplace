package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.Shipment;
import com.campus.bookmarket.entity.ShipmentTrack;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ShipmentVO {

    private Long orderId;
    private String carrierCode;
    private String carrierName;
    private String trackingNo;
    private String status;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private List<ShipmentTrack> tracks = new ArrayList<>();

    public static ShipmentVO from(Shipment shipment) {
        ShipmentVO vo = new ShipmentVO();
        vo.setOrderId(shipment.getOrderId());
        vo.setCarrierCode(shipment.getCarrierCode());
        vo.setCarrierName(shipment.getCarrierName());
        vo.setTrackingNo(shipment.getTrackingNo());
        vo.setStatus(shipment.getStatus());
        vo.setShippedAt(shipment.getShippedAt());
        vo.setDeliveredAt(shipment.getDeliveredAt());
        return vo;
    }
}
