package com.campus.bookmarket.channel.logistics;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mock 物流渠道：生成运单号并按配置的时间推进模拟轨迹，用于本地演示与自动化测试。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class MockLogisticsGateway implements LogisticsGateway {

    private static final Map<String, String> CARRIERS = Map.of(
            "mock", "校园同城配送",
            "sf", "顺丰速运",
            "yt", "圆通速递",
            "jd", "京东物流",
            "zto", "中通快递");

    @Value("${app.channel.logistics.mock.auto-advance-minutes:0}")
    private long advanceMinutes;

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public ShipmentResult create(ShipmentCreateCommand command) {
        String carrier = CARRIERS.containsKey(command.carrierCode()) ? command.carrierCode() : "mock";
        String trackingNo = "MOCK" + System.currentTimeMillis()
                + ThreadLocalRandom.current().nextInt(1000, 9999);
        log.info("mock_shipment_created orderNo={} carrier={} trackingNo={}",
                command.orderNo(), carrier, trackingNo);
        return new ShipmentResult(carrier, CARRIERS.get(carrier), trackingNo);
    }

    @Override
    public List<TrackingEvent> query(TrackingQuery query) {
        LocalDateTime shippedAt = query.shippedAt() == null ? LocalDateTime.now() : query.shippedAt();
        List<TrackingEvent> events = new ArrayList<>();
        events.add(new TrackingEvent("picked_up", "快递员已揽收，包裹准备发往分拨中心", "校园服务站", shippedAt));
        if (advanceMinutes <= 0) {
            return events;
        }
        LocalDateTime transitAt = shippedAt.plusMinutes(advanceMinutes);
        if (!LocalDateTime.now().isBefore(transitAt)) {
            events.add(new TrackingEvent("in_transit", "包裹已到达城市分拨中心", "城市分拨中心", transitAt));
        }
        LocalDateTime deliveredAt = shippedAt.plus(Duration.ofMinutes(advanceMinutes * 2));
        if (!LocalDateTime.now().isBefore(deliveredAt)) {
            events.add(new TrackingEvent("delivered", "包裹已签收，感谢使用", "收件地址", deliveredAt));
        }
        return events;
    }
}
