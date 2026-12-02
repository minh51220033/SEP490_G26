package com.cvdcms.entity.enums;

public enum FinancialPaymentMethod {
    CASH,
    BANK_TRANSFER,
    CARD,
    VIETQR,
    WALLET_DEPOSIT;

    public static FinancialPaymentMethod fromPaymentMethod(PaymentMethod method) {
        if (method == null) {
            return CASH;
        }
        return switch (method) {
            case CASH -> CASH;
            case BANK_TRANSFER -> BANK_TRANSFER;
            case POS_CARD -> CARD;
            case DEPOSIT_WALLET -> WALLET_DEPOSIT;
        };
    }

    public static FinancialPaymentMethod fromRefundMethod(RefundMethod method) {
        if (method == null) {
            return CASH;
        }
        return switch (method) {
            case CASH -> CASH;
            case BANK_TRANSFER -> BANK_TRANSFER;
        };
    }

    public PaymentMethod toPaymentMethod() {
        return switch (this) {
            case CASH -> PaymentMethod.CASH;
            case BANK_TRANSFER, VIETQR -> PaymentMethod.BANK_TRANSFER;
            case CARD -> PaymentMethod.POS_CARD;
            case WALLET_DEPOSIT -> PaymentMethod.DEPOSIT_WALLET;
        };
    }

    public RefundMethod toRefundMethod() {
        return this == CASH ? RefundMethod.CASH : RefundMethod.BANK_TRANSFER;
    }
}
