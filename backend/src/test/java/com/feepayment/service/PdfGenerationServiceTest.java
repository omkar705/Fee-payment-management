package com.feepayment.service;

import com.feepayment.model.ReceiptDetails;
import com.feepayment.model.ReportResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PdfGenerationServiceTest {

    private PdfGenerationService pdfService;

    @BeforeEach
    void setUp() {
        pdfService = new PdfGenerationService();
    }

    @Test
    @DisplayName("Receipt PDF generation produces a valid non-empty PDF byte stream")
    void testGenerateReceiptPdf_Success() {
        ReceiptDetails details = new ReceiptDetails();
        details.setReceiptId(101L);
        details.setReceiptNumber("REC-2024-00101");
        details.setGeneratedDate(LocalDateTime.now());
        details.setTransactionId(501L);
        details.setTransactionReference("TXN_REF_998877");
        details.setOrderId("ORD_998877");
        details.setGatewayName("RAZORPAY");
        details.setTransactionStatus("SUCCESS");
        details.setAmount(new BigDecimal("60000.00"));
        details.setCurrency("INR");
        details.setVerifiedBy("SYSTEM_AUTO_VERIFIED");

        details.setStudentId(1L);
        details.setStudentName("Aarav Suresh Sharma");
        details.setStudentPrn("PRN2024IT1001");
        details.setStudentEmail("aarav.sharma@mmcoe.edu.in");
        details.setStudentMobile("9876543210");
        details.setDepartment("Information Technology");
        details.setCourse("B.Tech IT");
        details.setAcademicYear("2024-2025");

        byte[] pdfBytes = pdfService.generateReceiptPdf(
                details,
                new BigDecimal("95000.00"),
                new BigDecimal("60000.00"),
                new BigDecimal("35000.00"),
                "Installment 1 of 2 (Tuition & Academic Fees)"
        );

        assertNotNull(pdfBytes, "PDF bytes should not be null");
        assertTrue(pdfBytes.length > 500, "PDF bytes should have substantive length");

        // Verify standard PDF header %PDF-
        String header = new String(pdfBytes, 0, 5);
        assertEquals("%PDF-", header, "File must start with standard PDF magic number %PDF-");
    }

    @Test
    @DisplayName("Receipt PDF generation handles edge cases: long names, nulls, and pending status")
    void testGenerateReceiptPdf_EdgeCases() {
        ReceiptDetails details = new ReceiptDetails();
        details.setReceiptId(999L);
        details.setReceiptNumber("REC-TEST-PENDING");
        details.setGeneratedDate(LocalDateTime.now());
        details.setTransactionId(999L);
        details.setTransactionReference("TXN-PENDING-REF");
        details.setTransactionStatus("PENDING");
        details.setAmount(new BigDecimal("12500.50"));

        details.setStudentName("Very Long Name Exceeding Normal Expected Standard Column Boundaries With Multiple Surnames And Middle Names");
        details.setStudentPrn("PRN-LONG-9999");
        details.setStudentEmail("long.name@example.com");

        byte[] pdfBytes = pdfService.generateReceiptPdf(
                details,
                null, // null total fee
                null, // null paid so far
                null, // null balance
                null  // null installment label
        );

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));
    }

    @Test
    @DisplayName("Fee Statement PDF generation produces a valid non-empty PDF")
    void testGenerateFeeStatementPdf_Success() {
        Map<String, Object> dashboardData = new HashMap<>();
        Map<String, Object> studentMap = new HashMap<>();
        studentMap.put("name", "Neha Rajesh Patil");
        studentMap.put("prn", "PRN2024CS2002");
        studentMap.put("email", "neha.patil@mmcoe.edu.in");
        studentMap.put("department", "Computer Engineering");
        studentMap.put("academicYear", "2024-2025");
        studentMap.put("category", "OBC");
        studentMap.put("rollNumber", "24CS2002");

        dashboardData.put("student", studentMap);

        Map<String, Object> feeStatus = new HashMap<>();
        feeStatus.put("totalFee", new BigDecimal("95000.00"));
        feeStatus.put("totalPaid", new BigDecimal("47500.00"));
        feeStatus.put("remainingBalance", new BigDecimal("47500.00"));
        feeStatus.put("status", "PARTIALLY_PAID");

        List<Map<String, Object>> feeHeads = new ArrayList<>();
        Map<String, Object> fh1 = new HashMap<>();
        fh1.put("name", "Tuition Fee");
        fh1.put("amount", new BigDecimal("65000.00"));
        feeHeads.add(fh1);

        Map<String, Object> fh2 = new HashMap<>();
        fh2.put("name", "Development Fee");
        fh2.put("amount", new BigDecimal("15000.00"));
        feeHeads.add(fh2);

        feeStatus.put("feeBreakdown", feeHeads);

        List<Map<String, Object>> installments = new ArrayList<>();
        Map<String, Object> inst1 = new HashMap<>();
        inst1.put("installmentNumber", 1);
        inst1.put("amount", new BigDecimal("47500.00"));
        inst1.put("dueDate", "2024-09-30");
        inst1.put("status", "PAID");
        installments.add(inst1);

        Map<String, Object> inst2 = new HashMap<>();
        inst2.put("installmentNumber", 2);
        inst2.put("amount", new BigDecimal("47500.00"));
        inst2.put("dueDate", "2025-01-31");
        inst2.put("status", "PENDING");
        installments.add(inst2);

        feeStatus.put("installments", installments);
        dashboardData.put("feeStatus", feeStatus);

        List<Map<String, Object>> transactions = new ArrayList<>();
        Map<String, Object> txn1 = new HashMap<>();
        txn1.put("receiptNumber", "REC-2024-00201");
        txn1.put("amount", new BigDecimal("47500.00"));
        txn1.put("status", "SUCCESS");
        txn1.put("createdAt", "2024-09-28 10:15:00");
        txn1.put("gatewayName", "RAZORPAY");
        transactions.add(txn1);

        byte[] pdfBytes = pdfService.generateFeeStatementPdf(dashboardData, transactions);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));
    }

    @Test
    @DisplayName("Financial Audit Report PDF generation produces valid PDF and handles empty datasets")
    void testGenerateFinancialReportPdf() {
        ReportResponse.SummaryKpi kpi = new ReportResponse.SummaryKpi(
                new BigDecimal("1250000.00"),
                new BigDecimal("350000.00"),
                45L,
                12L
        );

        List<ReportResponse.DepartmentCollectionRow> deptRows = new ArrayList<>();
        deptRows.add(new ReportResponse.DepartmentCollectionRow("Computer Engineering", 25L, new BigDecimal("650000.00"), new BigDecimal("150000.00")));
        deptRows.add(new ReportResponse.DepartmentCollectionRow("Information Technology", 20L, new BigDecimal("600000.00"), new BigDecimal("200000.00")));

        List<ReportResponse.PaymentReportRow> recentPayments = new ArrayList<>();
        ReportResponse.PaymentReportRow payRow = new ReportResponse.PaymentReportRow();
        payRow.setTransactionId(1L);
        payRow.setReceiptNumber("REC-2024-001");
        payRow.setStudentName("Rohan Verma");
        payRow.setPrn("PRN2024ME3001");
        payRow.setDepartment("Mechanical");
        payRow.setAcademicYear("2024-2025");
        payRow.setAmount(new BigDecimal("50000.00"));
        payRow.setPaymentDate("2024-10-15 11:30:00");
        payRow.setStatus("SUCCESS");
        payRow.setGatewayName("RAZORPAY");
        recentPayments.add(payRow);

        byte[] pdfBytes = pdfService.generateFinancialReportPdf(kpi, deptRows, recentPayments);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));

        // Edge case: Empty lists
        byte[] emptyPdfBytes = pdfService.generateFinancialReportPdf(null, Collections.emptyList(), Collections.emptyList());
        assertNotNull(emptyPdfBytes);
        assertTrue(emptyPdfBytes.length > 500);
        assertEquals("%PDF-", new String(emptyPdfBytes, 0, 5));
    }

    @Test
    @DisplayName("Currency formatting and Indian number words convert correctly")
    void testFormattingAndWords() {
        assertEquals("Rs. 0.00", pdfService.formatCurrency(null));
        assertEquals("Rs. 60,000.00", pdfService.formatCurrency(new BigDecimal("60000.00")));
        assertEquals("Rs. 1,25,000.50", pdfService.formatCurrency(new BigDecimal("125000.50")));
        assertEquals("Rs. 10,00,000.00", pdfService.formatCurrency(new BigDecimal("1000000.00")));

        String words1 = pdfService.convertAmountToWords(new BigDecimal("60000.00"));
        assertTrue(words1.toLowerCase().contains("sixty thousand"), "Should contain 'Sixty Thousand'");

        String words2 = pdfService.convertAmountToWords(new BigDecimal("125000.00"));
        assertTrue(words2.toLowerCase().contains("one lakh"), "Should contain 'One Lakh'");

        String words3 = pdfService.convertAmountToWords(BigDecimal.ZERO);
        assertEquals("Rupees Zero Only", words3);
    }
}
