package com.cvdcms.entity.enums;

public enum FinancialTxStatus {
    COMPLETED,
    PENDING,
    APPROVED,
    PAID,
    SETTLED,
    REJECTED,
    SUBMITTED,
    DRAFT,
    CANCELLED;

    public static FinancialTxStatus fromSalaryAdvanceStatus(SalaryAdvanceStatus s) {
        if (s == null) return PENDING;
        return switch (s) {
            case PENDING -> PENDING;
            case APPROVED -> APPROVED;
            case PAID -> PAID;
            case SETTLED -> SETTLED;
            case REJECTED -> REJECTED;
        };
    }

    public SalaryAdvanceStatus toSalaryAdvanceStatus() {
        return switch (this) {
            case APPROVED -> SalaryAdvanceStatus.APPROVED;
            case PAID -> SalaryAdvanceStatus.PAID;
            case SETTLED -> SalaryAdvanceStatus.SETTLED;
            case REJECTED -> SalaryAdvanceStatus.REJECTED;
            default -> SalaryAdvanceStatus.PENDING;
        };
    }

    public static FinancialTxStatus fromOwnerDistributionStatus(OwnerDistributionStatus s) {
        if (s == null) return DRAFT;
        return switch (s) {
            case DRAFT -> DRAFT;
            case SUBMITTED -> SUBMITTED;
            case APPROVED -> APPROVED;
            case PAID -> PAID;
            case REJECTED -> REJECTED;
        };
    }

    public OwnerDistributionStatus toOwnerDistributionStatus() {
        return switch (this) {
            case SUBMITTED -> OwnerDistributionStatus.SUBMITTED;
            case APPROVED -> OwnerDistributionStatus.APPROVED;
            case PAID -> OwnerDistributionStatus.PAID;
            case REJECTED -> OwnerDistributionStatus.REJECTED;
            default -> OwnerDistributionStatus.DRAFT;
        };
    }
}
