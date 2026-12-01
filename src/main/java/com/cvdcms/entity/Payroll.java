package com.cvdcms.entity;

import com.cvdcms.entity.enums.PayrollPeriodStatus;
import com.cvdcms.entity.vo.PayrollCalculationBreakdownVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payrolls",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payrolls_period_staff", columnNames = {"period_code", "staff_id"})
        },
        indexes = {
                @Index(name = "idx_payrolls_branch_period", columnList = "branch_id, period_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Payroll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payroll_id")
    private Long payrollId;

    @Column(name = "period_code", nullable = false, length = 20)
    private String periodCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_id", nullable = false)
    private StaffProfile staff;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_status", nullable = false, length = 20)
    private PayrollPeriodStatus periodStatus = PayrollPeriodStatus.DRAFT;

    @Column(name = "working_days", nullable = false, precision = 5, scale = 2)
    private BigDecimal workingDays = BigDecimal.ZERO;

    @Column(name = "base_salary_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSalarySnapshot = BigDecimal.ZERO;

    @Column(name = "commission_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal commissionAmount = BigDecimal.ZERO;

    @Column(name = "gross_income", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossIncome = BigDecimal.ZERO;

    @Column(name = "net_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal netSalary = BigDecimal.ZERO;

    @Column(name = "payment_status", nullable = false, length = 30)
    private String paymentStatus = "UNPAID";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "calculation_breakdown_json", columnDefinition = "json")
    private PayrollCalculationBreakdownVO calculationBreakdown;

    @Column(name = "notes", length = 255)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static String formatPeriodCode(int year, int month) {
        return String.format("%04d-%02d", year, month);
    }
}
