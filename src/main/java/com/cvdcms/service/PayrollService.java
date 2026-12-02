package com.cvdcms.service;

import com.cvdcms.DTO.PayrollItemUpdateDTO;
import com.cvdcms.DTO.PayrollPeriodCreateDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.DTO.ServiceCommissionView;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.InsuranceParticipationStatus;
import com.cvdcms.entity.enums.PayrollItemStatus;
import com.cvdcms.entity.enums.PayrollStatus;
import com.cvdcms.entity.enums.RefundMethod;
import lombok.Data;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

public interface PayrollService {

    @Data
    class PayrollPeriodView {
        private Long periodId;
        private Branch branch;
        private Integer month;
        private Integer year;
        private String periodName;
        private PayrollStatus status = PayrollStatus.DRAFT;
        private BigDecimal totalSalary = BigDecimal.ZERO;
        private BigDecimal totalBaseSalary = BigDecimal.ZERO;
        private BigDecimal totalAllowance = BigDecimal.ZERO;
        private BigDecimal totalBonus = BigDecimal.ZERO;
        private BigDecimal totalCommission = BigDecimal.ZERO;
        private BigDecimal totalDeduction = BigDecimal.ZERO;
        private BigDecimal totalAdvanceAllocated = BigDecimal.ZERO;
        private BigDecimal totalRemainingPayable = BigDecimal.ZERO;
        private BigDecimal totalGrossSalary = BigDecimal.ZERO;
        private BigDecimal totalInsuranceEmployee = BigDecimal.ZERO;
        private BigDecimal totalInsuranceEmployer = BigDecimal.ZERO;
        private BigDecimal totalPitAmount = BigDecimal.ZERO;
        private User createdBy;
        private LocalDateTime createdAt;
        private User submittedBy;
        private LocalDateTime submittedAt;
        private User approvedBy;
        private LocalDateTime approvedAt;
        private String rejectionReason;
        private User paidBy;
        private LocalDateTime paidAt;
        private RefundMethod paymentMethod;
        private String paymentReference;
    }

    @Data
    class PayrollItemView {
        private Long itemId;
        private PayrollPeriodView payrollPeriod;
        private StaffProfile staff;
        private Integer periodMonth;
        private Integer periodYear;
        private BigDecimal baseSalary = BigDecimal.ZERO;
        private BigDecimal actualBaseSalary = BigDecimal.ZERO;
        private BigDecimal actualWorkDays = BigDecimal.ZERO;
        private BigDecimal totalAllowance = BigDecimal.ZERO;
        private BigDecimal bonusAmount = BigDecimal.ZERO;
        private BigDecimal totalCommission = BigDecimal.ZERO;
        private BigDecimal grossSalary = BigDecimal.ZERO;
        private BigDecimal deductionAmount = BigDecimal.ZERO;
        private BigDecimal netSalary = BigDecimal.ZERO;
        private BigDecimal advanceAllocatedAmount = BigDecimal.ZERO;
        private BigDecimal remainingPayable = BigDecimal.ZERO;
        private PayrollItemStatus paymentStatus = PayrollItemStatus.UNPAID;
        private String note;
        private BigDecimal nonTaxableIncome = BigDecimal.ZERO;
        private BigDecimal insuranceEmployeeDeduction = BigDecimal.ZERO;
        private BigDecimal insuranceEmployerAmount = BigDecimal.ZERO;
        private InsuranceParticipationStatus insuranceParticipationStatus = InsuranceParticipationStatus.EXEMPT;
        private BigDecimal personalDeductionAmount = BigDecimal.ZERO;
        private BigDecimal dependentDeductionAmount = BigDecimal.ZERO;
        private BigDecimal taxableIncome = BigDecimal.ZERO;
        private BigDecimal assessableIncome = BigDecimal.ZERO;
        private BigDecimal pitAmount = BigDecimal.ZERO;
    }

    Page<PayrollPeriodView> getPeriods(
            Long branchId,
            List<Long> allowedBranchIds,
            Integer month,
            Integer year,
            PayrollStatus status,
            Pageable pageable
    );

    PayrollPeriodView getPeriodDetail(Long periodId, Long currentUserId);

    List<PayrollItemView> getPeriodItems(Long periodId, Long currentUserId);

    PayrollPeriodView createPeriod(PayrollPeriodCreateDTO dto, Long currentUserId);

    PayrollItemView updateItem(Long itemId, PayrollItemUpdateDTO dto, Long currentUserId);

    PayrollPeriodView recalculatePeriod(Long periodId, Long currentUserId);

    PayrollPeriodView submitPeriod(Long periodId, Long currentUserId);

    PayrollPeriodView approvePeriod(Long periodId, Long currentUserId);

    PayrollPeriodView rejectPeriod(Long periodId, String reason, Long currentUserId);

    PayrollPeriodView payPeriod(Long periodId, RefundMethod paymentMethod, String paymentReference, Long currentUserId);

    void deleteDraftPeriod(Long periodId, Long currentUserId);

    default List<ServiceCommissionView> getLateUnboundCommissionsForPeriod(Long periodId, Long currentUserId) {
        return Collections.emptyList();
    }

    default void recalculateDraftItemAfterCommissionChange(Long payrollItemId) {
    }
}
