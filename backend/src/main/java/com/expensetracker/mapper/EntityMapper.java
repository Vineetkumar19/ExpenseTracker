package com.expensetracker.mapper;

import com.expensetracker.dto.response.*;
import com.expensetracker.entity.*;

public final class EntityMapper {

    private EntityMapper() {}

    public static TransactionResponse toResponse(Transaction t) {
        if (t == null) return null;
        Category c = t.getCategory();
        return TransactionResponse.builder()
                .id(t.getId())
                .date(t.getDate())
                .amount(t.getAmount())
                .type(t.getType())
                .merchant(t.getMerchant())
                .categoryId(c != null ? c.getId() : null)
                .categoryName(c != null ? c.getName() : null)
                .paymentSource(t.getPaymentSource())
                .note(t.getNote())
                .recurringId(t.getRecurring() != null ? t.getRecurring().getId() : null)
                .build();
    }

    public static RecurringPaymentResponse toResponse(RecurringPayment r) {
        if (r == null) return null;
        Category c = r.getCategory();
        return RecurringPaymentResponse.builder()
                .id(r.getId())
                .name(r.getName())
                .amount(r.getAmount())
                .frequency(r.getFrequency())
                .dueDay(r.getDueDay())
                .categoryId(c != null ? c.getId() : null)
                .categoryName(c != null ? c.getName() : null)
                .active(r.isActive())
                .startDate(r.getStartDate())
                .endDate(r.getEndDate())
                .build();
    }

    public static CategoryResponse toResponse(Category c) {
        if (c == null) return null;
        return CategoryResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .type(c.getType())
                .icon(c.getIcon())
                .color(c.getColor())
                .active(c.isActive())
                .build();
    }

    public static PaymentSourceResponse toResponse(PaymentSource p) {
        if (p == null) return null;
        return PaymentSourceResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .active(p.isActive())
                .build();
    }

    public static BudgetResponse toResponse(Budget b) {
        if (b == null) return null;
        return BudgetResponse.builder()
                .id(b.getId())
                .year(b.getYear())
                .month(b.getMonth())
                .totalBudget(b.getTotalBudget())
                .recurringBudget(b.getRecurringBudget())
                .build();
    }

    public static BudgetAlertResponse toResponse(BudgetAlert a) {
        if (a == null) return null;
        return BudgetAlertResponse.builder()
                .id(a.getId())
                .thresholdPercent(a.getThresholdPercent())
                .enabled(a.isEnabled())
                .build();
    }
}
