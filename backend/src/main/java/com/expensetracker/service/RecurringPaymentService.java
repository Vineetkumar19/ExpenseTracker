package com.expensetracker.service;

import com.expensetracker.dto.request.RecurringPaymentRequest;
import com.expensetracker.dto.response.RecurringPaymentResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Frequency;
import com.expensetracker.entity.RecurringPayment;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.RecurringPaymentRepository;
import com.expensetracker.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RecurringPaymentService {

    private final RecurringPaymentRepository recurringPaymentRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;

    /** 52 weeks / 12 months - the standard way to express a weekly cost monthly. */
    private static final BigDecimal WEEKS_PER_MONTH = new BigDecimal("4.3333");
    private static final BigDecimal MONTHS_PER_YEAR = new BigDecimal("12");

    @Transactional(readOnly = true)
    public List<RecurringPaymentResponse> list() {
        return recurringPaymentRepository.findAll().stream()
                .sorted(Comparator.comparing(RecurringPayment::isActive).reversed()
                        .thenComparing(r -> r.getDueDay() == null ? 99 : r.getDueDay()))
                .map(EntityMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecurringPayment> activeEntities() {
        return recurringPaymentRepository.findByActiveTrue();
    }

    /**
     * The committed recurring budget for a given month: every active rule
     * normalised to a monthly figure. Weekly items are multiplied out and
     * yearly items divided down - previously all frequencies were summed
     * as-is, which understated weekly and massively overstated yearly costs.
     * Rules whose start/end dates exclude the month are left out entirely.
     */
    @Transactional(readOnly = true)
    public BigDecimal monthlyCommitment(YearMonth month) {
        return activeEntities().stream()
                .filter(r -> appliesTo(r, month))
                .map(this::toMonthlyAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Convenience for "right now". */
    @Transactional(readOnly = true)
    public BigDecimal currentMonthlyCommitment() {
        return monthlyCommitment(YearMonth.now());
    }

    private boolean appliesTo(RecurringPayment r, YearMonth month) {
        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();
        if (r.getStartDate() != null && r.getStartDate().isAfter(monthEnd)) return false;
        if (r.getEndDate() != null && r.getEndDate().isBefore(monthStart)) return false;
        return true;
    }

    private BigDecimal toMonthlyAmount(RecurringPayment r) {
        BigDecimal amount = r.getAmount() == null ? BigDecimal.ZERO : r.getAmount();
        Frequency frequency = r.getFrequency() == null ? Frequency.MONTHLY : r.getFrequency();
        return switch (frequency) {
            case MONTHLY -> amount;
            case WEEKLY -> amount.multiply(WEEKS_PER_MONTH);
            case YEARLY -> amount.divide(MONTHS_PER_YEAR, 2, RoundingMode.HALF_UP);
        };
    }

    public RecurringPaymentResponse create(RecurringPaymentRequest req) {
        validateDates(req);
        RecurringPayment recurring = RecurringPayment.builder()
                .name(req.getName().trim())
                .amount(req.getAmount())
                .frequency(req.getFrequency() != null ? req.getFrequency() : Frequency.MONTHLY)
                .dueDay(normaliseDueDay(req.getDueDay()))
                .category(resolveCategory(req.getCategoryId()))
                .active(req.getActive() == null || req.getActive())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .build();
        return EntityMapper.toResponse(recurringPaymentRepository.save(recurring));
    }

    public RecurringPaymentResponse update(Long id, RecurringPaymentRequest req) {
        RecurringPayment recurring = recurringPaymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring payment not found: " + id));
        validateDates(req);

        if (req.getName() != null) recurring.setName(req.getName().trim());
        if (req.getAmount() != null) recurring.setAmount(req.getAmount());
        if (req.getFrequency() != null) recurring.setFrequency(req.getFrequency());
        if (req.getDueDay() != null) recurring.setDueDay(normaliseDueDay(req.getDueDay()));
        if (req.getCategoryId() != null) recurring.setCategory(resolveCategory(req.getCategoryId()));
        if (req.getActive() != null) recurring.setActive(req.getActive());
        if (req.getStartDate() != null) recurring.setStartDate(req.getStartDate());
        if (req.getEndDate() != null) recurring.setEndDate(req.getEndDate());

        return EntityMapper.toResponse(recurringPaymentRepository.save(recurring));
    }

    /**
     * Transactions may point at this rule, so the link is cleared first -
     * otherwise the delete trips a foreign-key constraint and surfaces as a
     * confusing 500. The transactions themselves are kept; they just become
     * ordinary variable spending.
     */
    public void delete(Long id) {
        if (!recurringPaymentRepository.existsById(id)) {
            throw new ResourceNotFoundException("Recurring payment not found: " + id);
        }
        transactionRepository.clearRecurring(id);
        recurringPaymentRepository.deleteById(id);
    }

    private void validateDates(RecurringPaymentRequest req) {
        if (req.getStartDate() != null && req.getEndDate() != null
                && req.getEndDate().isBefore(req.getStartDate())) {
            throw new BadRequestException("End date cannot be before start date.");
        }
    }

    private Integer normaliseDueDay(Integer dueDay) {
        if (dueDay == null) return 1;
        if (dueDay < 1) return 1;
        if (dueDay > 31) return 31;
        return dueDay;
    }

    private Category resolveCategory(Long categoryId) {
        if (categoryId == null) return null;
        return categoryRepository.findById(categoryId).orElse(null);
    }
}
