package com.expensetracker.controller;

import com.expensetracker.dto.request.RecurringPaymentRequest;
import com.expensetracker.dto.response.RecurringPaymentResponse;
import com.expensetracker.service.RecurringPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recurring")
@RequiredArgsConstructor
public class RecurringPaymentController {

    private final RecurringPaymentService recurringPaymentService;

    @GetMapping
    public List<RecurringPaymentResponse> list() {
        return recurringPaymentService.list();
    }

    @PostMapping
    public ResponseEntity<RecurringPaymentResponse> create(@Valid @RequestBody RecurringPaymentRequest request) {
        return ResponseEntity.ok(recurringPaymentService.create(request));
    }

    @PutMapping("/{id}")
    public RecurringPaymentResponse update(@PathVariable Long id, @RequestBody RecurringPaymentRequest request) {
        return recurringPaymentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        recurringPaymentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
