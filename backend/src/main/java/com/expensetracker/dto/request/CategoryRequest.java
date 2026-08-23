package com.expensetracker.dto.request;

import com.expensetracker.entity.CategoryType;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CategoryRequest {
    @NotBlank
    private String name;
    private CategoryType type;
    private String icon;
    private String color;
    private Boolean active;
}
