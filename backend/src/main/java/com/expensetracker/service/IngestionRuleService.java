package com.expensetracker.service;

import com.expensetracker.dto.request.IngestionRuleRequest;
import com.expensetracker.dto.response.IngestionRuleResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.IngestionChannel;
import com.expensetracker.entity.IngestionRule;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.IngestionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Service
@RequiredArgsConstructor
@Transactional
public class IngestionRuleService {

    private final IngestionRuleRepository ingestionRuleRepository;
    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<IngestionRuleResponse> list() {
        return ingestionRuleRepository.findAll().stream()
                .sorted(Comparator.comparing(IngestionRule::getChannel)
                        .thenComparing(r -> r.getName() == null ? "" : r.getName()))
                .map(this::toResponse)
                .toList();
    }

    public IngestionRuleResponse create(IngestionRuleRequest req) {
        validateRegex(req.getAmountRegex(), "Amount pattern", true);
        validateRegex(req.getMerchantRegex(), "Merchant pattern", false);

        IngestionRule rule = IngestionRule.builder()
                .name(req.getName().trim())
                .channel(req.getChannel() != null ? req.getChannel() : IngestionChannel.SMS)
                .senderMatch(req.getSenderMatch().trim())
                .amountRegex(req.getAmountRegex().trim())
                .merchantRegex(blankToNull(req.getMerchantRegex()))
                .debitKeywords(orDefault(req.getDebitKeywords(), "debited,spent,paid,purchase,withdrawn,sent"))
                .creditKeywords(orDefault(req.getCreditKeywords(), "credited,received,refund,cashback,deposited"))
                .defaultCategory(resolveCategory(req.getDefaultCategoryId()))
                .active(req.getActive() == null || req.getActive())
                .seeded(false)
                .build();
        if (req.getIgnoreKeywords() != null) {
            rule.setIgnoreKeywords(req.getIgnoreKeywords());
        }
        return toResponse(ingestionRuleRepository.save(rule));
    }

    public IngestionRuleResponse update(Long id, IngestionRuleRequest req) {
        IngestionRule rule = ingestionRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingestion rule not found: " + id));

        if (req.getAmountRegex() != null) {
            validateRegex(req.getAmountRegex(), "Amount pattern", true);
            rule.setAmountRegex(req.getAmountRegex().trim());
        }
        if (req.getMerchantRegex() != null) {
            validateRegex(req.getMerchantRegex(), "Merchant pattern", false);
            rule.setMerchantRegex(blankToNull(req.getMerchantRegex()));
        }
        if (req.getName() != null) rule.setName(req.getName().trim());
        if (req.getChannel() != null) rule.setChannel(req.getChannel());
        if (req.getSenderMatch() != null) rule.setSenderMatch(req.getSenderMatch().trim());
        if (req.getDebitKeywords() != null) rule.setDebitKeywords(req.getDebitKeywords());
        if (req.getCreditKeywords() != null) rule.setCreditKeywords(req.getCreditKeywords());
        if (req.getIgnoreKeywords() != null) rule.setIgnoreKeywords(req.getIgnoreKeywords());
        if (req.getDefaultCategoryId() != null) rule.setDefaultCategory(resolveCategory(req.getDefaultCategoryId()));
        if (req.getActive() != null) rule.setActive(req.getActive());

        return toResponse(ingestionRuleRepository.save(rule));
    }

    public void delete(Long id) {
        if (!ingestionRuleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Ingestion rule not found: " + id);
        }
        ingestionRuleRepository.deleteById(id);
    }

    /**
     * A rule is only useful if its amount pattern compiles and exposes a capture
     * group - catching that here beats discovering it silently at 2am when a
     * payment fails to import.
     */
    private void validateRegex(String regex, String label, boolean requireGroup) {
        if (regex == null || regex.isBlank()) {
            if (requireGroup) throw new BadRequestException(label + " is required.");
            return;
        }
        try {
            Pattern compiled = Pattern.compile(regex);
            if (requireGroup && compiled.matcher("").groupCount() < 1) {
                throw new BadRequestException(label + " must contain one capturing group, e.g. ([0-9,.]+)");
            }
        } catch (PatternSyntaxException e) {
            throw new BadRequestException(label + " is not a valid regular expression: " + e.getDescription());
        }
    }

    private Category resolveCategory(Long categoryId) {
        if (categoryId == null) return null;
        return categoryRepository.findById(categoryId).orElse(null);
    }

    private String orDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private IngestionRuleResponse toResponse(IngestionRule r) {
        Category c = r.getDefaultCategory();
        return IngestionRuleResponse.builder()
                .id(r.getId())
                .name(r.getName())
                .channel(r.getChannel())
                .senderMatch(r.getSenderMatch())
                .amountRegex(r.getAmountRegex())
                .merchantRegex(r.getMerchantRegex())
                .debitKeywords(r.getDebitKeywords())
                .creditKeywords(r.getCreditKeywords())
                .ignoreKeywords(r.getIgnoreKeywords())
                .defaultCategoryId(c != null ? c.getId() : null)
                .defaultCategoryName(c != null ? c.getName() : null)
                .active(r.isActive())
                .seeded(r.isSeeded())
                .build();
    }
}
