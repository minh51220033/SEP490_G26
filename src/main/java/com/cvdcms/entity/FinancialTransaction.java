package com.cvdcms.entity;

import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.FinancialTxAllocationVO;
import com.cvdcms.entity.vo.FinancialTxBankSnapshotVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "financial_transactions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_fin_tx_code", columnNames = "tx_code")
        },
        indexes = {
                @Index(name = "idx_fin_tx_branch_time", columnList = "branch_id, direction, transacted_at"),
                @Index(name = "idx_fin_tx_invoice", columnList = "invoice_id"),
                @Index(name = "idx_fin_tx_patient", columnList = "patient_id"),
                @Index(name = "idx_fin_tx_supplier", columnList = "supplier_id"),
                @Index(name = "idx_fin_tx_payroll", columnList = "payroll_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class FinancialTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tx_id")
    private Long txId;

    @Column(name = "tx_code", nullable = false, length = 40, unique = true)
    private String txCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10)
    private FinancialDirection direction = FinancialDirection.IN;

    @Enumerated(EnumType.STRING)
    @Column(name = "tx_category", nullable = false, length = 30)
    private FinancialTxCategory txCategory = FinancialTxCategory.PATIENT_PAYMENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private FinancialPaymentMethod txPaymentMethod = FinancialPaymentMethod.CASH;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id")
    private StaffProfile staff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payroll_id")
    private Payroll payroll;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_snapshot_json", columnDefinition = "json")
    private FinancialTxBankSnapshotVO bankSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allocations_json", columnDefinition = "json")
    private List<FinancialTxAllocationVO> allocations = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private FinancialTxStatus status = FinancialTxStatus.COMPLETED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedByUser;

    @Column(name = "transacted_at", nullable = false)
    private LocalDateTime transactedAt;

    @Transient
    private StaffProfile submittedByStaffTransient;

    @Transient
    private StaffProfile approvedByStaffTransient;

    @Transient
    private StaffProfile paidByStaffTransient;

    @Transient
    private User cancelledByTransient;

    @PrePersist
    public void prePersist() {
        if (this.transactedAt == null) {
            this.transactedAt = LocalDateTime.now();
        }
        if (this.txCode == null || this.txCode.isBlank()) {
            String prefix = switch (this.txCategory != null ? this.txCategory : FinancialTxCategory.PATIENT_PAYMENT) {
                case PATIENT_PAYMENT -> "TT";
                case PATIENT_DEPOSIT -> "TU";
                case PATIENT_REFUND -> "HT";
                case OPERATING_EXPENSE, PAYROLL_PAYOUT -> "CP";
                case SUPPLIER_PAYMENT -> "PC";
                case SALARY_ADVANCE -> "TU";
                case OWNER_DISTRIBUTION -> "PP";
            };
            this.txCode = prefix + System.currentTimeMillis();
        }
        if (this.status == null) {
            this.status = FinancialTxStatus.COMPLETED;
        }
        if (this.allocations == null) {
            this.allocations = new ArrayList<>();
        }
    }

    @Transient
    public FinancialTxBankSnapshotVO getBankSnapshotSafe() {
        if (this.bankSnapshot == null) {
            this.bankSnapshot = new FinancialTxBankSnapshotVO();
        }
        return this.bankSnapshot;
    }

    @Transient
    public List<FinancialTxAllocationVO> getAllocationsSafe() {
        if (this.allocations == null) {
            this.allocations = new ArrayList<>();
        }
        return this.allocations;
    }

    // ==================== Payment compatibility helpers ====================

    @Transient
    public Long getPaymentId() {
        return txId;
    }

    public void setPaymentId(Long id) {
        this.txId = id;
    }

    @Transient
    public String getPaymentCode() {
        return txCode;
    }

    public void setPaymentCode(String code) {
        this.txCode = code;
    }

    @Transient
    public PaymentType getPaymentType() {
        return txCategory == FinancialTxCategory.PATIENT_DEPOSIT ? PaymentType.ADVANCE_DEPOSIT : PaymentType.PAYMENT;
    }

    public void setPaymentType(PaymentType pt) {
        this.txCategory = (pt == PaymentType.ADVANCE_DEPOSIT)
                ? FinancialTxCategory.PATIENT_DEPOSIT
                : FinancialTxCategory.PATIENT_PAYMENT;
        this.direction = FinancialDirection.IN;
    }

    @Transient
    public PaymentMethod getPaymentMethod() {
        return txPaymentMethod != null ? txPaymentMethod.toPaymentMethod() : PaymentMethod.CASH;
    }

    public void setPaymentMethod(PaymentMethod pm) {
        this.txPaymentMethod = FinancialPaymentMethod.fromPaymentMethod(pm);
    }

    public void setPaymentMethod(RefundMethod rm) {
        this.txPaymentMethod = FinancialPaymentMethod.fromRefundMethod(rm);
    }

    @Transient
    public StaffProfile getCashier() {
        return staff;
    }

    public void setCashier(StaffProfile cashier) {
        this.staff = cashier;
    }

    @Transient
    public LocalDateTime getPaidAt() {
        if (txCategory == FinancialTxCategory.SALARY_ADVANCE || txCategory == FinancialTxCategory.OWNER_DISTRIBUTION) {
            return bankSnapshot != null ? bankSnapshot.getPaidAt() : null;
        }
        return transactedAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        if (txCategory == FinancialTxCategory.SALARY_ADVANCE || txCategory == FinancialTxCategory.OWNER_DISTRIBUTION) {
            getBankSnapshotSafe().setPaidAt(paidAt);
        }
        if (paidAt != null) {
            this.transactedAt = paidAt;
        }
    }

    @Transient
    public Long getBankAccountId() {
        return bankSnapshot != null ? bankSnapshot.getBankAccountId() : null;
    }

    public void setBankAccountId(Long id) {
        getBankSnapshotSafe().setBankAccountId(id);
    }

    @Transient
    public String getBankBin() {
        return bankSnapshot != null ? bankSnapshot.getBankBin() : null;
    }

    public void setBankBin(String bin) {
        getBankSnapshotSafe().setBankBin(bin);
    }

    @Transient
    public String getBankName() {
        return bankSnapshot != null ? bankSnapshot.getBankName() : null;
    }

    public void setBankName(String name) {
        getBankSnapshotSafe().setBankName(name);
    }

    @Transient
    public String getBankAccountNumber() {
        return bankSnapshot != null ? bankSnapshot.getBankAccountNumber() : null;
    }

    public void setBankAccountNumber(String num) {
        getBankSnapshotSafe().setBankAccountNumber(num);
    }

    @Transient
    public String getBankAccountHolder() {
        return bankSnapshot != null ? bankSnapshot.getBankAccountHolder() : null;
    }

    public void setBankAccountHolder(String holder) {
        getBankSnapshotSafe().setBankAccountHolder(holder);
    }

    @Transient
    public String getExpectedTransferContent() {
        return bankSnapshot != null ? bankSnapshot.getExpectedTransferContent() : null;
    }

    public void setExpectedTransferContent(String content) {
        getBankSnapshotSafe().setExpectedTransferContent(content);
    }

    @Transient
    public String getTransactionRef() {
        return bankSnapshot != null ? bankSnapshot.getTransactionRef() : null;
    }

    public void setTransactionRef(String ref) {
        getBankSnapshotSafe().setTransactionRef(ref);
    }

    @Transient
    public String getIdempotencyKey() {
        return bankSnapshot != null ? bankSnapshot.getIdempotencyKey() : null;
    }

    public void setIdempotencyKey(String key) {
        getBankSnapshotSafe().setIdempotencyKey(key);
    }

    @Transient
    public String getNotes() {
        return bankSnapshot != null ? bankSnapshot.getNotes() : null;
    }

    public void setNotes(String notes) {
        getBankSnapshotSafe().setNotes(notes);
    }

    @Transient
    public String getSignatureUrl() {
        return bankSnapshot != null ? bankSnapshot.getSignatureUrl() : null;
    }

    public void setSignatureUrl(String signatureUrl) {
        getBankSnapshotSafe().setSignatureUrl(signatureUrl);
    }

    // ==================== Refund compatibility helpers ====================

    @Transient
    public Long getRefundId() {
        return txId;
    }

    public void setRefundId(Long id) {
        this.txId = id;
    }

    @Transient
    public String getRefundCode() {
        return txCode;
    }

    public void setRefundCode(String code) {
        this.txCode = code;
    }

    @Transient
    public RefundMethod getRefundMethod() {
        return txPaymentMethod != null ? txPaymentMethod.toRefundMethod() : RefundMethod.CASH;
    }

    public void setRefundMethod(RefundMethod rm) {
        this.txPaymentMethod = FinancialPaymentMethod.fromRefundMethod(rm);
    }

    @Transient
    public String getReason() {
        return bankSnapshot != null ? bankSnapshot.getReason() : null;
    }

    public void setReason(String reason) {
        getBankSnapshotSafe().setReason(reason);
    }

    @Transient
    public Boolean getReduceInvoiceTotal() {
        return bankSnapshot != null && Boolean.TRUE.equals(bankSnapshot.getReduceInvoiceTotal());
    }

    public void setReduceInvoiceTotal(Boolean reduce) {
        getBankSnapshotSafe().setReduceInvoiceTotal(Boolean.TRUE.equals(reduce));
    }

    @Transient
    public StaffProfile getRefundedBy() {
        return staff;
    }

    public void setRefundedBy(StaffProfile staff) {
        this.staff = staff;
    }

    @Transient
    public LocalDateTime getRefundedAt() {
        return transactedAt;
    }

    public void setRefundedAt(LocalDateTime dt) {
        this.transactedAt = dt;
    }

    // ==================== OperatingExpense compatibility helpers ====================

    @Transient
    public Long getExpenseId() {
        return txId;
    }

    public void setExpenseId(Long id) {
        this.txId = id;
    }

    @Transient
    public String getExpenseCode() {
        return txCode;
    }

    public void setExpenseCode(String code) {
        this.txCode = code;
    }

    @Transient
    public String getCategory() {
        return bankSnapshot != null ? bankSnapshot.getExpenseCategory() : null;
    }

    public void setCategory(String category) {
        getBankSnapshotSafe().setExpenseCategory(category);
    }

    @Transient
    public LocalDate getExpenseDate() {
        if (bankSnapshot != null && bankSnapshot.getExpenseDate() != null) {
            return bankSnapshot.getExpenseDate();
        }
        return transactedAt != null ? transactedAt.toLocalDate() : null;
    }

    public void setExpenseDate(LocalDate d) {
        getBankSnapshotSafe().setExpenseDate(d);
        if (d != null && this.transactedAt == null) {
            this.transactedAt = d.atStartOfDay();
        }
    }

    @Transient
    public String getRecipientName() {
        return bankSnapshot != null ? bankSnapshot.getRecipientName() : null;
    }

    public void setRecipientName(String name) {
        getBankSnapshotSafe().setRecipientName(name);
    }

    @Transient
    public ExpenseSourceType getSourceType() {
        if (bankSnapshot != null && bankSnapshot.getExpenseSourceType() != null) {
            try {
                return ExpenseSourceType.valueOf(bankSnapshot.getExpenseSourceType());
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (txCategory == FinancialTxCategory.PAYROLL_PAYOUT) {
            return ExpenseSourceType.PAYROLL;
        }
        return ExpenseSourceType.MANUAL;
    }

    public void setSourceType(ExpenseSourceType sourceType) {
        getBankSnapshotSafe().setExpenseSourceType(sourceType != null ? sourceType.name() : ExpenseSourceType.MANUAL.name());
    }

    @Transient
    public Long getPayrollPeriodId() {
        if (bankSnapshot != null && bankSnapshot.getPayrollPeriodId() != null) {
            return bankSnapshot.getPayrollPeriodId();
        }
        return payroll != null ? payroll.getPayrollId() : null;
    }

    public void setPayrollPeriodId(Long periodId) {
        getBankSnapshotSafe().setPayrollPeriodId(periodId);
    }

    @Transient
    public String getPayrollMonth() {
        return bankSnapshot != null ? bankSnapshot.getPayrollMonth() : null;
    }

    public void setPayrollMonth(String month) {
        getBankSnapshotSafe().setPayrollMonth(month);
    }

    @Transient
    public Long getSalaryAdvanceTxId() {
        return bankSnapshot != null ? bankSnapshot.getSalaryAdvanceTxId() : null;
    }

    public void setSalaryAdvanceTxId(Long advId) {
        getBankSnapshotSafe().setSalaryAdvanceTxId(advId);
    }

    @Transient
    public String getDescription() {
        return bankSnapshot != null ? bankSnapshot.getDescription() : null;
    }

    public void setDescription(String desc) {
        getBankSnapshotSafe().setDescription(desc);
    }

    @Transient
    public Boolean getIsCancelled() {
        return status == FinancialTxStatus.CANCELLED;
    }

    public void setIsCancelled(Boolean cancelled) {
        this.status = Boolean.TRUE.equals(cancelled) ? FinancialTxStatus.CANCELLED : FinancialTxStatus.COMPLETED;
    }

    @Transient
    public String getCancelledReason() {
        return bankSnapshot != null ? bankSnapshot.getCancelledReason() : null;
    }

    public void setCancelledReason(String reason) {
        getBankSnapshotSafe().setCancelledReason(reason);
    }

    @Transient
    public User getCancelledBy() {
        return cancelledByTransient;
    }

    public void setCancelledBy(User u) {
        this.cancelledByTransient = u;
        getBankSnapshotSafe().setCancelledByUserId(u != null ? u.getUserId() : null);
    }

    @Transient
    public LocalDateTime getCancelledAt() {
        return bankSnapshot != null ? bankSnapshot.getCancelledAt() : null;
    }

    public void setCancelledAt(LocalDateTime dt) {
        getBankSnapshotSafe().setCancelledAt(dt);
    }

    @Transient
    public LocalDateTime getCreatedAt() {
        return transactedAt;
    }

    public void setCreatedAt(LocalDateTime dt) {
        this.transactedAt = dt;
    }

    // ==================== SupplierPayment compatibility helpers ====================

    @Transient
    public Long getSupplierPaymentId() {
        return txId;
    }

    @Transient
    public Long getReceiptMovementId() {
        return bankSnapshot != null ? bankSnapshot.getReceiptMovementId() : null;
    }

    public void setReceiptMovementId(Long id) {
        getBankSnapshotSafe().setReceiptMovementId(id);
    }

    @Transient
    public String getReceiptCode() {
        return bankSnapshot != null ? bankSnapshot.getReceiptCode() : null;
    }

    public void setReceiptCode(String code) {
        getBankSnapshotSafe().setReceiptCode(code);
    }

    @Transient
    public LocalDate getPaymentDate() {
        if (bankSnapshot != null && bankSnapshot.getPaymentDate() != null) {
            return bankSnapshot.getPaymentDate();
        }
        return transactedAt != null ? transactedAt.toLocalDate() : null;
    }

    public void setPaymentDate(LocalDate d) {
        getBankSnapshotSafe().setPaymentDate(d);
    }

    @Transient
    public String getReferenceNo() {
        return bankSnapshot != null ? bankSnapshot.getReferenceNo() : null;
    }

    public void setReferenceNo(String ref) {
        getBankSnapshotSafe().setReferenceNo(ref);
    }

    // ==================== SalaryAdvance compatibility helpers ====================

    @Transient
    public Long getAdvanceId() {
        return txId;
    }

    public void setAdvanceId(Long id) {
        this.txId = id;
    }

    @Transient
    public String getAdvanceCode() {
        return txCode;
    }

    public void setAdvanceCode(String code) {
        this.txCode = code;
    }

    @Transient
    public BigDecimal getAllocatedAmount() {
        return bankSnapshot != null && bankSnapshot.getAllocatedAmount() != null
                ? bankSnapshot.getAllocatedAmount()
                : BigDecimal.ZERO;
    }

    public void setAllocatedAmount(BigDecimal amt) {
        getBankSnapshotSafe().setAllocatedAmount(amt != null ? amt : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getRemainingAmount() {
        if (bankSnapshot != null && bankSnapshot.getRemainingAmount() != null) {
            return bankSnapshot.getRemainingAmount();
        }
        return amount != null ? amount.subtract(getAllocatedAmount()).max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }

    public void setRemainingAmount(BigDecimal amt) {
        getBankSnapshotSafe().setRemainingAmount(amt != null ? amt : BigDecimal.ZERO);
    }

    @Transient
    public LocalDateTime getApprovedAt() {
        return bankSnapshot != null ? bankSnapshot.getApprovedAt() : null;
    }

    public void setApprovedAt(LocalDateTime dt) {
        getBankSnapshotSafe().setApprovedAt(dt);
    }

    // ==================== OwnerDistribution compatibility helpers ====================

    @Transient
    public Long getDistributionId() {
        return txId;
    }

    public void setDistributionId(Long id) {
        this.txId = id;
    }

    @Transient
    public String getDistributionCode() {
        return txCode;
    }

    public void setDistributionCode(String code) {
        this.txCode = code;
    }

    @Transient
    public Integer getMonth() {
        return bankSnapshot != null ? bankSnapshot.getMonth() : null;
    }

    public void setMonth(Integer m) {
        getBankSnapshotSafe().setMonth(m);
    }

    @Transient
    public Integer getYear() {
        return bankSnapshot != null ? bankSnapshot.getYear() : null;
    }

    public void setYear(Integer y) {
        getBankSnapshotSafe().setYear(y);
    }

    @Transient
    public BigDecimal getDistributableAmount() {
        return bankSnapshot != null && bankSnapshot.getDistributableAmount() != null
                ? bankSnapshot.getDistributableAmount()
                : BigDecimal.ZERO;
    }

    public void setDistributableAmount(BigDecimal v) {
        getBankSnapshotSafe().setDistributableAmount(v);
    }

    @Transient
    public BigDecimal getRetainedAmount() {
        return bankSnapshot != null && bankSnapshot.getRetainedAmount() != null
                ? bankSnapshot.getRetainedAmount()
                : BigDecimal.ZERO;
    }

    public void setRetainedAmount(BigDecimal v) {
        getBankSnapshotSafe().setRetainedAmount(v);
    }

    @Transient
    public BigDecimal getTotalDistributedAmount() {
        if (bankSnapshot != null && bankSnapshot.getTotalDistributedAmount() != null) {
            return bankSnapshot.getTotalDistributedAmount();
        }
        return amount != null ? amount : BigDecimal.ZERO;
    }

    public void setTotalDistributedAmount(BigDecimal v) {
        getBankSnapshotSafe().setTotalDistributedAmount(v);
        this.amount = v != null ? v : BigDecimal.ZERO;
    }

    @Transient
    public String getBasisNotes() {
        return bankSnapshot != null ? bankSnapshot.getBasisNotes() : null;
    }

    public void setBasisNotes(String notes) {
        getBankSnapshotSafe().setBasisNotes(notes);
    }

    @Transient
    public StaffProfile getSubmittedBy() {
        if (submittedByStaffTransient != null) {
            return submittedByStaffTransient;
        }
        if (bankSnapshot != null && (bankSnapshot.getSubmittedByStaffId() != null || bankSnapshot.getSubmittedByStaffName() != null)) {
            StaffProfile s = new StaffProfile();
            s.setStaffId(bankSnapshot.getSubmittedByStaffId());
            s.setFullName(bankSnapshot.getSubmittedByStaffName());
            return s;
        }
        return null;
    }

    public void setSubmittedBy(StaffProfile s) {
        this.submittedByStaffTransient = s;
        getBankSnapshotSafe().setSubmittedByStaffId(s != null ? s.getStaffId() : null);
        getBankSnapshotSafe().setSubmittedByStaffName(s != null ? s.getFullName() : null);
    }

    @Transient
    public LocalDateTime getSubmittedAt() {
        return bankSnapshot != null ? bankSnapshot.getSubmittedAt() : null;
    }

    public void setSubmittedAt(LocalDateTime dt) {
        getBankSnapshotSafe().setSubmittedAt(dt);
    }

    @Transient
    public StaffProfile getApprovedBy() {
        if (approvedByStaffTransient != null) {
            return approvedByStaffTransient;
        }
        if (bankSnapshot != null && (bankSnapshot.getApprovedByStaffId() != null || bankSnapshot.getApprovedByStaffName() != null)) {
            StaffProfile s = new StaffProfile();
            s.setStaffId(bankSnapshot.getApprovedByStaffId());
            s.setFullName(bankSnapshot.getApprovedByStaffName());
            return s;
        }
        return null;
    }

    public void setApprovedBy(StaffProfile s) {
        this.approvedByStaffTransient = s;
        getBankSnapshotSafe().setApprovedByStaffId(s != null ? s.getStaffId() : null);
        getBankSnapshotSafe().setApprovedByStaffName(s != null ? s.getFullName() : null);
    }

    @Transient
    public String getRejectionReason() {
        return bankSnapshot != null ? bankSnapshot.getRejectionReason() : null;
    }

    public void setRejectionReason(String r) {
        getBankSnapshotSafe().setRejectionReason(r);
    }

    @Transient
    public StaffProfile getPaidBy() {
        if (paidByStaffTransient != null) {
            return paidByStaffTransient;
        }
        if (staff != null) {
            return staff;
        }
        if (bankSnapshot != null && (bankSnapshot.getPaidByStaffId() != null || bankSnapshot.getPaidByStaffName() != null)) {
            StaffProfile s = new StaffProfile();
            s.setStaffId(bankSnapshot.getPaidByStaffId());
            s.setFullName(bankSnapshot.getPaidByStaffName());
            return s;
        }
        return null;
    }

    public void setPaidBy(StaffProfile s) {
        this.paidByStaffTransient = s;
        this.staff = s;
        getBankSnapshotSafe().setPaidByStaffId(s != null ? s.getStaffId() : null);
        getBankSnapshotSafe().setPaidByStaffName(s != null ? s.getFullName() : null);
    }

    @Transient
    public String getPaymentReference() {
        return bankSnapshot != null ? bankSnapshot.getPaymentReference() : null;
    }

    public void setPaymentReference(String ref) {
        getBankSnapshotSafe().setPaymentReference(ref);
    }

    @Transient
    public List<DistributionItemView> getItems() {
        List<DistributionItemView> list = new ArrayList<>();
        if (allocations != null) {
            for (FinancialTxAllocationVO a : allocations) {
                if (a == null) continue;
                StaffProfile sp = new StaffProfile();
                sp.setStaffId(a.getRecipientStaffId());
                sp.setStaffCode(a.getRecipientStaffCode());
                sp.setFullName(a.getRecipientStaffName());
                list.add(new DistributionItemView(a.getAllocationId(), sp, a.getPercentage(), a.getAmount(), a.getNotes()));
            }
        }
        return list;
    }

    @Getter
    @Setter
    public static class DistributionItemView {
        private Long itemId;
        private StaffProfile recipientStaff;
        private BigDecimal percentage;
        private BigDecimal amount;
        private String note;

        public DistributionItemView(Long itemId, StaffProfile recipientStaff, BigDecimal percentage, BigDecimal amount, String note) {
            this.itemId = itemId;
            this.recipientStaff = recipientStaff;
            this.percentage = percentage;
            this.amount = amount;
            this.note = note;
        }
    }
}
