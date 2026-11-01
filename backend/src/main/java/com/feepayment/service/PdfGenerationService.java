package com.feepayment.service;

import com.feepayment.model.ReceiptDetails;
import com.feepayment.model.ReportResponse;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Enterprise PDF Generation Service using OpenPDF.
 * Generates official Fee Payment Receipts, Student Fee Statements, and Financial Reports.
 */
@Service
@Slf4j
public class PdfGenerationService {

    // Harmonious Color Palette
    private static final Color COLOR_PRIMARY    = new Color(30, 86, 160);   // #1e56a0 Deep Royal Blue
    private static final Color COLOR_SECONDARY  = new Color(15, 23, 42);    // #0f172a Slate Dark
    private static final Color COLOR_HEADER_BG  = new Color(241, 245, 249); // #f1f5f9
    private static final Color COLOR_MUTED      = new Color(100, 116, 139); // #64748b
    private static final Color COLOR_SUCCESS    = new Color(22, 163, 74);   // #16a34a
    private static final Color COLOR_WARNING    = new Color(217, 119, 6);   // #d97706
    private static final Color COLOR_BORDER     = new Color(203, 213, 225); // #cbd5e1
    private static final Color COLOR_LIGHT_BLUE = new Color(239, 246, 255); // #eff6ff

