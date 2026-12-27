package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.OrderBatchRequest;
import com.campus.bookmarket.dto.OrderVO;
import com.campus.bookmarket.dto.ShipOrderRequest;
import com.campus.bookmarket.dto.ShipmentVO;
import com.campus.bookmarket.service.OrderService;
import com.campus.bookmarket.service.ShipmentService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final ShipmentService shipmentService;

    @PostMapping("/batch")
    public Result<List<OrderVO>> batch(@Valid @RequestBody OrderBatchRequest req) {
        return Result.ok(orderService.createBatch(CurrentUser.id(), req));
    }

    @GetMapping
    public Result<PageResult<OrderVO>> list(@RequestParam(defaultValue = "buyer") String view,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderService.list(CurrentUser.id(), view, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<OrderVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(CurrentUser.id(), CurrentUser.isAdmin(), id));
    }

    @PostMapping("/{id}/pay")
    public Result<OrderVO> pay(@PathVariable Long id) {
        return Result.ok(orderService.pay(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/ship")
    public Result<OrderVO> ship(@PathVariable Long id,
                                @RequestBody(required = false) ShipOrderRequest req) {
        return Result.ok(orderService.ship(CurrentUser.id(), id, req == null ? new ShipOrderRequest() : req));
    }

    @GetMapping("/{id}/tracking")
    public Result<ShipmentVO> tracking(@PathVariable Long id) {
        return Result.ok(shipmentService.sync(CurrentUser.id(), CurrentUser.isAdmin(), id));
    }

    @PostMapping("/{id}/receive")
    public Result<OrderVO> receive(@PathVariable Long id) {
        return Result.ok(orderService.receive(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/complete")
    public Result<OrderVO> complete(@PathVariable Long id) {
        return Result.ok(orderService.complete(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public Result<OrderVO> cancel(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String reason = body == null ? null : body.get("reason");
        return Result.ok(orderService.cancel(CurrentUser.id(), id, reason));
    }
}
