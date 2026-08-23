package com.expensetracker.service;

import com.expensetracker.dto.request.BudgetRequest;
import com.expensetracker.dto.response.BudgetResponse;
import com.expensetracker.entity.Budget;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.BudgetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;

@Service
@RequiredArgsConstructor
@Transactional
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final RecurringPaymentService recurringPaymentService;

    /**
     * Returns a zero-valued budget rather than a 404 when none has been set.
     * The old behaviour made every consumer wrap the call in a try/catch just
     * to handle the completely normal "haven't set one yet" case.
     */
    @Transactional(readOnly = true)
    public BudgetResponse get(Integer year, Integer month) {
        validate(year, month, null);
        return budgetRepository.findByYearAndMonth(year, month)
                .map(EntityMapper::toResponse)
                .orElseGet(() -> BudgetResponse.builder()
                        .year(year)
                        .month(month)
                        .totalBudget(BigDecimal.ZERO)
                        .recurringBudget(recurringPaymentService.monthlyCommitment(YearMonth.of(year, month)))
                        .build());
    }

    public BudgetResponse set(Integer year, Integer month, BudgetRequest req) {
        validate(year, month, req.getTotalBudget());

        BigDecimal recurringBudget = req.getRecurringBudget() != null
                ? req.getRecurringBudget()
                : recurringPaymentService.monthlyCommitment(YearMonth.of(year, month));

        try {
            Budget budget = budgetRepository.findByYearAndMonth(year, month)
                    .orElseGet(() -> Budget.builder().year(year).month(month).build());
            budget.setTotalBudget(req.getTotalBudget());
            budget.setRecurringBudget(recurringBudget);
            return EntityMapper.toResponse(budgetRepository.save(budget));
        } catch (DataIntegrityViolationException e) {
            // Two saves for the same month racing - re-read and report the winner.
            return budgetRepository.findByYearAndMonth(year, month)
                    .map(EntityMapper::toResponse)
                    .orElseThrow(() -> new BadRequestException("Could not save the budget, please retry."));
        }
    }

    private void validate(Integer year, Integer month, BigDecimal totalBudget) {
        if (year == null || year < 1970 || year > 9999) {
            throw new BadRequestException("Year must be between 1970 and 9999.");
        }
        if (month == null || month < 1 || month > 12) {
            throw new BadRequestException("Month must be between 1 and 12.");
        }
        if (totalBudget != null && totalBudget.signum() < 0) {
            throw new BadRequestException("Budget cannot be negative.");
        }
    }
}
