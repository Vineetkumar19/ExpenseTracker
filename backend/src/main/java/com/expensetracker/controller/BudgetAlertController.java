package com.expensetracker.controller;

import com.expensetracker.dto.request.BudgetAlertRequest;
import com.expensetracker.dto.response.BudgetAlertResponse;
import com.expensetracker.service.BudgetAlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class BudgetAlertController {

    private final BudgetAlertService budgetAlertService;

    @GetMapping
    public List<BudgetAlertResponse> list() {
        return budgetAlertService.list();
    }

    @PostMapping
    public ResponseEntity<BudgetAlertResponse> create(@RequestBody BudgetAlertRequest request) {
        return ResponseEntity.ok(budgetAlertService.create(request));
    }

    @PutMapping("/{id}")
    public BudgetAlertResponse update(@PathVariable Long id, @RequestBody BudgetAlertRequest request) {
        return budgetAlertService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        budgetAlertService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
