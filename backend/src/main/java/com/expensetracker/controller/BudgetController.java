package com.expensetracker.controller;

import com.expensetracker.dto.request.BudgetRequest;
import com.expensetracker.dto.response.BudgetResponse;
import com.expensetracker.service.BudgetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping("/{year}/{month}")
    public BudgetResponse get(@PathVariable Integer year, @PathVariable Integer month) {
        return budgetService.get(year, month);
    }

    @PutMapping("/{year}/{month}")
    public BudgetResponse set(@PathVariable Integer year, @PathVariable Integer month, @RequestBody BudgetRequest request) {
        return budgetService.set(year, month, request);
    }
}
