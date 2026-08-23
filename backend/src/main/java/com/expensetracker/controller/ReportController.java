package com.expensetracker.controller;

import com.expensetracker.dto.ReportSnapshot;
import com.expensetracker.dto.response.ReportCompareResponse;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.service.ReportComparisonService;
import com.expensetracker.service.ReportService;
import com.lowagie.text.DocumentException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final ReportComparisonService reportComparisonService;

    @GetMapping("/monthly.pdf")
    public ResponseEntity<byte[]> monthlyPdf(@RequestParam int year, @RequestParam int month) throws DocumentException {
        byte[] pdf = reportService.generateMonthlyReport(year, month);
        String filename = String.format("expense-report-%04d-%02d.pdf", year, month);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    /**
     * Compares two monthly PDF reports. Stateless on purpose: everything comes
     * from the two uploaded files, so this keeps working across the periodic
     * database resets that make a stored multi-month history impossible.
     */
    @PostMapping(value = "/compare", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReportCompareResponse compareReports(@RequestParam("fileA") MultipartFile fileA,
                                                @RequestParam("fileB") MultipartFile fileB) {
        ReportSnapshot a = reportComparisonService.readSnapshot(bytesOf(fileA, "The first file"), "The first file");
        ReportSnapshot b = reportComparisonService.readSnapshot(bytesOf(fileB, "The second file"), "The second file");
        return reportComparisonService.compare(a, b);
    }

    private byte[] bytesOf(MultipartFile file, String label) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException(label + " is missing.");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException(label + " could not be read.");
        }
    }
}
