package com.feepayment.controller;

import com.feepayment.model.ApiResponse;
import com.feepayment.model.ReportResponse;
import com.feepayment.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ReportController — Simple REST endpoints exposing live Fee Payment Reports & Analytics.
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ReportController {

    private final ReportService reportService;
    private final com.feepayment.service.PdfGenerationService pdfGenerationService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse> getSummaryKpi() {
        ReportResponse.SummaryKpi kpi = reportService.getSummaryKpi();
        return ResponseEntity.ok(ApiResponse.ok("Report KPI summary retrieved.", kpi));
    }

    @GetMapping("/department-wise")
    public ResponseEntity<ApiResponse> getDepartmentWiseCollection() {
        List<ReportResponse.DepartmentCollectionRow> list = reportService.getDepartmentWiseCollection();
        return ResponseEntity.ok(ApiResponse.ok("Department-wise collection report retrieved.", list));
    }

    @GetMapping("/payments")
    public ResponseEntity<ApiResponse> getPaymentReport(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status) {
        List<ReportResponse.PaymentReportRow> list = reportService.getPaymentReport(department, status);
        return ResponseEntity.ok(ApiResponse.ok("Payment report retrieved.", list));
    }

    /**
     * Backward-compatible alias for payments report
     */
    @GetMapping("/collection")
    public ResponseEntity<ApiResponse> getFeeCollectionReport(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status) {
        return getPaymentReport(department, status);
    }

    /**
     * GET /api/reports/pdf — Download College Financial & Collection Report PDF
     */
    @GetMapping("/pdf")
    public ResponseEntity<?> downloadReportPdf(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status,
            org.springframework.security.core.Authentication auth) {
        try {
            if (auth == null) {
                return ResponseEntity.status(401).body(ApiResponse.error("Authentication required."));
            }
            boolean isStaff = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_ACCOUNTS"));
            if (!isStaff) {
                return ResponseEntity.status(403).body(ApiResponse.error("Access denied: Only Admin and Accounts Officer can download reports."));
            }

            ReportResponse.SummaryKpi kpi = reportService.getSummaryKpi();
            List<ReportResponse.DepartmentCollectionRow> deptRows = reportService.getDepartmentWiseCollection();
            List<ReportResponse.PaymentReportRow> paymentRows = reportService.getPaymentReport(department, status);

            byte[] pdfBytes = pdfGenerationService.generateFinancialReportPdf(kpi, deptRows, paymentRows);
            String dateStr = java.time.LocalDate.now().toString();
            String filename = "financial-report-" + dateStr + ".pdf";

            return ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(pdfBytes);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(ApiResponse.error("Failed to generate report PDF: " + e.getMessage()));
        }
    }
}
