package com.expensetracker.service;

import com.expensetracker.entity.Category;
import com.expensetracker.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * V1 category auto-prediction (spec section 11): simple merchant keyword
 * rules with the user always able to override. No ML model needed - this
 * keeps the project simple while still saving repetitive manual tagging.
 */
@Service
@RequiredArgsConstructor
public class CategoryPredictionService {

    private final CategoryRepository categoryRepository;

    private static final Map<String, String> KEYWORD_TO_CATEGORY = new LinkedHashMap<>();
    static {
        KEYWORD_TO_CATEGORY.put("swiggy", "Food");
        KEYWORD_TO_CATEGORY.put("zomato", "Food");
        KEYWORD_TO_CATEGORY.put("restaurant", "Food");
        KEYWORD_TO_CATEGORY.put("cafe", "Food");
        KEYWORD_TO_CATEGORY.put("uber", "Travel");
        KEYWORD_TO_CATEGORY.put("ola", "Travel");
        KEYWORD_TO_CATEGORY.put("rapido", "Travel");
        KEYWORD_TO_CATEGORY.put("irctc", "Travel");
        KEYWORD_TO_CATEGORY.put("amazon", "Shopping");
        KEYWORD_TO_CATEGORY.put("flipkart", "Shopping");
        KEYWORD_TO_CATEGORY.put("myntra", "Shopping");
        KEYWORD_TO_CATEGORY.put("netflix", "Entertainment");
        KEYWORD_TO_CATEGORY.put("hotstar", "Entertainment");
        KEYWORD_TO_CATEGORY.put("spotify", "Entertainment");
        KEYWORD_TO_CATEGORY.put("prime video", "Entertainment");
        KEYWORD_TO_CATEGORY.put("bigbasket", "Groceries");
        KEYWORD_TO_CATEGORY.put("blinkit", "Groceries");
        KEYWORD_TO_CATEGORY.put("zepto", "Groceries");
        KEYWORD_TO_CATEGORY.put("grofers", "Groceries");
        KEYWORD_TO_CATEGORY.put("electricity", "Electricity");
        KEYWORD_TO_CATEGORY.put("eb bill", "Electricity");
        KEYWORD_TO_CATEGORY.put("wifi", "Wifi");
        KEYWORD_TO_CATEGORY.put("broadband", "Wifi");
        KEYWORD_TO_CATEGORY.put("jio", "Recharge");
        KEYWORD_TO_CATEGORY.put("airtel", "Recharge");
        KEYWORD_TO_CATEGORY.put("vodafone", "Recharge");
        KEYWORD_TO_CATEGORY.put("rent", "Rent");
        KEYWORD_TO_CATEGORY.put("emi", "EMI");
        KEYWORD_TO_CATEGORY.put("hospital", "Health");
        KEYWORD_TO_CATEGORY.put("pharmacy", "Health");
        KEYWORD_TO_CATEGORY.put("apollo", "Health");
        KEYWORD_TO_CATEGORY.put("salary", "Salary");
    }

    /** Returns a predicted Category for the merchant text, or empty if no rule matched. */
    public Optional<Category> predict(String merchant) {
        if (merchant == null || merchant.isBlank()) return Optional.empty();
        String lower = merchant.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> rule : KEYWORD_TO_CATEGORY.entrySet()) {
            if (lower.contains(rule.getKey())) {
                return categoryRepository.findByNameIgnoreCase(rule.getValue());
            }
        }
        return Optional.empty();
    }
}
