package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.channel.logistics.LogisticsGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ShipOrderRequest;
import com.campus.bookmarket.dto.ShipmentVO;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.Shipment;
import com.campus.bookmarket.entity.ShipmentTrack;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.ShipmentMapper;
import com.campus.bookmarket.mapper.ShipmentTrackMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentService {

    private final ShipmentMapper shipmentMapper;
    private final ShipmentTrackMapper shipmentTrackMapper;
    private final OrdersMapper ordersMapper;
    private final org.springframework.beans.factory.ObjectProvider<LogisticsGateway> logisticsProvider;
    private final NotificationService notificationService;

    private LogisticsGateway logistics() {
        LogisticsGateway gateway = logisticsProvider.getIfAvailable();
        if (gateway == null) {
            throw new BusinessException(503, "未配置物流渠道适配器，请检查 LOGISTICS_PROVIDER 与 CHANNEL_MODE");
        }
        return gateway;
    }

    @Transactional
    public ShipmentVO ship(Long sellerId, Long orderId, ShipOrderRequest req) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!order.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "只有卖家可以发货");
        }
        if (!"paid".equals(order.getStatus())) {
            throw new BusinessException(409, "仅已付款订单可以发货");
        }
        if (shipmentMapper.selectCount(new LambdaQueryWrapper<Shipment>()
                .eq(Shipment::getOrderId, orderId)) > 0) {
            throw new BusinessException(409, "该订单已发货");
        }
        String carrierCode = StringUtils.hasText(req.getCarrierCode()) ? req.getCarrierCode() : "mock";
        LogisticsGateway.ShipmentResult result = logistics().create(
                new LogisticsGateway.ShipmentCreateCommand(order.getOrderNo(), carrierCode,
                        order.getReceiverName(), order.getReceiverPhone(),
                        order.getReceiverRegion(), order.getReceiverDetail()));
        String trackingNo = StringUtils.hasText(req.getTrackingNo()) ? req.getTrackingNo() : result.trackingNo();

        LocalDateTime now = LocalDateTime.now();
        Shipment shipment = new Shipment();
        shipment.setOrderId(orderId);
        shipment.setCarrierCode(result.carrierCode());
        shipment.setCarrierName(result.carrierName());
        shipment.setTrackingNo(trackingNo);
        shipment.setStatus("created");
        shipment.setShippedAt(now);
        shipmentMapper.insert(shipment);

        int rows = ordersMapper.markShippedIfPaid(orderId, now);
        if (rows == 0) {
            throw new BusinessException(409, "订单状态已变更，无法发货");
        }

        notificationService.create(order.getBuyerId(), "卖家已发货",
                "订单 " + order.getOrderNo() + " 已通过" + result.carrierName() + "发出，运单号 " + trackingNo + "。",
                "order", orderId);
        log.info("shipment_created orderNo={} carrier={} trackingNo={}",
                order.getOrderNo(), result.carrierCode(), trackingNo);
        return sync(order.getBuyerId(), false, orderId);
    }

    /** 拉取最新轨迹并落库，买家/卖家/管理员可查询 */
    @Transactional
    public ShipmentVO sync(Long userId, boolean admin, Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!admin && !order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new BusinessException(403, "无权查看该订单物流");
        }
        Shipment shipment = shipmentMapper.selectOne(new LambdaQueryWrapper<Shipment>()
                .eq(Shipment::getOrderId, orderId));
        if (shipment == null) {
            throw new BusinessException(404, "该订单尚未发货");
        }
        List<LogisticsGateway.TrackingEvent> events = logistics().query(
                new LogisticsGateway.TrackingQuery(shipment.getCarrierCode(), shipment.getTrackingNo(),
                        shipment.getShippedAt()));
        for (LogisticsGateway.TrackingEvent event : events) {
            ShipmentTrack track = new ShipmentTrack();
            track.setShipmentId(shipment.getId());
            track.setStatus(event.status());
            track.setDescription(event.description());
            track.setLocation(event.location());
            track.setOccurredAt(event.occurredAt());
            try {
                shipmentTrackMapper.insert(track);
            } catch (DuplicateKeyException ignored) {
                // 同一轨迹重复拉取时保持幂等
            }
            if ("delivered".equals(event.status())
                    && (shipment.getDeliveredAt() == null || event.occurredAt().isBefore(shipment.getDeliveredAt()))) {
                shipment.setDeliveredAt(event.occurredAt());
            }
        }
        String latestStatus = events.isEmpty() ? shipment.getStatus() : events.get(events.size() - 1).status();
        shipment.setStatus(latestStatus);
        shipment.setLastSyncAt(LocalDateTime.now());
        shipmentMapper.updateById(shipment);

        ShipmentVO vo = ShipmentVO.from(shipment);
        vo.setTracks(shipmentTrackMapper.selectList(new LambdaQueryWrapper<ShipmentTrack>()
                .eq(ShipmentTrack::getShipmentId, shipment.getId())
                .orderByDesc(ShipmentTrack::getOccurredAt)
                .orderByDesc(ShipmentTrack::getId)));
        return vo;
    }

    public Shipment byOrder(Long orderId) {
        return shipmentMapper.selectOne(new LambdaQueryWrapper<Shipment>().eq(Shipment::getOrderId, orderId));
    }
}
