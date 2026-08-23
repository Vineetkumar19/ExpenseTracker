package com.expensetracker.service;

import com.expensetracker.dto.request.CategoryRequest;
import com.expensetracker.dto.response.CategoryResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.CategoryType;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.IngestionRuleRepository;
import com.expensetracker.repository.RecurringPaymentRepository;
import com.expensetracker.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final RecurringPaymentRepository recurringPaymentRepository;
    private final IngestionRuleRepository ingestionRuleRepository;

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categoryRepository.findAll().stream()
                .sorted(Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
                .map(EntityMapper::toResponse)
                .toList();
    }

    public CategoryResponse create(CategoryRequest req) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) {
            throw new BadRequestException("Category name is required.");
        }
        categoryRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            throw new BadRequestException("A category called \"" + existing.getName() + "\" already exists.");
        });

        Category category = Category.builder()
                .name(name)
                .type(req.getType() != null ? req.getType() : CategoryType.DEBIT)
                .icon(req.getIcon())
                .color(req.getColor())
                .active(req.getActive() == null || req.getActive())
                .build();
        return EntityMapper.toResponse(categoryRepository.save(category));
    }

    public CategoryResponse update(Long id, CategoryRequest req) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));

        if (req.getName() != null && !req.getName().isBlank()) {
            String newName = req.getName().trim();
            categoryRepository.findByNameIgnoreCase(newName).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new BadRequestException("A category called \"" + newName + "\" already exists.");
                }
            });
            category.setName(newName);
        }
        if (req.getType() != null) category.setType(req.getType());
        if (req.getIcon() != null) category.setIcon(req.getIcon());
        if (req.getColor() != null) category.setColor(req.getColor());
        if (req.getActive() != null) category.setActive(req.getActive());

        return EntityMapper.toResponse(categoryRepository.save(category));
    }

    /**
     * Detaches the category from everything that references it before deleting.
     * Without this, deleting a category that has ever been used blows up on a
     * foreign-key constraint. Affected transactions simply become uncategorised
     * rather than being deleted along with it.
     */
    public void delete(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Category not found: " + id);
        }
        transactionRepository.clearCategory(id);
        recurringPaymentRepository.clearCategory(id);
        ingestionRuleRepository.clearDefaultCategory(id);
        categoryRepository.deleteById(id);
    }
}
