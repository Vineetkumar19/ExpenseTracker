package com.expensetracker.service;

import com.expensetracker.dto.ReportSnapshot;
import com.expensetracker.dto.response.ReportCompareResponse;
import com.expensetracker.exception.BadRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares two monthly PDF reports produced by this app.
 *
 * <p>The numbers are read from a JSON block embedded in each PDF's metadata by
 * {@link ReportService}, not scraped from the visible page text - so the
 * comparison uses the exact figures the report was built from, and cannot be
 * thrown off by layout, wrapping or a changed table design.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportComparisonService {

    /** Metadata key the snapshot JSON is stored under. */
    public static final String SNAPSHOT_KEY = "Keywords";

    private final ObjectMapper objectMapper;

    public ReportSnapshot readSnapshot(byte[] pdfBytes, String label) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new BadRequestException(label + " is empty.");
        }
        PdfReader reader = null;
        String json;
        try {
            reader = new PdfReader(pdfBytes);
            Map<String, String> info = reader.getInfo();
            json = info == null ? null : info.get(SNAPSHOT_KEY);
        } catch (Exception e) {
            log.warn("Could not open {} as a PDF", label, e);
            throw new BadRequestException(label + " could not be read as a PDF file.");
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                    // nothing useful to do if closing fails
                }
            }
        }

        if (json == null || json.isBlank() || !json.contains(ReportSnapshot.CURRENT_VERSION)) {
            throw new BadRequestException(label + " does not carry report data. Only monthly reports "
                    + "downloaded from the Reports page can be compared - and it must be a report "
                    + "generated after this feature was added, so re-download the month if it is older.");
        }

        try {
            ReportSnapshot snapshot = objectMapper.readValue(json, ReportSnapshot.class);
            if (snapshot.getMonth() == null) {
                throw new BadRequestException(label + " is missing its month.");
            }
            return snapshot;
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Could not parse the report data inside {}", label, e);
            throw new BadRequestException(label + " contains report data this version cannot read.");
        }
    }

    public ReportCompareResponse compare(ReportSnapshot first, ReportSnapshot second) {
        // Always present the older month on the left, whichever order they
        // were uploaded in - "increased/decreased" only means something when
        // the direction of time is fixed.
        ReportSnapshot a = first;
        ReportSnapshot b = second;
        if (a.getMonth().compareTo(b.getMonth()) > 0) {
            a = second;
            b = first;
        }
        if (a.getMonth().equals(b.getMonth())) {
            throw new BadRequestException("Both files are the report for " + label(a)
                    + ". Upload two different months.");
        }

        BigDecimal expenseA = nz(a.getTotalExpense());
        BigDecimal expenseB = nz(b.getTotalExpense());
        BigDecimal expenseChange = expenseB.subtract(expenseA);

        double pct = 0;
        if (expenseA.signum() > 0) {
            pct = expenseChange.multiply(BigDecimal.valueOf(100))
                    .divide(expenseA, 1, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        List<ReportCompareResponse.Line> categories = diff(a.getCategories(), b.getCategories());
        List<ReportCompareResponse.Line> merchants = diff(a.getMerchants(), b.getMerchants());

        return ReportCompareResponse.builder()
                .monthA(label(a))
                .monthB(label(b))
                .expenseA(scale(expenseA))
                .expenseB(scale(expenseB))
                .expenseChange(scale(expenseChange))
                .expenseChangePercent(pct)
                .incomeA(scale(nz(a.getIncome())))
                .incomeB(scale(nz(b.getIncome())))
                .incomeChange(scale(nz(b.getIncome()).subtract(nz(a.getIncome()))))
                .recurringA(scale(nz(a.getRecurringCost())))
                .recurringB(scale(nz(b.getRecurringCost())))
                .transactionCountA(a.getTransactionCount())
                .transactionCountB(b.getTransactionCount())
                .topCategoryA(topName(a.getCategories()))
                .topCategoryB(topName(b.getCategories()))
                .categories(categories)
                .merchants(merchants)
                .summary(buildSummary(label(a), label(b), expenseChange, pct, categories, merchants))
                .build();
    }

    /**
     * Pairs up two months' worth of named amounts, keeping entries that appear
     * on only one side so "what's new" and "what stopped" are both visible.
     */
    private List<ReportCompareResponse.Line> diff(List<ReportSnapshot.NamedAmount> aList,
                                                  List<ReportSnapshot.NamedAmount> bList) {
        Map<String, BigDecimal> aMap = toMap(aList);
        Map<String, BigDecimal> bMap = toMap(bList);

        Map<String, ReportCompareResponse.Line> lines = new LinkedHashMap<>();
        for (Map.Entry<String, BigDecimal> e : aMap.entrySet()) {
            lines.put(e.getKey(), ReportCompareResponse.Line.builder()
                    .name(e.getKey())
                    .a(scale(e.getValue()))
                    .b(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .change(scale(e.getValue().negate()))
                    .status("ONLY_A")
                    .build());
        }
        for (Map.Entry<String, BigDecimal> e : bMap.entrySet()) {
            ReportCompareResponse.Line existing = lines.get(e.getKey());
            if (existing == null) {
                lines.put(e.getKey(), ReportCompareResponse.Line.builder()
                        .name(e.getKey())
                        .a(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .b(scale(e.getValue()))
                        .change(scale(e.getValue()))
                        .status("ONLY_B")
                        .build());
            } else {
                existing.setB(scale(e.getValue()));
                existing.setChange(scale(e.getValue().subtract(existing.getA())));
                existing.setStatus("BOTH");
            }
        }

        List<ReportCompareResponse.Line> out = new ArrayList<>(lines.values());
        // Biggest movements first - that is what a month-to-month read is for.
        out.sort(Comparator.comparing((ReportCompareResponse.Line l) -> l.getChange().abs()).reversed());
        return out;
    }

    private Map<String, BigDecimal> toMap(List<ReportSnapshot.NamedAmount> list) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        if (list == null) return map;
        for (ReportSnapshot.NamedAmount item : list) {
            if (item == null || item.getName() == null || item.getName().isBlank()) continue;
            map.merge(item.getName().trim(), nz(item.getAmount()), BigDecimal::add);
        }
        return map;
    }

    private String buildSummary(String labelA, String labelB, BigDecimal expenseChange, double pct,
                                List<ReportCompareResponse.Line> categories,
                                List<ReportCompareResponse.Line> merchants) {
        StringBuilder sb = new StringBuilder();

        if (expenseChange.signum() == 0) {
            sb.append("You spent exactly the same in ").append(labelB)
                    .append(" as in ").append(labelA).append(".");
        } else {
            sb.append("Spending ")
                    .append(expenseChange.signum() > 0 ? "rose" : "fell")
                    .append(" by ").append(money(expenseChange.abs()))
                    .append(" from ").append(labelA).append(" to ").append(labelB);
            if (pct != 0) {
                sb.append(" (").append(pct > 0 ? "+" : "").append(round1(pct)).append("%)");
            }
            sb.append(".");
        }

        ReportCompareResponse.Line topRise = categories.stream()
                .filter(c -> c.getChange().signum() > 0).findFirst().orElse(null);
        ReportCompareResponse.Line topFall = categories.stream()
                .filter(c -> c.getChange().signum() < 0).findFirst().orElse(null);

        if (topRise != null) {
            sb.append(" The biggest increase was ").append(topRise.getName())
                    .append(" (+").append(money(topRise.getChange())).append(")");
            if (topFall != null) {
                sb.append(", and the biggest drop was ").append(topFall.getName())
                        .append(" (-").append(money(topFall.getChange().abs())).append(")");
            }
            sb.append(".");
        } else if (topFall != null) {
            sb.append(" The biggest drop was ").append(topFall.getName())
                    .append(" (-").append(money(topFall.getChange().abs())).append(").");
        }

        long newCats = categories.stream().filter(c -> "ONLY_B".equals(c.getStatus())).count();
        long goneCats = categories.stream().filter(c -> "ONLY_A".equals(c.getStatus())).count();
        if (newCats > 0 || goneCats > 0) {
            sb.append(" ");
            if (newCats > 0) {
                sb.append(newCats).append(newCats == 1 ? " category was" : " categories were")
                        .append(" new in ").append(labelB);
            }
            if (newCats > 0 && goneCats > 0) sb.append(", and ");
            if (goneCats > 0) {
                sb.append(goneCats).append(goneCats == 1 ? " category" : " categories")
                        .append(" had no spend in ").append(labelB);
            }
            sb.append(".");
        }

        long newMerchants = merchants.stream().filter(m -> "ONLY_B".equals(m.getStatus())).count();
        if (newMerchants > 0) {
            sb.append(" You paid ").append(newMerchants)
                    .append(newMerchants == 1 ? " merchant" : " merchants")
                    .append(" in ").append(labelB).append(" that didn't appear in ").append(labelA).append(".");
        }

        return sb.toString();
    }

    private String topName(List<ReportSnapshot.NamedAmount> list) {
        if (list == null || list.isEmpty()) return null;
        return list.stream()
                .filter(c -> c != null && c.getName() != null)
                .max(Comparator.comparing(c -> nz(c.getAmount())))
                .map(ReportSnapshot.NamedAmount::getName)
                .orElse(null);
    }

    private String label(ReportSnapshot s) {
        return s.getMonthLabel() != null && !s.getMonthLabel().isBlank() ? s.getMonthLabel() : s.getMonth();
    }

    private String money(BigDecimal v) {
        return "Rs. " + scale(nz(v)).toPlainString();
    }

    private String round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }
}
