package com.cvdcms.DTO;

import com.cvdcms.entity.Payroll;
import com.cvdcms.entity.PerformedService;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.CommissionRoleType;
import com.cvdcms.entity.enums.CommissionStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class ServiceCommissionView {
    private Long commissionId;
    private PerformedService performedService;
    private StaffProfile staff;
    private CommissionRoleType roleType;
    private BigDecimal commissionAmount;
    private CommissionStatus status = CommissionStatus.PENDING;
    private LocalDateTime calculatedAt;
    private Payroll payroll;
    private String notes;
}
