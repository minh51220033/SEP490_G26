package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class FinancialTxBankSnapshotVO {

    // Bank / VietQR / Payment metadata
    private Long bankAccountId;
    private String bankBin;
    private String bankName;
    private String bankAccountNumber;
    private String bankAccountHolder;
    private String expectedTransferContent;
    private String transactionRef;
    private String idempotencyKey;
    private String signatureUrl;
    private String notes;

    // Refund metadata
    private String reason;
    private Boolean reduceInvoiceTotal;

    // Operating expense metadata
    private String expenseCategory;
    private LocalDate expenseDate;
    private String recipientName;
    private String expenseSourceType; // MANUAL, PAYROLL, SALARY_ADVANCE
    private Long payrollPeriodId;
    private String payrollMonth;
    private Long salaryAdvanceTxId;
    private String description;
    private String cancelledReason;
    private Long cancelledByUserId;
    private LocalDateTime cancelledAt;

    // Supplier payment metadata
    private Long receiptMovementId;
    private String receiptCode;
    private LocalDate paymentDate;
    private String referenceNo;

    // Salary advance metadata
    private LocalDateTime paidAt;
    private BigDecimal allocatedAmount;
    private BigDecimal remainingAmount;
    private LocalDateTime approvedAt;

    // Owner distribution metadata
    private Boolean companyWide;
    private Integer month;
    private Integer year;
    private BigDecimal distributableAmount;
    private BigDecimal retainedAmount;
    private BigDecimal totalDistributedAmount;
    private String basisNotes;
    private Long submittedByStaffId;
    private String submittedByStaffName;
    private LocalDateTime submittedAt;
    private Long approvedByStaffId;
    private String approvedByStaffName;
    private String rejectionReason;
    private Long paidByStaffId;
    private String paidByStaffName;
    private String paymentReference;
}
