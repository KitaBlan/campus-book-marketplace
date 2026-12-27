package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.AfterSaleHandleRequest;
import com.campus.bookmarket.dto.AfterSaleRequest;
import com.campus.bookmarket.dto.AfterSaleVO;
import com.campus.bookmarket.service.AfterSaleService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/after-sales")
@RequiredArgsConstructor
public class AfterSaleController {

    private final AfterSaleService afterSaleService;

    @PostMapping
    public Result<AfterSaleVO> apply(@Valid @RequestBody AfterSaleRequest req) {
        return Result.ok(afterSaleService.apply(CurrentUser.id(), req));
    }

    @GetMapping
    public Result<PageResult<AfterSaleVO>> list(@RequestParam(defaultValue = "buyer") String side,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.ok(afterSaleService.list(CurrentUser.id(), side, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<AfterSaleVO> detail(@PathVariable Long id) {
        return Result.ok(afterSaleService.detail(CurrentUser.id(), CurrentUser.isAdmin(), id));
    }

    @PostMapping("/{id}/seller-handle")
    public Result<AfterSaleVO> sellerHandle(@PathVariable Long id,
                                            @Valid @RequestBody AfterSaleHandleRequest req) {
        return Result.ok(afterSaleService.sellerHandle(CurrentUser.id(), id, req));
    }

    @PostMapping("/{id}/return-ship")
    public Result<AfterSaleVO> returnShip(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.ok(afterSaleService.returnShip(CurrentUser.id(), id,
                body.getOrDefault("carrierCode", "mock"), body.get("trackingNo")));
    }

    @PostMapping("/{id}/escalate")
    public Result<AfterSaleVO> escalate(@PathVariable Long id) {
        return Result.ok(afterSaleService.escalate(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public Result<AfterSaleVO> cancel(@PathVariable Long id) {
        return Result.ok(afterSaleService.cancel(CurrentUser.id(), id));
    }

    @PostMapping("/{id}/evidence")
    public Result<Void> evidence(@PathVariable Long id, @RequestBody Map<String, String> body) {
        afterSaleService.addEvidence(CurrentUser.id(), id, body.get("content"));
        return Result.ok();
    }
}
