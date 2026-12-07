package com.example.demo.controller;

import com.example.demo.dto.Res05Dtos.ResidentStatisticsSummary;
import com.example.demo.service.AdminResidentStatisticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/resident-statistics")
public class AdminResidentStatisticsController {
    private final AdminResidentStatisticsService service;

    public AdminResidentStatisticsController(AdminResidentStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public ResidentStatisticsSummary getStatistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return service.getStatistics(asOfDate, fromDate, toDate);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
        detail.setTitle("Yêu cầu không hợp lệ");
        return detail;
    }
}
