package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.AppealRequest;
import com.campus.bookmarket.dto.ReportRequest;
import com.campus.bookmarket.entity.ContentAppeal;
import com.campus.bookmarket.entity.ContentReport;
import com.campus.bookmarket.service.ReportService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping("/reports")
    public Result<ContentReport> report(@Valid @RequestBody ReportRequest req) {
        return Result.ok(reportService.report(CurrentUser.id(), req));
    }

    @GetMapping("/reports/my")
    public Result<PageResult<ContentReport>> myReports(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reportService.myReports(CurrentUser.id(), page, size));
    }

    @PostMapping("/appeals")
    public Result<ContentAppeal> appeal(@Valid @RequestBody AppealRequest req) {
        return Result.ok(reportService.appeal(CurrentUser.id(), req));
    }

    @GetMapping("/appeals/my")
    public Result<PageResult<ContentAppeal>> myAppeals(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reportService.myAppeals(CurrentUser.id(), page, size));
    }
}
