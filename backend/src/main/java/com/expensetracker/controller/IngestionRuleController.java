package com.expensetracker.controller;

import com.expensetracker.dto.request.IngestionRuleRequest;
import com.expensetracker.dto.response.IngestionRuleResponse;
import com.expensetracker.service.IngestionRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ingestion-rules")
@RequiredArgsConstructor
public class IngestionRuleController {

    private final IngestionRuleService ingestionRuleService;

    @GetMapping
    public List<IngestionRuleResponse> list() {
        return ingestionRuleService.list();
    }

    @PostMapping
    public ResponseEntity<IngestionRuleResponse> create(@Valid @RequestBody IngestionRuleRequest request) {
        return ResponseEntity.ok(ingestionRuleService.create(request));
    }

    @PutMapping("/{id}")
    public IngestionRuleResponse update(@PathVariable Long id, @RequestBody IngestionRuleRequest request) {
        return ingestionRuleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        ingestionRuleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
