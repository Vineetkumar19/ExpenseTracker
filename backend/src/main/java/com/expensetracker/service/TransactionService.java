package com.expensetracker.service;

import com.expensetracker.dto.request.TransactionRequest;
import com.expensetracker.dto.response.PageResponse;
import com.expensetracker.dto.response.TransactionResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.RecurringPayment;
import com.expensetracker.entity.Transaction;
import com.expensetracker.entity.TransactionSource;
import com.expensetracker.entity.TransactionType;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.RecurringPaymentRepository;
import com.expensetracker.repository.TransactionRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final RecurringPaymentRepository recurringPaymentRepository;
    private final CategoryPredictionService categoryPredictionService;

    private static final int MAX_PAGE_SIZE = 200;
    private static final int MERCHANT_MAX = 160;
    private static final int PAYMENT_SOURCE_MAX = 60;
    private static final int NOTE_MAX = 500;

    /** Only these may be sorted on - anything else is an invalid-property 500 waiting to happen. */
    private static final Set<String> SORTABLE = Set.of("date", "amount", "merchant", "createdAt", "type");

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> search(
            String merchant, Long categoryId, String paymentSource, TransactionType type,
            LocalDate from, LocalDate to, BigDecimal minAmount, BigDecimal maxAmount,
            Boolean recurring, int page, int size, String sort) {

        if (from != null && to != null && to.isBefore(from)) {
            throw new BadRequestException("The 'to' date cannot be before the 'from' date.");
        }
        if (minAmount != null && maxAmount != null && maxAmount.compareTo(minAmount) < 0) {
            throw new BadRequestException("Maximum amount cannot be less than the minimum amount.");
        }

        Specification<Transaction> spec = buildSpecification(
                merchant, categoryId, paymentSource, type, from, to, minAmount, maxAmount, recurring);

        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize, parseSort(sort));
        Page<Transaction> result = transactionRepository.findAll(spec, pageable);

        return PageResponse.<TransactionResponse>builder()
                .content(result.getContent().stream().map(EntityMapper::toResponse).toList())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .page(result.getNumber())
                .size(result.getSize())
                .build();
    }

    @Transactional(readOnly = true)
    public List<Transaction> findEntitiesBetween(LocalDate from, LocalDate to) {
        return transactionRepository.findByDateBetween(from, to);
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(Long id) {
        return EntityMapper.toResponse(findEntity(id));
    }

    @Transactional(readOnly = true)
    public Transaction findEntity(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
    }

    public TransactionResponse create(TransactionRequest req) {
        validateAmount(req.getAmount());
        validateDate(req.getDate());

        Category category = resolveCategory(req.getCategoryId(), req.getMerchant());
        RecurringPayment recurring = resolveRecurring(req.getRecurringId());

        Transaction txn = Transaction.builder()
                .date(req.getDate())
                .amount(req.getAmount())
                .type(req.getType())
                .merchant(truncate(req.getMerchant(), MERCHANT_MAX))
                .category(category)
                .paymentSource(truncate(req.getPaymentSource(), PAYMENT_SOURCE_MAX))
                .note(truncate(req.getNote(), NOTE_MAX))
                .recurring(recurring)
                .source(TransactionSource.MANUAL)
                .build();

        return EntityMapper.toResponse(transactionRepository.save(txn));
    }

    /**
     * Partial update. Fields absent from the request are left untouched;
     * category, note and the recurring link can be explicitly cleared by
     * sending an empty value, which the previous null-check-only version
     * made impossible.
     */
    public TransactionResponse update(Long id, TransactionRequest req) {
        Transaction txn = findEntity(id);

        if (req.getDate() != null) {
            validateDate(req.getDate());
            txn.setDate(req.getDate());
        }
        if (req.getAmount() != null) {
            validateAmount(req.getAmount());
            txn.setAmount(req.getAmount());
        }
        if (req.getType() != null) txn.setType(req.getType());
        if (StringUtils.hasText(req.getMerchant())) {
            txn.setMerchant(truncate(req.getMerchant(), MERCHANT_MAX));
        }
        if (StringUtils.hasText(req.getPaymentSource())) {
            txn.setPaymentSource(truncate(req.getPaymentSource(), PAYMENT_SOURCE_MAX));
        }
        if (req.isClearCategory()) {
            txn.setCategory(null);
        } else if (req.getCategoryId() != null) {
            txn.setCategory(categoryRepository.findById(req.getCategoryId()).orElse(null));
        }
        if (req.getNote() != null) {
            txn.setNote(req.getNote().isBlank() ? null : truncate(req.getNote(), NOTE_MAX));
        }
        if (req.isClearRecurring()) {
            txn.setRecurring(null);
        } else if (req.getRecurringId() != null) {
            txn.setRecurring(resolveRecurring(req.getRecurringId()));
        }

        return EntityMapper.toResponse(transactionRepository.save(txn));
    }

    public void delete(Long id) {
        if (!transactionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Transaction not found: " + id);
        }
        transactionRepository.deleteById(id);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Amount must be greater than zero.");
        }
        if (amount.precision() - amount.scale() > 10) {
            throw new BadRequestException("Amount is too large.");
        }
    }

    private void validateDate(LocalDate date) {
        if (date == null) {
            throw new BadRequestException("Date is required.");
        }
        if (date.isAfter(LocalDate.now().plusDays(1))) {
            throw new BadRequestException("Transaction date cannot be in the future.");
        }
        if (date.getYear() < 1970) {
            throw new BadRequestException("Transaction date is unrealistically old.");
        }
    }

    private Category resolveCategory(Long categoryId, String merchant) {
        if (categoryId != null) {
            return categoryRepository.findById(categoryId).orElse(null);
        }
        return categoryPredictionService.predict(merchant).orElse(null);
    }

    private RecurringPayment resolveRecurring(Long recurringId) {
        if (recurringId == null) return null;
        return recurringPaymentRepository.findById(recurringId).orElse(null);
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }

    private Specification<Transaction> buildSpecification(
            String merchant, Long categoryId, String paymentSource, TransactionType type,
            LocalDate from, LocalDate to, BigDecimal minAmount, BigDecimal maxAmount, Boolean recurring) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (StringUtils.hasText(merchant)) {
                String like = "%" + merchant.toLowerCase().trim() + "%";
                Predicate merchantMatch = cb.like(cb.lower(root.get("merchant")), like);
                Predicate noteMatch = cb.and(
                        cb.isNotNull(root.get("note")),
                        cb.like(cb.lower(root.get("note")), like)
                );
                predicates.add(cb.or(merchantMatch, noteMatch));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (StringUtils.hasText(paymentSource)) {
                predicates.add(cb.equal(root.get("paymentSource"), paymentSource));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("date"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("date"), to));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            if (recurring != null) {
                predicates.add(recurring ? cb.isNotNull(root.get("recurring")) : cb.isNull(root.get("recurring")));
            }

            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Sort parseSort(String sort) {
        Sort fallback = Sort.by(Sort.Direction.DESC, "date").and(Sort.by(Sort.Direction.DESC, "id"));
        if (!StringUtils.hasText(sort)) return fallback;

        String[] parts = sort.split(",");
        String property = parts[0].trim();
        if (!SORTABLE.contains(property)) {
            return fallback;
        }
        Sort.Direction direction = (parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()))
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        // Secondary key keeps paging stable when many rows share a date.
        return Sort.by(direction, property).and(Sort.by(Sort.Direction.DESC, "id"));
    }
}
