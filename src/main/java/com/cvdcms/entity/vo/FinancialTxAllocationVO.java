package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Mục phân bổ đa dụng cho cột {@code financial_transactions.allocations_json}:
 * - Phân bổ thanh toán hóa đơn theo từng dòng (PaymentAllocation)
 * - Phân bổ cấn trừ tạm ứng vào kỳ lương (SalaryAdvanceAllocation)
 * - Tỷ lệ và số tiền chia lợi nhuận cổ đông (OwnerDistributionItem)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class FinancialTxAllocationVO {

    private Long allocationId;

    // PaymentAllocation fields
    private Long invoiceId;
    private Long invoiceItemId;
    private String itemType; // SERVICE, MEDICINE, SURCHARGE
    private String itemTitle;
    private Integer lineOrder;

    // SalaryAdvanceAllocation fields
    private Long payrollId;
    private String status; // RESERVED, SETTLED, RELEASED

    // OwnerDistributionItem fields
    private Long recipientStaffId;
    private String recipientStaffCode;
    private String recipientStaffName;
    private BigDecimal percentage;

    // Shared fields
    private BigDecimal amount;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
