package com.expensetracker.service;

import com.expensetracker.dto.response.*;
import com.expensetracker.entity.Budget;
import com.expensetracker.entity.Transaction;
import com.expensetracker.entity.TransactionType;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Predicate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final RecurringPaymentService recurringPaymentService;

    private static final String UNCATEGORISED = "Uncategorised";

    // ---------------------------------------------------------------- dashboard

    public DashboardSummary dashboard(String monthStr) {
        YearMonth ym = parseMonth(monthStr);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();

        List<Transaction> txns = transactionRepository.findByDateBetween(from, to);

        BigDecimal income = sum(txns, t -> t.getType() == TransactionType.CREDIT);
        BigDecimal totalExpense = sum(txns, t -> t.getType() == TransactionType.DEBIT);
        BigDecimal variableSpent = sum(txns, t -> t.getType() == TransactionType.DEBIT && t.getRecurring() == null);

        BigDecimal recurringCommitted = recurringPaymentService.monthlyCommitment(ym);

        Optional<Budget> budget = budgetRepository.findByYearAndMonth(ym.getYear(), ym.getMonthValue());
        BigDecimal totalBudget = budget.map(Budget::getTotalBudget).orElse(BigDecimal.ZERO);

        // The saved budget may predate a change to the recurring rules, so the
        // live commitment wins. Both figures are surfaced separately rather than
        // one being computed from the other, which previously made the dashboard
        // and the budget screen disagree.
        BigDecimal variableAllowance = totalBudget.subtract(recurringCommitted).max(BigDecimal.ZERO);
        BigDecimal variableRemaining = variableAllowance.subtract(variableSpent);

        // The dashboard card scrolls in place, so send a useful window rather
        // than the handful that used to fit before a "See all" link.
        List<TransactionResponse> recent = txns.stream()
                .sorted(Comparator.comparing(Transaction::getDate).reversed()
                        .thenComparing(Transaction::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(50)
                .map(EntityMapper::toResponse)
                .toList();

        List<RecurringPaymentResponse> upcoming = recurringPaymentService.activeEntities().stream()
                .sorted(Comparator.comparing(r -> r.getDueDay() == null ? 99 : r.getDueDay()))
                .map(EntityMapper::toResponse)
                .toList();

        return DashboardSummary.builder()
                .month(monthStr)
                .income(scale(income))
                .totalExpense(scale(totalExpense))
                .recurringCommitted(scale(recurringCommitted))
                .variableAllowance(scale(variableAllowance))
                .variableSpent(scale(variableSpent))
                .variableRemaining(scale(variableRemaining))
                .totalBudget(scale(totalBudget))
                .recentTransactions(recent)
                .upcomingRecurring(upcoming)
                .build();
    }

    // ---------------------------------------------------------------- monthly

    public MonthlyAnalytics monthly(String monthStr, TransactionType breakdownType) {
        YearMonth ym = parseMonth(monthStr);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        List<Transaction> txns = transactionRepository.findByDateBetween(from, to);

        TransactionType effectiveType = breakdownType != null ? breakdownType : TransactionType.DEBIT;
        // The daily series and merchant list follow the requested type as well
        // as the category breakdown, so the Analytics page can show an income
        // view instead of only ever charting expenses.
        List<Transaction> forBreakdown = txns.stream().filter(t -> t.getType() == effectiveType).toList();

        return MonthlyAnalytics.builder()
                .month(monthStr)
                .totalIncome(scale(sum(txns, t -> t.getType() == TransactionType.CREDIT)))
                .totalExpense(scale(sum(txns, t -> t.getType() == TransactionType.DEBIT)))
                .categoryTotals(groupByCategory(forBreakdown))
                .dailySpending(groupByDay(forBreakdown, from, to))
                .topMerchants(groupByMerchant(forBreakdown))
                .build();
    }

    // ---------------------------------------------------------------- yearly

    /**
     * Pulls the whole year in one query and buckets in memory. The previous
     * version issued twelve separate month queries plus more for the category
     * rollup, which got slow fast once a year of data built up.
     */
    public YearlyAnalytics yearly(int year) {
        if (year < 1970 || year > 9999) {
            throw new BadRequestException("Year must be between 1970 and 9999.");
        }
        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        List<Transaction> all = transactionRepository.findByDateBetween(yearStart, yearEnd);

        Map<Integer, List<Transaction>> byMonth = new HashMap<>();
        for (Transaction t : all) {
            byMonth.computeIfAbsent(t.getDate().getMonthValue(), k -> new ArrayList<>()).add(t);
        }

        List<YearlyRow> rows = new ArrayList<>();
        BigDecimal totalIncome = BigDecimal.ZERO, totalExpense = BigDecimal.ZERO,
                totalRecurring = BigDecimal.ZERO, totalVariable = BigDecimal.ZERO;
        String highestMonth = null;
        BigDecimal highestAmount = BigDecimal.ZERO;

        for (int m = 1; m <= 12; m++) {
            List<Transaction> txns = byMonth.getOrDefault(m, List.of());

            BigDecimal income = sum(txns, t -> t.getType() == TransactionType.CREDIT);
            BigDecimal recurring = sum(txns, t -> t.getType() == TransactionType.DEBIT && t.getRecurring() != null);
            BigDecimal variable = sum(txns, t -> t.getType() == TransactionType.DEBIT && t.getRecurring() == null);
            BigDecimal expense = recurring.add(variable);

            String label = YearMonth.of(year, m).getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            rows.add(YearlyRow.builder()
                    .month(label)
                    .income(scale(income))
                    .recurring(scale(recurring))
                    .variable(scale(variable))
                    .totalExpense(scale(expense))
                    .build());

            totalIncome = totalIncome.add(income);
            totalRecurring = totalRecurring.add(recurring);
            totalVariable = totalVariable.add(variable);
            totalExpense = totalExpense.add(expense);

            if (expense.compareTo(highestAmount) > 0) {
                highestAmount = expense;
                highestMonth = label + " " + year;
            }
        }

        // Average across months that actually have activity, not a flat /12 -
        // otherwise a year you started tracking in October reads as tiny.
        long activeMonths = rows.stream().filter(r -> r.getTotalExpense().signum() > 0).count();
        BigDecimal averageMonthlySpend = activeMonths == 0
                ? BigDecimal.ZERO
                : totalExpense.divide(BigDecimal.valueOf(activeMonths), 2, RoundingMode.HALF_UP);

        List<Transaction> yearExpenses = all.stream()
                .filter(t -> t.getType() == TransactionType.DEBIT).toList();

        return YearlyAnalytics.builder()
                .year(year)
                .rows(rows)
                .totalIncome(scale(totalIncome))
                .totalExpense(scale(totalExpense))
                .totalRecurring(scale(totalRecurring))
                .totalVariable(scale(totalVariable))
                .averageMonthlySpend(averageMonthlySpend)
                .highestSpendMonth(highestMonth)
                .categoryTotals(groupByCategory(yearExpenses))
                .build();
    }

    // ---------------------------------------------------------------- compare

    public CompareResult compare(String fromMonth, String toMonth) {
        parseMonth(fromMonth);
        parseMonth(toMonth);

        Map<String, BigDecimal> fromTotals = categoryTotalsMap(fromMonth);
        Map<String, BigDecimal> toTotals = categoryTotalsMap(toMonth);

        Set<String> allCategories = new TreeSet<>();
        allCategories.addAll(fromTotals.keySet());
        allCategories.addAll(toTotals.keySet());

        List<CompareCategory> categories = new ArrayList<>();
        BigDecimal totalFrom = BigDecimal.ZERO, totalTo = BigDecimal.ZERO;
        for (String cat : allCategories) {
            BigDecimal f = fromTotals.getOrDefault(cat, BigDecimal.ZERO);
            BigDecimal t = toTotals.getOrDefault(cat, BigDecimal.ZERO);
            totalFrom = totalFrom.add(f);
            totalTo = totalTo.add(t);
            categories.add(CompareCategory.builder()
                    .categoryName(cat).from(scale(f)).to(scale(t)).change(scale(t.subtract(f))).build());
        }
        categories.sort(Comparator.comparing(CompareCategory::getChange).reversed());

        return CompareResult.builder()
                .from(fromMonth).to(toMonth)
                .categories(categories)
                .totalFrom(scale(totalFrom)).totalTo(scale(totalTo))
                .summary(buildCompareSummary(categories, totalFrom, totalTo))
                .build();
    }

    /**
     * Plain-English explanation of why a month cost more or less. Rebuilt from
     * the earlier version, which produced mangled sentences (a stray "₹" and a
     * duplicated amount) whenever spending fell with no rising category.
     */
    private String buildCompareSummary(List<CompareCategory> sortedByChange,
                                        BigDecimal totalFrom, BigDecimal totalTo) {
        if (sortedByChange.isEmpty() || (totalFrom.signum() == 0 && totalTo.signum() == 0)) {
            return "No spending recorded in either month.";
        }

        BigDecimal diff = totalTo.subtract(totalFrom);
        if (diff.signum() == 0) {
            return "Total spending was identical across both months.";
        }

        List<CompareCategory> risers = sortedByChange.stream()
                .filter(c -> c.getChange().signum() > 0)
                .limit(2).toList();
        List<CompareCategory> fallers = sortedByChange.stream()
                .filter(c -> c.getChange().signum() < 0)
                .sorted(Comparator.comparing(CompareCategory::getChange))
                .limit(2).toList();

        StringBuilder sb = new StringBuilder();
        sb.append("Spending ")
          .append(diff.signum() > 0 ? "increased" : "decreased")
          .append(" by ").append(money(diff.abs()));

        if (!risers.isEmpty()) {
            sb.append(diff.signum() > 0 ? ", mainly because " : ". ");
            if (diff.signum() < 0) sb.append("Rising: ");
            sb.append(joinChanges(risers, "rose by"));
        }

        if (!fallers.isEmpty()) {
            sb.append(risers.isEmpty() ? ", driven by " : ", partly offset by ");
            sb.append(joinChanges(fallers, "falling by"));
        }

        return sb.append('.').toString();
    }

    private String joinChanges(List<CompareCategory> items, String verb) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(i == items.size() - 1 ? " and " : ", ");
            CompareCategory c = items.get(i);
            sb.append(c.getCategoryName()).append(' ').append(verb).append(' ')
              .append(money(c.getChange().abs()));
        }
        return sb.toString();
    }

    private Map<String, BigDecimal> categoryTotalsMap(String monthStr) {
        YearMonth ym = parseMonth(monthStr);
        List<Transaction> txns = transactionRepository.findByDateBetweenAndType(
                ym.atDay(1), ym.atEndOfMonth(), TransactionType.DEBIT);
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (Transaction t : txns) {
            map.merge(categoryName(t), t.getAmount(), BigDecimal::add);
        }
        return map;
    }

    // ---------------------------------------------------------------- highlights

    public Highlights highlights(String monthStr) {
        YearMonth ym = parseMonth(monthStr);
        List<Transaction> expense = transactionRepository.findByDateBetweenAndType(
                ym.atDay(1), ym.atEndOfMonth(), TransactionType.DEBIT);

        if (expense.isEmpty()) {
            return Highlights.builder().month(monthStr).build();
        }

        BigDecimal totalExpense = sum(expense, t -> true);

        Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
        for (Transaction t : expense) {
            byCategory.merge(categoryName(t), t.getAmount(), BigDecimal::add);
        }

        Highlights.TopCategory topCategory = byCategory.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(entry -> {
                    BigDecimal amount = entry.getValue();
                    double percent = totalExpense.signum() > 0
                            ? amount.multiply(BigDecimal.valueOf(100))
                                    .divide(totalExpense, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0d;
                    BigDecimal prev = categoryTotalsMap(ym.minusMonths(1).toString())
                            .getOrDefault(entry.getKey(), BigDecimal.ZERO);
                    // With no previous spend there is no meaningful percentage
                    // change; report 0 rather than a misleading "+100%".
                    double change = prev.signum() > 0
                            ? amount.subtract(prev).multiply(BigDecimal.valueOf(100))
                                    .divide(prev, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0d;
                    return Highlights.TopCategory.builder()
                            .name(entry.getKey()).amount(scale(amount))
                            .percent(percent).changeVsPrevMonth(change).build();
                })
                .orElse(null);

        Map<String, BigDecimal> byMerchant = new LinkedHashMap<>();
        for (Transaction t : expense) byMerchant.merge(t.getMerchant(), t.getAmount(), BigDecimal::add);
        Highlights.TopMerchant topMerchant = byMerchant.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> Highlights.TopMerchant.builder().name(e.getKey()).amount(scale(e.getValue())).build())
                .orElse(null);

        Map<LocalDate, BigDecimal> byDay = new LinkedHashMap<>();
        for (Transaction t : expense) byDay.merge(t.getDate(), t.getAmount(), BigDecimal::add);
        Highlights.HighestSpendDay highestDay = byDay.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> Highlights.HighestSpendDay.builder()
                        .date(e.getKey().toString()).amount(scale(e.getValue())).build())
                .orElse(null);

        Transaction largest = expense.stream().max(Comparator.comparing(Transaction::getAmount)).orElse(null);

        return Highlights.builder()
                .month(monthStr)
                .topCategory(topCategory)
                .topMerchant(topMerchant)
                .highestSpendDay(highestDay)
                .largestTransaction(EntityMapper.toResponse(largest))
                .build();
    }

    // ---------------------------------------------------------------- helpers

    /** yyyy-MM, validated - a malformed value used to surface as an opaque 500. */
    private YearMonth parseMonth(String monthStr) {
        if (monthStr == null || monthStr.isBlank()) {
            throw new BadRequestException("A month in yyyy-MM format is required.");
        }
        try {
            return YearMonth.parse(monthStr.trim());
        } catch (DateTimeException e) {
            throw new BadRequestException("Invalid month \"" + monthStr + "\" - expected yyyy-MM, e.g. 2026-08.");
        }
    }

    private String categoryName(Transaction t) {
        return t.getCategory() != null ? t.getCategory().getName() : UNCATEGORISED;
    }

    private BigDecimal sum(List<Transaction> txns, Predicate<Transaction> filter) {
        return txns.stream().filter(filter)
                .map(Transaction::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private String money(BigDecimal value) {
        return "₹" + scale(value).stripTrailingZeros().toPlainString();
    }

    private List<CategoryTotal> groupByCategory(List<Transaction> txns) {
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (Transaction t : txns) {
            Long id = t.getCategory() != null ? t.getCategory().getId() : -1L;
            names.put(id, categoryName(t));
            totals.merge(id, t.getAmount(), BigDecimal::add);
        }
        BigDecimal grandTotal = totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        return totals.entrySet().stream()
                .map(e -> CategoryTotal.builder()
                        .categoryId(e.getKey() == -1L ? null : e.getKey())
                        .categoryName(names.get(e.getKey()))
                        .total(scale(e.getValue()))
                        .percent(grandTotal.signum() > 0
                                ? e.getValue().multiply(BigDecimal.valueOf(100))
                                        .divide(grandTotal, 1, RoundingMode.HALF_UP).doubleValue()
                                : 0d)
                        .build())
                .sorted(Comparator.comparing(CategoryTotal::getTotal).reversed())
                .toList();
    }

    private List<DailySpending> groupByDay(List<Transaction> txns, LocalDate from, LocalDate to) {
        Map<LocalDate, BigDecimal> byDay = new TreeMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            byDay.put(d, BigDecimal.ZERO);
        }
        for (Transaction t : txns) {
            byDay.merge(t.getDate(), t.getAmount(), BigDecimal::add);
        }
        return byDay.entrySet().stream()
                .map(e -> DailySpending.builder().date(e.getKey().toString()).amount(scale(e.getValue())).build())
                .toList();
    }

    private List<MerchantTotal> groupByMerchant(List<Transaction> txns) {
        Map<String, BigDecimal> byMerchant = new LinkedHashMap<>();
        for (Transaction t : txns) byMerchant.merge(t.getMerchant(), t.getAmount(), BigDecimal::add);
        return byMerchant.entrySet().stream()
                .map(e -> MerchantTotal.builder().merchant(e.getKey()).total(scale(e.getValue())).build())
                .sorted(Comparator.comparing(MerchantTotal::getTotal).reversed())
                .limit(10)
                .toList();
    }
}