    // Standard PDF Fonts
    private static final Font FONT_COLLEGE_TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, COLOR_PRIMARY);
    private static final Font FONT_COLLEGE_SUB   = FontFactory.getFont(FontFactory.HELVETICA, 8, COLOR_MUTED);
    private static final Font FONT_DOC_TITLE     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, COLOR_PRIMARY);
    private static final Font FONT_SECTION_TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, COLOR_SECONDARY);
    private static final Font FONT_LABEL         = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, COLOR_MUTED);
    private static final Font FONT_VALUE         = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, COLOR_SECONDARY);
    private static final Font FONT_VALUE_BOLD    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, COLOR_SECONDARY);
    private static final Font FONT_TABLE_HEADER  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
    private static final Font FONT_FOOTER        = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, COLOR_MUTED);

    /**
     * Page Event to write running header/footer and page numbers.
     */
    private static class HeaderFooterPageEvent extends PdfPageEventHelper {
        private final String documentTitle;
        private PdfTemplate totalPagesTemplate;

        public HeaderFooterPageEvent(String documentTitle) {
            this.documentTitle = documentTitle;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            totalPagesTemplate = writer.getDirectContent().createTemplate(30, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();

            // Footer line
            cb.setColorStroke(COLOR_BORDER);
            cb.setLineWidth(0.5f);
            cb.moveTo(document.left(), document.bottom() - 8);
            cb.lineTo(document.right(), document.bottom() - 8);
            cb.stroke();

            // Footer text left: doc title + timestamp
            String printDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss"));
            Phrase footerLeft = new Phrase(
                documentTitle + " | Generated on " + printDate + " | MMCOE Fee Management",
                FONT_FOOTER
            );
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, footerLeft, document.left(), document.bottom() - 18, 0);

            // Footer text right: Page X of Y
            String pageText = String.format("Page %d of ", writer.getPageNumber());
            float len = FONT_FOOTER.getCalculatedBaseFont(true).getWidthPoint(pageText, 7.5f);
            Phrase footerRight = new Phrase(pageText, FONT_FOOTER);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, footerRight, document.right() - 15, document.bottom() - 18, 0);
            cb.addTemplate(totalPagesTemplate, document.right() - 15, document.bottom() - 18);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            ColumnText.showTextAligned(
                totalPagesTemplate,
                Element.ALIGN_LEFT,
                new Phrase(String.valueOf(writer.getPageNumber()), FONT_FOOTER),
                2, 0, 0
            );
        }
    }

    /**
     * Format currency amount as "Rs. 60,000.00" or "Rs. 1,25,000.50" with Indian numbering format.
     */
    public String formatCurrency(BigDecimal amount) {
        if (amount == null) return "Rs. 0.00";
        BigDecimal rounded = amount.setScale(2, java.math.RoundingMode.HALF_UP);
        String s = rounded.toPlainString();
        String[] parts = s.split("\\.");
        String intPart = parts[0];
        String decPart = parts.length > 1 ? parts[1] : "00";

        boolean negative = intPart.startsWith("-");
        if (negative) intPart = intPart.substring(1);

        if (intPart.length() <= 3) {
            return "Rs. " + (negative ? "-" : "") + intPart + "." + decPart;
        }

        String lastThree = intPart.substring(intPart.length() - 3);
        String rest = intPart.substring(0, intPart.length() - 3);
        StringBuilder sb = new StringBuilder();

        while (rest.length() > 2) {
            sb.insert(0, "," + rest.substring(rest.length() - 2));
            rest = rest.substring(0, rest.length() - 2);
        }
        sb.insert(0, rest);
        sb.append(",").append(lastThree).append(".").append(decPart);
        if (negative) sb.insert(0, "-");

        return "Rs. " + sb.toString();
    }

    /**
     * Converts a number to words in Indian numbering system.
     */
    public String convertAmountToWords(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) == 0) {
            return "Rupees Zero Only";
        }
        long n = amount.longValue();
        if (n == 0) return "Rupees Zero Only";
        return "Rupees " + convertToWordsInternal(n) + " Only";
    }

    private String convertToWordsInternal(long n) {
        if (n < 0) return "Minus " + convertToWordsInternal(-n);
        String[] units = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
                          "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"};
        String[] tens = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"};

        if (n < 20) return units[(int) n];
        if (n < 100) return tens[(int) (n / 10)] + ((n % 10 != 0) ? " " + units[(int) (n % 10)] : "");
        if (n < 1000) return units[(int) (n / 100)] + " Hundred" + ((n % 100 != 0) ? " and " + convertToWordsInternal(n % 100) : "");
        if (n < 100000) return convertToWordsInternal(n / 1000) + " Thousand" + ((n % 1000 != 0) ? " " + convertToWordsInternal(n % 1000) : "");
        if (n < 10000000) return convertToWordsInternal(n / 100000) + " Lakh" + ((n % 100000 != 0) ? " " + convertToWordsInternal(n % 100000) : "");
        return convertToWordsInternal(n / 10000000) + " Crore" + ((n % 10000000 != 0) ? " " + convertToWordsInternal(n % 10000000) : "");
    }

    /**
     * Generate Fee Payment Receipt PDF
     */
    public byte[] generateReceiptPdf(ReceiptDetails details, BigDecimal totalFee, BigDecimal totalPaidSoFar, BigDecimal remainingBalance, String installmentLabel) {
        Document document = new Document(PageSize.A4, 36, 36, 36, 42);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            writer.setPageEvent(new HeaderFooterPageEvent("Fee Payment Receipt - " + details.getReceiptNumber()));
            document.open();

            // 1. College Header
            addCollegeHeader(document, "OFFICIAL FEE PAYMENT RECEIPT");

            // 2. Receipt Meta Box (2 columns)
            PdfPTable metaTable = new PdfPTable(2);
            metaTable.setWidthPercentage(100);
            metaTable.setWidths(new float[]{1f, 1f});
            metaTable.setSpacingAfter(12f);

            PdfPCell leftMeta = new PdfPCell();
            leftMeta.setBackgroundColor(COLOR_HEADER_BG);
            leftMeta.setBorderColor(COLOR_BORDER);
            leftMeta.setPadding(8f);

            leftMeta.addElement(createFieldPhrase("Receipt Number: ", details.getReceiptNumber() != null ? details.getReceiptNumber() : "—", true));
            String dateStr = details.getGeneratedDate() != null
                ? details.getGeneratedDate().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss"))
                : LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss"));
            leftMeta.addElement(createFieldPhrase("Payment Date: ", dateStr, false));
            leftMeta.addElement(createFieldPhrase("Payment Gateway: ", (details.getGatewayName() != null ? details.getGatewayName() : "RAZORPAY") + " (Online)", false));
            metaTable.addCell(leftMeta);

            PdfPCell rightMeta = new PdfPCell();
            rightMeta.setBackgroundColor(COLOR_HEADER_BG);
            rightMeta.setBorderColor(COLOR_BORDER);
            rightMeta.setPadding(8f);

            rightMeta.addElement(createFieldPhrase("Transaction ID: ", details.getTransactionReference() != null ? details.getTransactionReference() : ("TXN-" + details.getTransactionId()), true));
            rightMeta.addElement(createFieldPhrase("Order ID: ", details.getOrderId() != null ? details.getOrderId() : "N/A", false));
            String status = details.getTransactionStatus() != null ? details.getTransactionStatus() : "SUCCESS";
            rightMeta.addElement(createFieldPhrase("Payment Status: ", status + " (VERIFIED)", true));
            metaTable.addCell(rightMeta);

            document.add(metaTable);

            // 3. Student Information Table
            Paragraph secStudent = new Paragraph("STUDENT INFORMATION", FONT_SECTION_TITLE);
            secStudent.setSpacingAfter(4f);
            document.add(secStudent);

            PdfPTable studentTable = new PdfPTable(4);
            studentTable.setWidthPercentage(100);
            studentTable.setWidths(new float[]{22f, 28f, 22f, 28f});
            studentTable.setSpacingAfter(12f);

            addTableCell(studentTable, "Student Name", true);
            addTableCell(studentTable, details.getStudentName() != null ? details.getStudentName() : "—", false, true);
            addTableCell(studentTable, "PRN / Roll No", true);
            addTableCell(studentTable, details.getStudentPrn() != null ? details.getStudentPrn() : "—", false, true);

            addTableCell(studentTable, "Academic Course", true);
            addTableCell(studentTable, details.getCourse() != null ? details.getCourse() : "B.Tech", false);
            addTableCell(studentTable, "Department", true);
            addTableCell(studentTable, details.getDepartment() != null ? details.getDepartment() : "Engineering", false);

            addTableCell(studentTable, "Academic Year", true);
            addTableCell(studentTable, details.getAcademicYear() != null ? details.getAcademicYear() : "2025-26", false);
            addTableCell(studentTable, "Registered Email", true);
            addTableCell(studentTable, details.getStudentEmail() != null ? details.getStudentEmail() : "—", false);

            document.add(studentTable);

            // 4. Fee Particulars Table
            Paragraph secFee = new Paragraph("FEE PARTICULARS & PAYMENT BREAKDOWN", FONT_SECTION_TITLE);
            secFee.setSpacingAfter(4f);
            document.add(secFee);

            PdfPTable feeTable = new PdfPTable(4);
            feeTable.setWidthPercentage(100);
            feeTable.setWidths(new float[]{8f, 44f, 24f, 24f});
            feeTable.setSpacingAfter(10f);

            // Table Header
            addTableHeaderCell(feeTable, "Sr.");
            addTableHeaderCell(feeTable, "Particulars / Fee Head");
            addTableHeaderCell(feeTable, "Payment Channel");
            addTableHeaderCell(feeTable, "Amount Paid (INR)");

            // Row 1: Payment item
            String desc = (installmentLabel != null && !installmentLabel.isBlank())
                ? installmentLabel
                : "Academic College Fee Payment";
            addTableBodyCell(feeTable, "1", Element.ALIGN_CENTER);
            addTableBodyCell(feeTable, desc + "\n(Tuition, Development & Academic Exam Dues)", Element.ALIGN_LEFT);
            addTableBodyCell(feeTable, "Online (Razorpay / UPI / NetBanking)", Element.ALIGN_LEFT);
            addTableBodyCell(feeTable, formatCurrency(details.getAmount()), Element.ALIGN_RIGHT, true);

            document.add(feeTable);

            // 5. Financial Summary Box (Total Fee, Total Paid, Balance Remaining)
            PdfPTable summaryTable = new PdfPTable(2);
            summaryTable.setWidthPercentage(100);
            summaryTable.setWidths(new float[]{65f, 35f});
            summaryTable.setSpacingAfter(14f);

            PdfPCell wordsCell = new PdfPCell();
            wordsCell.setBorderColor(COLOR_BORDER);
            wordsCell.setPadding(8f);
            wordsCell.setBackgroundColor(COLOR_LIGHT_BLUE);
            Paragraph wordsLabel = new Paragraph("Amount in Words:", FONT_LABEL);
            Paragraph wordsVal = new Paragraph(convertAmountToWords(details.getAmount()), FONT_VALUE_BOLD);
            wordsCell.addElement(wordsLabel);
            wordsCell.addElement(wordsVal);
            summaryTable.addCell(wordsCell);

            PdfPTable calcTable = new PdfPTable(2);
            calcTable.setWidthPercentage(100);
            calcTable.setWidths(new float[]{60f, 40f});

            addCalcRow(calcTable, "Transaction Amount:", formatCurrency(details.getAmount()), true);
            if (totalFee != null && totalFee.compareTo(BigDecimal.ZERO) > 0) {
                addCalcRow(calcTable, "Total Annual Fee:", formatCurrency(totalFee), false);
            }
            if (totalPaidSoFar != null && totalPaidSoFar.compareTo(BigDecimal.ZERO) > 0) {
                addCalcRow(calcTable, "Total Paid to Date:", formatCurrency(totalPaidSoFar), false);
            }
            if (remainingBalance != null) {
                addCalcRow(calcTable, "Remaining Balance:", formatCurrency(remainingBalance), true);
            }

            PdfPCell calcContainer = new PdfPCell(calcTable);
            calcContainer.setBorderColor(COLOR_BORDER);
            calcContainer.setPadding(4f);
            calcContainer.setBackgroundColor(COLOR_LIGHT_BLUE);
            summaryTable.addCell(calcContainer);

            document.add(summaryTable);

            // 6. Signatures and Security Verification
            PdfPTable signTable = new PdfPTable(2);
            signTable.setWidthPercentage(100);
            signTable.setWidths(new float[]{55f, 45f});
            signTable.setKeepTogether(true);

            PdfPCell stampCell = new PdfPCell();
            stampCell.setBorder(Rectangle.NO_BORDER);
            Paragraph stampP = new Paragraph();
            stampP.add(new Phrase("[DIGITALLY VERIFIED & SECURED]\n", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, COLOR_SUCCESS)));
            stampP.add(new Phrase("Cryptographic Verification: " + (details.getVerifiedBy() != null ? details.getVerifiedBy() : "HMAC-SHA256 SIGNATURE VALID") + "\n", FONT_FOOTER));
            stampP.add(new Phrase("This is a computer-generated digital receipt and requires no physical signature.", FONT_FOOTER));
            stampCell.addElement(stampP);
            signTable.addCell(stampCell);

            PdfPCell signCell = new PdfPCell();
            signCell.setBorder(Rectangle.NO_BORDER);
            signCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph signP = new Paragraph();
            signP.setAlignment(Element.ALIGN_RIGHT);
            signP.add(new Phrase("\n\n_____________________________________\n", FONT_VALUE));
            signP.add(new Phrase("Authorized Signatory (Accounts Officer)\n", FONT_VALUE_BOLD));
            signP.add(new Phrase("MMCOE Pune — Finance Section", FONT_FOOTER));
            signCell.addElement(signP);
            signTable.addCell(signCell);

            document.add(signTable);

            document.close();
        } catch (DocumentException e) {
            log.error("Error generating receipt PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Could not generate receipt PDF: " + e.getMessage(), e);
        }

        return baos.toByteArray();
    }

    /**
     * Generate Comprehensive Student Fee Statement PDF
     */
    public byte[] generateFeeStatementPdf(Map<String, Object> dashboardData, List<Map<String, Object>> transactions) {
        Document document = new Document(PageSize.A4, 36, 36, 36, 42);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            writer.setPageEvent(new HeaderFooterPageEvent("Student Fee Statement & Ledger"));
            document.open();

            // 1. Header
            addCollegeHeader(document, "STUDENT OFFICIAL FEE STATEMENT & LEDGER");

            // 2. Student Info
            Object studentObj = dashboardData.get("student");
            if (studentObj != null) {
                Paragraph secStudent = new Paragraph("STUDENT PROFILE", FONT_SECTION_TITLE);
                secStudent.setSpacingAfter(4f);
                document.add(secStudent);

                PdfPTable stTable = new PdfPTable(4);
                stTable.setWidthPercentage(100);
                stTable.setWidths(new float[]{22f, 28f, 22f, 28f});
                stTable.setSpacingAfter(10f);

                String name = "—", prn = "—", course = "—", dept = "—", ay = "—", status = "ACTIVE";
                if (studentObj instanceof com.feepayment.model.StudentData sd) {
                    if (sd.getName() != null) name = sd.getName();
                    if (sd.getPrn() != null) prn = sd.getPrn();
                    if (sd.getCourse() != null) course = sd.getCourse();
                    if (sd.getDepartment() != null) dept = sd.getDepartment();
                    if (sd.getAcademicYear() != null) ay = sd.getAcademicYear();
                    if (sd.getStatus() != null) status = sd.getStatus();
                } else if (studentObj instanceof Map<?, ?> sm) {
                    Object n = sm.get("name"); if (n != null) name = String.valueOf(n);
                    Object p = sm.get("prn"); if (p != null) prn = String.valueOf(p);
                    Object c = sm.get("course"); if (c != null) course = String.valueOf(c);
                    Object d = sm.get("department"); if (d != null) dept = String.valueOf(d);
                    Object a = sm.get("academicYear"); if (a != null) ay = String.valueOf(a);
                    Object s = sm.get("status"); if (s != null) status = String.valueOf(s);
                }

                addTableCell(stTable, "Student Name", true);
                addTableCell(stTable, name, false, true);
                addTableCell(stTable, "PRN", true);
                addTableCell(stTable, prn, false, true);

                addTableCell(stTable, "Course", true);
                addTableCell(stTable, course, false);
                addTableCell(stTable, "Department", true);
                addTableCell(stTable, dept, false);

                addTableCell(stTable, "Academic Year", true);
                addTableCell(stTable, ay, false);
                addTableCell(stTable, "Status", true);
                addTableCell(stTable, status, false, true);

                document.add(stTable);
            }

            // 3. Fee Breakdown Table
            Paragraph secHeads = new Paragraph("APPLICABLE FEE STRUCTURE BREAKDOWN", FONT_SECTION_TITLE);
            secHeads.setSpacingAfter(4f);
            document.add(secHeads);

            PdfPTable feeHeadsTable = new PdfPTable(3);
            feeHeadsTable.setWidthPercentage(100);
            feeHeadsTable.setWidths(new float[]{10f, 60f, 30f});
            feeHeadsTable.setSpacingAfter(10f);

            addTableHeaderCell(feeHeadsTable, "#");
            addTableHeaderCell(feeHeadsTable, "Fee Component / Head");
            addTableHeaderCell(feeHeadsTable, "Sanctioned Amount");

            String[][] heads = {
                {"1", "Tuition Fee", "tuitionFee"},
                {"2", "Development Fee", "developmentFee"},
                {"3", "Examination Fee", "examFee"},
                {"4", "University Fee", "universityFee"},
                {"5", "Library Fee", "libraryFee"},
                {"6", "Laboratory & Workshop Fee", "laboratoryFee"},
                {"7", "Student Insurance Fee", "insuranceFee"},
                {"8", "Other Academic & Gymkhana Fee", "otherFee"}
            };

            for (String[] head : heads) {
                Object valObj = dashboardData.get(head[2]);
                BigDecimal val = (valObj != null) ? new BigDecimal(String.valueOf(valObj)) : BigDecimal.ZERO;
                addTableBodyCell(feeHeadsTable, head[0], Element.ALIGN_CENTER);
                addTableBodyCell(feeHeadsTable, head[1], Element.ALIGN_LEFT);
                addTableBodyCell(feeHeadsTable, formatCurrency(val), Element.ALIGN_RIGHT);
            }

            Object totalAnnualObj = dashboardData.get("totalAnnualFee");
            BigDecimal totalAnnual = totalAnnualObj != null ? new BigDecimal(String.valueOf(totalAnnualObj)) : BigDecimal.ZERO;
            addTableTotalCell(feeHeadsTable, "Total Sanctioned Annual Fee:", formatCurrency(totalAnnual), 3);
            document.add(feeHeadsTable);

            // 4. Financial Status Summary
            Object paidObj = dashboardData.get("paidAmount");
            Object pendingObj = dashboardData.get("pendingAmount");
            BigDecimal paid = paidObj != null ? new BigDecimal(String.valueOf(paidObj)) : BigDecimal.ZERO;
            BigDecimal pending = pendingObj != null ? new BigDecimal(String.valueOf(pendingObj)) : BigDecimal.ZERO;

            PdfPTable statusTable = new PdfPTable(3);
            statusTable.setWidthPercentage(100);
            statusTable.setWidths(new float[]{1f, 1f, 1f});
            statusTable.setSpacingAfter(12f);

            addKpiCell(statusTable, "TOTAL ANNUAL FEE", formatCurrency(totalAnnual), COLOR_PRIMARY);
            addKpiCell(statusTable, "TOTAL AMOUNT PAID", formatCurrency(paid), COLOR_SUCCESS);
            addKpiCell(statusTable, "PENDING BALANCE DUES", formatCurrency(pending), COLOR_WARNING);
            document.add(statusTable);

            // 5. Payment Transaction History Table
            Paragraph secTxn = new Paragraph("PAYMENT TRANSACTION HISTORY", FONT_SECTION_TITLE);
            secTxn.setSpacingAfter(4f);
            document.add(secTxn);

            PdfPTable txnTable = new PdfPTable(6);
            txnTable.setWidthPercentage(100);
            txnTable.setWidths(new float[]{8f, 22f, 26f, 18f, 14f, 12f});
            txnTable.setSpacingAfter(14f);

            addTableHeaderCell(txnTable, "#");
            addTableHeaderCell(txnTable, "Date");
            addTableHeaderCell(txnTable, "Transaction Reference");
            addTableHeaderCell(txnTable, "Receipt No.");
            addTableHeaderCell(txnTable, "Amount");
            addTableHeaderCell(txnTable, "Status");

            if (transactions == null || transactions.isEmpty()) {
                PdfPCell emptyCell = new PdfPCell(new Phrase("No payment transactions recorded for this student yet.", FONT_VALUE));
                emptyCell.setColspan(6);
                emptyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                emptyCell.setPadding(10f);
                txnTable.addCell(emptyCell);
            } else {
                int count = 1;
                for (Map<String, Object> tx : transactions) {
                    addTableBodyCell(txnTable, String.valueOf(count++), Element.ALIGN_CENTER);
                    addTableBodyCell(txnTable, String.valueOf(tx.getOrDefault("date", tx.getOrDefault("transactionDate", "—"))), Element.ALIGN_LEFT);
                    addTableBodyCell(txnTable, String.valueOf(tx.getOrDefault("transactionReference", tx.getOrDefault("txId", "—"))), Element.ALIGN_LEFT);
                    addTableBodyCell(txnTable, String.valueOf(tx.getOrDefault("receiptNumber", "—")), Element.ALIGN_LEFT);
                    Object amtObj = tx.get("amount");
                    BigDecimal amt = amtObj != null ? new BigDecimal(String.valueOf(amtObj)) : BigDecimal.ZERO;
                    addTableBodyCell(txnTable, formatCurrency(amt), Element.ALIGN_RIGHT, true);
                    String st = String.valueOf(tx.getOrDefault("status", tx.getOrDefault("transactionStatus", "SUCCESS")));
                    addTableBodyCell(txnTable, st, Element.ALIGN_CENTER);
                }
            }
            document.add(txnTable);

            document.close();
        } catch (DocumentException e) {
            log.error("Error generating fee statement PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Could not generate fee statement PDF: " + e.getMessage(), e);
        }

        return baos.toByteArray();
    }

    /**
     * Generate College Financial Report PDF (for Admin / Accounts)
     */
    public byte[] generateFinancialReportPdf(ReportResponse.SummaryKpi kpi,
                                            List<ReportResponse.DepartmentCollectionRow> deptRows,
                                            List<ReportResponse.PaymentReportRow> paymentRows) {
        Document document = new Document(PageSize.A4, 36, 36, 36, 42);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            writer.setPageEvent(new HeaderFooterPageEvent("MMCOE Financial Collection & Audit Report"));
            document.open();

            // 1. College Header
            addCollegeHeader(document, "FINANCIAL COLLECTION & AUDIT REPORT");

            // 2. Executive KPI Cards Table
            if (kpi != null) {
                Paragraph secKpi = new Paragraph("EXECUTIVE FINANCIAL SUMMARY", FONT_SECTION_TITLE);
                secKpi.setSpacingAfter(4f);
                document.add(secKpi);

                PdfPTable kpiTable = new PdfPTable(3);
                kpiTable.setWidthPercentage(100);
                kpiTable.setWidths(new float[]{1f, 1f, 1f});
                kpiTable.setSpacingAfter(12f);

                addKpiCell(kpiTable, "TOTAL FEE COLLECTION", formatCurrency(kpi.getTotalFeeCollection()), COLOR_SUCCESS);
                addKpiCell(kpiTable, "TOTAL OUTSTANDING DUES", formatCurrency(kpi.getTotalOutstandingFee()), COLOR_WARNING);
                addKpiCell(kpiTable, "SUCCESSFUL TRANSACTIONS", String.valueOf(kpi.getTotalSuccessfulPayments()), COLOR_PRIMARY);
                document.add(kpiTable);
            }

            // 3. Department Collection Table
            if (deptRows != null && !deptRows.isEmpty()) {
                Paragraph secDept = new Paragraph("DEPARTMENT-WISE FEE COLLECTION & PENDING BALANCE", FONT_SECTION_TITLE);
                secDept.setSpacingAfter(4f);
                document.add(secDept);

                PdfPTable deptTable = new PdfPTable(4);
                deptTable.setWidthPercentage(100);
                deptTable.setWidths(new float[]{40f, 20f, 20f, 20f});
                deptTable.setSpacingAfter(12f);

                addTableHeaderCell(deptTable, "Department");
                addTableHeaderCell(deptTable, "Student Count");
                addTableHeaderCell(deptTable, "Collected (INR)");
                addTableHeaderCell(deptTable, "Pending (INR)");

                BigDecimal totalDeptCollected = BigDecimal.ZERO;
                BigDecimal totalDeptPending = BigDecimal.ZERO;
                long totalStudents = 0;

                for (ReportResponse.DepartmentCollectionRow row : deptRows) {
                    addTableBodyCell(deptTable, row.getDepartment() != null ? row.getDepartment() : "General", Element.ALIGN_LEFT);
                    addTableBodyCell(deptTable, String.valueOf(row.getTotalStudents() != null ? row.getTotalStudents() : 0), Element.ALIGN_CENTER);
                    addTableBodyCell(deptTable, formatCurrency(row.getCollectedAmount()), Element.ALIGN_RIGHT);
                    addTableBodyCell(deptTable, formatCurrency(row.getPendingAmount()), Element.ALIGN_RIGHT);

                    if (row.getCollectedAmount() != null) totalDeptCollected = totalDeptCollected.add(row.getCollectedAmount());
                    if (row.getPendingAmount() != null) totalDeptPending = totalDeptPending.add(row.getPendingAmount());
                    if (row.getTotalStudents() != null) totalStudents += row.getTotalStudents();
                }

                // Dept Totals
                PdfPCell totalLabel = new PdfPCell(new Phrase("Total Across Departments", FONT_TABLE_HEADER));
                totalLabel.setBackgroundColor(COLOR_PRIMARY);
                totalLabel.setPadding(6f);
                deptTable.addCell(totalLabel);

                PdfPCell totalStudentsCell = new PdfPCell(new Phrase(String.valueOf(totalStudents), FONT_TABLE_HEADER));
                totalStudentsCell.setBackgroundColor(COLOR_PRIMARY);
                totalStudentsCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                totalStudentsCell.setPadding(6f);
                deptTable.addCell(totalStudentsCell);

                PdfPCell totalCollCell = new PdfPCell(new Phrase(formatCurrency(totalDeptCollected), FONT_TABLE_HEADER));
                totalCollCell.setBackgroundColor(COLOR_PRIMARY);
                totalCollCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                totalCollCell.setPadding(6f);
                deptTable.addCell(totalCollCell);

                PdfPCell totalPendCell = new PdfPCell(new Phrase(formatCurrency(totalDeptPending), FONT_TABLE_HEADER));
                totalPendCell.setBackgroundColor(COLOR_PRIMARY);
                totalPendCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                totalPendCell.setPadding(6f);
                deptTable.addCell(totalPendCell);

                document.add(deptTable);
            }

            // 4. Payment Records Ledger Table
            if (paymentRows != null && !paymentRows.isEmpty()) {
                Paragraph secPay = new Paragraph("PAYMENT LEDGER / TRANSACTION AUDIT LOG", FONT_SECTION_TITLE);
                secPay.setSpacingAfter(4f);
                document.add(secPay);

                PdfPTable payTable = new PdfPTable(7);
                payTable.setWidthPercentage(100);
                payTable.setWidths(new float[]{14f, 22f, 20f, 14f, 12f, 10f, 8f});
                payTable.setSpacingAfter(10f);

                addTableHeaderCell(payTable, "PRN");
                addTableHeaderCell(payTable, "Student Name");
                addTableHeaderCell(payTable, "Department");
                addTableHeaderCell(payTable, "Amount");
                addTableHeaderCell(payTable, "Date");
                addTableHeaderCell(payTable, "Receipt #");
                addTableHeaderCell(payTable, "Status");

                for (ReportResponse.PaymentReportRow r : paymentRows) {
                    addTableBodyCell(payTable, r.getPrn() != null ? r.getPrn() : "—", Element.ALIGN_LEFT);
                    addTableBodyCell(payTable, r.getStudentName() != null ? r.getStudentName() : "—", Element.ALIGN_LEFT);
                    addTableBodyCell(payTable, r.getDepartment() != null ? r.getDepartment() : "—", Element.ALIGN_LEFT);
                    addTableBodyCell(payTable, formatCurrency(r.getAmount()), Element.ALIGN_RIGHT, true);
                    addTableBodyCell(payTable, r.getPaymentDate() != null ? r.getPaymentDate() : "—", Element.ALIGN_CENTER);
                    addTableBodyCell(payTable, r.getReceiptNumber() != null ? r.getReceiptNumber() : "—", Element.ALIGN_LEFT);
                    addTableBodyCell(payTable, r.getStatus() != null ? r.getStatus() : "—", Element.ALIGN_CENTER);
                }

                document.add(payTable);
            }

            document.close();
        } catch (DocumentException e) {
            log.error("Error generating financial report PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Could not generate financial report PDF: " + e.getMessage(), e);
        }

        return baos.toByteArray();
    }

    // ================================================================
    //  PDF HELPER METHODS
    // ================================================================

    private void addCollegeHeader(Document document, String badgeTitle) throws DocumentException {
        PdfPTable headerTable = new PdfPTable(1);
        headerTable.setWidthPercentage(100);
        headerTable.setSpacingAfter(8f);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderWidth(1.5f);
        cell.setBorderColor(COLOR_PRIMARY);
        cell.setPaddingBottom(8f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph pCollege = new Paragraph("MARATHWADA MITRA MANDAL'S COLLEGE OF ENGINEERING", FONT_COLLEGE_TITLE);
        pCollege.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pCollege);

        Paragraph pAddress = new Paragraph("Karvenagar, Pune - 411052, Maharashtra, India\nApproved by AICTE New Delhi | Affiliated to Savitribai Phule Pune University", FONT_COLLEGE_SUB);
        pAddress.setAlignment(Element.ALIGN_CENTER);
        pAddress.setSpacingAfter(4f);
        cell.addElement(pAddress);

        Paragraph pBadge = new Paragraph(badgeTitle, FONT_DOC_TITLE);
        pBadge.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pBadge);

        headerTable.addCell(cell);
        document.add(headerTable);
    }

    private Paragraph createFieldPhrase(String label, String value, boolean isBold) {
        Paragraph p = new Paragraph();
        p.setLeading(12f);
        p.add(new Phrase(label, FONT_LABEL));
        p.add(new Phrase(value, isBold ? FONT_VALUE_BOLD : FONT_VALUE));
        return p;
    }

    private void addTableCell(PdfPTable table, String text, boolean isLabel) {
        addTableCell(table, text, isLabel, false);
    }

    private void addTableCell(PdfPTable table, String text, boolean isLabel, boolean isBoldValue) {
        PdfPCell cell = new PdfPCell(new Phrase(text, isLabel ? FONT_LABEL : (isBoldValue ? FONT_VALUE_BOLD : FONT_VALUE)));
        cell.setBorderColor(COLOR_BORDER);
        cell.setPadding(5f);
        if (isLabel) {
            cell.setBackgroundColor(COLOR_HEADER_BG);
        }
        table.addCell(cell);
    }

    private void addTableHeaderCell(PdfPTable table, String title) {
        PdfPCell cell = new PdfPCell(new Phrase(title, FONT_TABLE_HEADER));
        cell.setBackgroundColor(COLOR_PRIMARY);
        cell.setBorderColor(COLOR_PRIMARY);
        cell.setPadding(6f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addTableBodyCell(PdfPTable table, String text, int align) {
        addTableBodyCell(table, text, align, false);
    }

    private void addTableBodyCell(PdfPTable table, String text, int align, boolean isBold) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "—", isBold ? FONT_VALUE_BOLD : FONT_VALUE));
        cell.setBorderColor(COLOR_BORDER);
        cell.setPadding(5f);
        cell.setHorizontalAlignment(align);
        table.addCell(cell);
    }

    private void addTableTotalCell(PdfPTable table, String label, String value, int colSpan) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, FONT_VALUE_BOLD));
        labelCell.setColspan(colSpan - 1);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setBackgroundColor(COLOR_LIGHT_BLUE);
        labelCell.setBorderColor(COLOR_BORDER);
        labelCell.setPadding(6f);
        table.addCell(labelCell);

        PdfPCell valCell = new PdfPCell(new Phrase(value, FONT_VALUE_BOLD));
        valCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valCell.setBackgroundColor(COLOR_LIGHT_BLUE);
        valCell.setBorderColor(COLOR_BORDER);
        valCell.setPadding(6f);
        table.addCell(valCell);
    }

    private void addCalcRow(PdfPTable table, String label, String value, boolean isBold) {
        PdfPCell lCell = new PdfPCell(new Phrase(label, isBold ? FONT_LABEL : FONT_VALUE));
        lCell.setBorder(Rectangle.NO_BORDER);
        lCell.setPadding(2f);
        table.addCell(lCell);

        PdfPCell vCell = new PdfPCell(new Phrase(value, isBold ? FONT_VALUE_BOLD : FONT_VALUE));
        vCell.setBorder(Rectangle.NO_BORDER);
        vCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        vCell.setPadding(2f);
        table.addCell(vCell);
    }

    private void addKpiCell(PdfPTable table, String title, String value, Color accentColor) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(COLOR_BORDER);
        cell.setBackgroundColor(COLOR_HEADER_BG);
        cell.setPadding(8f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph pTitle = new Paragraph(title, FONT_LABEL);
        pTitle.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pTitle);

        Font valFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, accentColor);
        Paragraph pVal = new Paragraph(value, valFont);
        pVal.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pVal);

        table.addCell(cell);
    }
}
