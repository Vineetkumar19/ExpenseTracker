package com.expensetracker.service;

import com.expensetracker.dto.ReportSnapshot;
import com.expensetracker.dto.response.*;
import com.expensetracker.entity.Transaction;
import com.expensetracker.entity.TransactionType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Generates the monthly PDF report (spec section 18). Reuses AnalyticsService
 * so the numbers here always match the dashboard - there is exactly one
 * calculation path for the underlying figures.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ReportService {

    private final AnalyticsService analyticsService;
    private final TransactionService transactionService;
    private final ObjectMapper objectMapper;

    private static final Color NAVY = new Color(0x21, 0x24, 0x5B);
    private static final Color MUTED = new Color(0x8B, 0x8F, 0xA8);
    private static final Color BORDER = new Color(0xEC, 0xED, 0xF6);

    public byte[] generateMonthlyReport(int year, int month) throws DocumentException {
        String monthStr = String.format("%04d-%02d", year, month);
        YearMonth ym = YearMonth.of(year, month);
        String monthLabel = ym.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + year;

        DashboardSummary dashboard = analyticsService.dashboard(monthStr);
        MonthlyAnalytics monthly = analyticsService.monthly(monthStr, TransactionType.DEBIT);
        CompareResult compare;
        try {
            compare = analyticsService.compare(ym.minusMonths(1).toString(), monthStr);
        } catch (Exception e) {
            compare = null;
        }
        List<Transaction> txns = transactionService.findEntitiesBetween(ym.atDay(1), ym.atEndOfMonth());

        Document document = new Document(PageSize.A4, 40, 40, 50, 50);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, out);

        // Carry the month's figures inside the file itself. The hosted database
        // is wiped periodically, so the PDF - not the database - is what makes
        // a month comparable later on. Written before open() so it lands in the
        // document info dictionary.
        document.addTitle("Expense Report " + monthLabel);
        document.addCreator("Personal UPI Expense Tracker");
        document.addKeywords(buildSnapshotJson(monthStr, monthLabel, dashboard, monthly, txns.size()));

        document.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, NAVY);
        Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 11, MUTED);
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, NAVY);
        Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
        Font boldBodyFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        Font tableHeaderFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        Font tableCellFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);

        document.add(new Paragraph("Personal UPI Expense Tracker", titleFont));
        document.add(new Paragraph("Monthly Report — " + monthLabel, subtitleFont));
        document.add(Chunk.NEWLINE);

        // --- Summary table ---
        document.add(new Paragraph("Summary", sectionFont));
        document.add(new Paragraph(" "));
        PdfPTable summary = new PdfPTable(2);
        summary.setWidthPercentage(100);
        addSummaryRow(summary, "Total income", currency(dashboard.getIncome()), bodyFont, boldBodyFont);
        addSummaryRow(summary, "Total expenses", currency(dashboard.getTotalExpense()), bodyFont, boldBodyFont);
        addSummaryRow(summary, "Recurring cost", currency(dashboard.getRecurringCommitted()), bodyFont, boldBodyFont);
        addSummaryRow(summary, "Expenses", currency(dashboard.getVariableSpent()), bodyFont, boldBodyFont);
        addSummaryRow(summary, "Remaining balance", currency(dashboard.getVariableRemaining()), bodyFont, boldBodyFont);
        document.add(summary);
        document.add(Chunk.NEWLINE);

        // --- Category breakdown ---
        document.add(new Paragraph("Expense by Category", sectionFont));
        document.add(new Paragraph(" "));
        if (monthly.getCategoryTotals().isEmpty()) {
            document.add(new Paragraph("No expenses recorded this month.", bodyFont));
        } else {
            PdfPTable catTable = new PdfPTable(3);
            catTable.setWidthPercentage(100);
            catTable.setWidths(new float[]{2f, 1f, 1f});
            addHeaderCell(catTable, "Category", tableHeaderFont);
            addHeaderCell(catTable, "Share", tableHeaderFont);
            addHeaderCell(catTable, "Amount", tableHeaderFont);
            for (CategoryTotal ct : monthly.getCategoryTotals()) {
                addBodyCell(catTable, ct.getCategoryName(), tableCellFont);
                addBodyCell(catTable, ((int) ct.getPercent()) + "%", tableCellFont);
                addBodyCell(catTable, currency(ct.getTotal()), tableCellFont);
            }
            document.add(catTable);

            CategoryTotal top = monthly.getCategoryTotals().get(0);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Top spending category: " + top.getCategoryName() + " (" + currency(top.getTotal()) + ")", boldBodyFont));
        }
        document.add(Chunk.NEWLINE);

        // --- Top merchants ---
        document.add(new Paragraph("Top Merchants", sectionFont));
        document.add(new Paragraph(" "));
        if (monthly.getTopMerchants().isEmpty()) {
            document.add(new Paragraph("No merchant data this month.", bodyFont));
        } else {
            PdfPTable merchantTable = new PdfPTable(2);
            merchantTable.setWidthPercentage(100);
            addHeaderCell(merchantTable, "Merchant", tableHeaderFont);
            addHeaderCell(merchantTable, "Amount", tableHeaderFont);
            for (MerchantTotal mt : monthly.getTopMerchants()) {
                addBodyCell(merchantTable, mt.getMerchant(), tableCellFont);
                addBodyCell(merchantTable, currency(mt.getTotal()), tableCellFont);
            }
            document.add(merchantTable);
        }
        document.add(Chunk.NEWLINE);

        // --- Comparison ---
        if (compare != null) {
            document.add(new Paragraph("Month-over-Month Comparison", sectionFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(compare.getSummary(), bodyFont));
            document.add(Chunk.NEWLINE);
        }

        // --- Transaction list ---
        document.add(new Paragraph("Transactions (" + txns.size() + ")", sectionFont));
        document.add(new Paragraph(" "));
        if (txns.isEmpty()) {
            document.add(new Paragraph("No transactions recorded this month.", bodyFont));
        } else {
            PdfPTable txnTable = new PdfPTable(5);
            txnTable.setWidthPercentage(100);
            txnTable.setWidths(new float[]{1.2f, 2.2f, 1.4f, 1.4f, 1.2f});
            addHeaderCell(txnTable, "Date", tableHeaderFont);
            addHeaderCell(txnTable, "Merchant", tableHeaderFont);
            addHeaderCell(txnTable, "Category", tableHeaderFont);
            addHeaderCell(txnTable, "Source", tableHeaderFont);
            addHeaderCell(txnTable, "Amount", tableHeaderFont);
            txns.stream()
                    .sorted((a, b) -> b.getDate().compareTo(a.getDate()))
                    .forEach(t -> {
                        addBodyCell(txnTable, t.getDate().toString(), tableCellFont);
                        addBodyCell(txnTable, t.getMerchant(), tableCellFont);
                        addBodyCell(txnTable, t.getCategory() != null ? t.getCategory().getName() : "-", tableCellFont);
                        addBodyCell(txnTable, t.getPaymentSource(), tableCellFont);
                        String sign = t.getType() == TransactionType.CREDIT ? "+" : "-";
                        addBodyCell(txnTable, sign + currency(t.getAmount()), tableCellFont);
                    });
            document.add(txnTable);
        }

        document.close();
        return out.toByteArray();
    }

    private void addSummaryRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorderColor(BORDER);
        labelCell.setPadding(6);
        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorderColor(BORDER);
        valueCell.setPadding(6);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    private void addHeaderCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(NAVY);
        cell.setPadding(6);
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "-" : text, font));
        cell.setPadding(6);
        cell.setBorderColor(BORDER);
        table.addCell(cell);
    }

    private String currency(BigDecimal amount) {
        if (amount == null) amount = BigDecimal.ZERO;
        return "Rs. " + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Serialises the month into the JSON block embedded in the PDF metadata.
     * A failure here must never cost the user their report, so it degrades to
     * an empty marker rather than aborting generation - the visible report is
     * still perfectly valid, it just won't be comparable.
     */
    private String buildSnapshotJson(String monthStr, String monthLabel, DashboardSummary dashboard,
                                     MonthlyAnalytics monthly, int transactionCount) {
        try {
            List<ReportSnapshot.NamedAmount> categories = monthly.getCategoryTotals().stream()
                    .map(ct -> ReportSnapshot.NamedAmount.builder()
                            .name(ct.getCategoryName())
                            .amount(ct.getTotal())
                            .percent(ct.getPercent())
                            .build())
                    .toList();

            List<ReportSnapshot.NamedAmount> merchants = monthly.getTopMerchants().stream()
                    .map(mt -> ReportSnapshot.NamedAmount.builder()
                            .name(mt.getMerchant())
                            .amount(mt.getTotal())
                            .build())
                    .toList();

            ReportSnapshot snapshot = ReportSnapshot.builder()
                    .version(ReportSnapshot.CURRENT_VERSION)
                    .month(monthStr)
                    .monthLabel(monthLabel)
                    .income(dashboard.getIncome())
                    .totalExpense(dashboard.getTotalExpense())
                    .recurringCost(dashboard.getRecurringCommitted())
                    .variableSpent(dashboard.getVariableSpent())
                    .remainingBalance(dashboard.getVariableRemaining())
                    .transactionCount(transactionCount)
                    .categories(categories)
                    .merchants(merchants)
                    .build();

            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            log.warn("Could not embed report data for {}; the PDF will not be comparable", monthStr, e);
            return "";
        }
    }
}
