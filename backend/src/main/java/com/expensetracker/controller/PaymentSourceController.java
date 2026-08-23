package com.expensetracker.controller;

import com.expensetracker.dto.request.PaymentSourceRequest;
import com.expensetracker.dto.response.PaymentSourceResponse;
import com.expensetracker.service.PaymentSourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payment-sources")
@RequiredArgsConstructor
public class PaymentSourceController {

    private final PaymentSourceService paymentSourceService;

    @GetMapping
    public List<PaymentSourceResponse> list() {
        return paymentSourceService.list();
    }

    @PostMapping
    public ResponseEntity<PaymentSourceResponse> create(@Valid @RequestBody PaymentSourceRequest request) {
        return ResponseEntity.ok(paymentSourceService.create(request));
    }

    @PutMapping("/{id}")
    public PaymentSourceResponse update(@PathVariable Long id, @RequestBody PaymentSourceRequest request) {
        return paymentSourceService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        paymentSourceService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
