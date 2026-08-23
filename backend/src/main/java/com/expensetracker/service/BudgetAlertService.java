package com.expensetracker.service;

import com.expensetracker.dto.request.BudgetAlertRequest;
import com.expensetracker.dto.response.BudgetAlertResponse;
import com.expensetracker.entity.BudgetAlert;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.BudgetAlertRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class BudgetAlertService {

    private final BudgetAlertRepository budgetAlertRepository;

    @Transactional(readOnly = true)
    public List<BudgetAlertResponse> list() {
        return budgetAlertRepository.findAll().stream()
                .sorted(Comparator.comparing(BudgetAlert::getThresholdPercent))
                .map(EntityMapper::toResponse)
                .toList();
    }

    /** Upserts on threshold, so toggling the same percentage twice can't create duplicates. */
    public BudgetAlertResponse create(BudgetAlertRequest req) {
        Integer threshold = req.getThresholdPercent();
        if (threshold == null || threshold < 1 || threshold > 100) {
            throw new BadRequestException("Alert threshold must be between 1 and 100 percent.");
        }
        BudgetAlert alert = budgetAlertRepository.findByThresholdPercent(threshold)
                .orElseGet(() -> BudgetAlert.builder().thresholdPercent(threshold).build());
        alert.setEnabled(req.getEnabled() == null || req.getEnabled());
        return EntityMapper.toResponse(budgetAlertRepository.save(alert));
    }

    public BudgetAlertResponse update(Long id, BudgetAlertRequest req) {
        BudgetAlert alert = budgetAlertRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + id));
        if (req.getThresholdPercent() != null) {
            if (req.getThresholdPercent() < 1 || req.getThresholdPercent() > 100) {
                throw new BadRequestException("Alert threshold must be between 1 and 100 percent.");
            }
            alert.setThresholdPercent(req.getThresholdPercent());
        }
        if (req.getEnabled() != null) alert.setEnabled(req.getEnabled());
        return EntityMapper.toResponse(budgetAlertRepository.save(alert));
    }

    public void delete(Long id) {
        if (!budgetAlertRepository.existsById(id)) {
            throw new ResourceNotFoundException("Alert not found: " + id);
        }
        budgetAlertRepository.deleteById(id);
    }
}
