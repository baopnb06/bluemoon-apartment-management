package com.example.demo.controller;

import com.example.demo.service.FeeStatisticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.YearMonth;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/fee-statistics")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminFeeStatisticsController {
    private final FeeStatisticsService statistics;

    public AdminFeeStatisticsController(FeeStatisticsService statistics) {
        this.statistics = statistics;
    }

    @GetMapping
    public Map<String, Object> report(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth,
                                      @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth paymentMonth,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paymentDate,
                                      @RequestParam(required = false) Long campaignId,
                                      @RequestParam(required = false) String feeTypeCode,
                                      @RequestParam(required = false) Long householdId) {
        return statistics.report(billingMonth == null ? null : billingMonth.toString(),
                paymentMonth == null ? null : paymentMonth.toString(), paymentDate, campaignId, feeTypeCode, householdId);
    }
}
