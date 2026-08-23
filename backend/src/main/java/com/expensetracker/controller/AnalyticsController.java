package com.expensetracker.controller;

import com.expensetracker.dto.response.CompareResult;
import com.expensetracker.dto.response.Highlights;
import com.expensetracker.dto.response.MonthlyAnalytics;
import com.expensetracker.dto.response.YearlyAnalytics;
import com.expensetracker.entity.TransactionType;
import com.expensetracker.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/categories")
    public MonthlyAnalytics categories(@RequestParam String month,
                                        @RequestParam(defaultValue = "DEBIT") TransactionType type) {
        return analyticsService.monthly(month, type);
    }

    @GetMapping("/yearly")
    public YearlyAnalytics yearly(@RequestParam int year) {
        return analyticsService.yearly(year);
    }

    @GetMapping("/compare")
    public CompareResult compare(@RequestParam String from, @RequestParam String to) {
        return analyticsService.compare(from, to);
    }

    @GetMapping("/highlights")
    public Highlights highlights(@RequestParam String month) {
        return analyticsService.highlights(month);
    }
}
