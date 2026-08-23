package com.expensetracker.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompareResult {
    private String from;
    private String to;
    private List<CompareCategory> categories;
    private BigDecimal totalFrom;
    private BigDecimal totalTo;
    private String summary;
}
