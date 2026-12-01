package com.cvdcms.service.impl;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.CommissionRoleType;
import com.cvdcms.entity.enums.CommissionStatus;
import com.cvdcms.entity.enums.CommissionType;
import com.cvdcms.entity.enums.PayrollPeriodStatus;
import com.cvdcms.entity.enums.PerformedServiceStatus;
import com.cvdcms.repository.CommissionPolicyRepository;
import com.cvdcms.repository.InvoiceItemRepository;
import com.cvdcms.repository.PayrollRepository;
import com.cvdcms.repository.ServiceCommissionRepository;
import com.cvdcms.service.PayrollService;
import com.cvdcms.service.ServiceCommissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * [Phân hệ]: Tài chính - Tính toán và đồng bộ hoa hồng dịch vụ (đồng bộ với bảng `payrolls`)
 */
@Service
@Transactional
public class ServiceCommissionServiceImpl implements ServiceCommissionService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final CommissionPolicyRepository commissionPolicyRepository;
    private final ServiceCommissionRepository serviceCommissionRepository;
    private final InvoiceItemRepository invoiceItemRepository;

    @Autowired(required = false)
    private PayrollRepository payrollRepository;

    @Lazy
    @Autowired(required = false)
    private PayrollService payrollService;

    public void setPayrollRepository(PayrollRepository payrollRepository) {
        this.payrollRepository = payrollRepository;
    }

    public void setPayrollService(PayrollService payrollService) {
        this.payrollService = payrollService;
    }

    @Autowired
    public ServiceCommissionServiceImpl(
            CommissionPolicyRepository commissionPolicyRepository,
            ServiceCommissionRepository serviceCommissionRepository,
            @Autowired(required = false) InvoiceItemRepository invoiceItemRepository
    ) {
        this.commissionPolicyRepository = commissionPolicyRepository;
        this.serviceCommissionRepository = serviceCommissionRepository;
        this.invoiceItemRepository = invoiceItemRepository;
    }

    @Override
    public void calculateCommissionsForPerformedService(PerformedService ps) {
        calculateAndReturnCommissions(ps);
    }

    private List<ServiceCommission> calculateAndReturnCommissions(PerformedService ps) {
        if (ps == null || ps.getPerformedId() == null || ps.getService() == null) {
            return List.of();
        }
        if (ps.getStatus() != PerformedServiceStatus.COMPLETED) {
            return List.of();
        }

        BigDecimal revenueBase = resolveRevenueBase(ps);
        List<ServiceCommission> created = new ArrayList<>();

        StaffProfile doctor = ps.getDoctor();
        if (doctor != null && doctor.getStaffId() != null) {
            ServiceCommission docSc = createCommissionIfApplicable(ps, doctor, CommissionRoleType.MAIN_DOCTOR, revenueBase);
            if (docSc != null) {
                created.add(docSc);
            }
        }

        StaffProfile assistant = ps.getAssistant();
        if (assistant != null && assistant.getStaffId() != null
                && (doctor == null || !assistant.getStaffId().equals(doctor.getStaffId()))) {
            ServiceCommission astSc = createCommissionIfApplicable(ps, assistant, CommissionRoleType.ASSISTANT, revenueBase);
            if (astSc != null) {
                created.add(astSc);
            }
        }
        return created;
    }

    @Override
    public void cancelPendingCommissionsForPerformedService(Long performedId) {
        Set<Long> affectedDraftPayrollIds = cancelAndCaptureDraftPayrolls(performedId);
        if (payrollService != null) {
            for (Long payrollId : affectedDraftPayrollIds) {
                payrollService.recalculateDraftItemAfterCommissionChange(payrollId);
            }
        }
    }

    private Set<Long> cancelAndCaptureDraftPayrolls(Long performedId) {
        if (performedId == null || serviceCommissionRepository == null) {
            return Set.of();
        }
        List<ServiceCommission> locked = serviceCommissionRepository.findByPerformedService_PerformedIdForUpdate(performedId);
        List<ServiceCommission> existing = (locked != null && !locked.isEmpty())
                ? locked
                : serviceCommissionRepository.findByPerformedService_PerformedId(performedId);
        if (existing == null || existing.isEmpty()) {
            return Set.of();
        }

        Set<Long> draftPayrollIdsToRecalc = new LinkedHashSet<>();
        boolean deletedAny = false;

        for (ServiceCommission sc : existing) {
            if (sc.getStatus() == CommissionStatus.PAID) {
                throw new IllegalStateException("Hoa hồng ID " + sc.getCommissionId()
                        + " đã được chi trả (PAID). Không thể hủy hoặc sửa dịch vụ đã tất toán lương.");
            }
            if (sc.getStatus() != CommissionStatus.PENDING) {
                throw new IllegalStateException("Hoa hồng ID " + sc.getCommissionId()
                        + " đang ở trạng thái " + sc.getStatus() + ", không thể tự động hủy.");
            }
            if (payrollRepository != null && sc.getStaff() != null && sc.getCalculatedAt() != null) {
                String periodCode = Payroll.formatPeriodCode(sc.getCalculatedAt().getYear(), sc.getCalculatedAt().getMonthValue());
                payrollRepository.findByPeriodCodeAndStaff_StaffId(periodCode, sc.getStaff().getStaffId())
                        .ifPresent(payroll -> {
                            if (payroll.getPeriodStatus() == PayrollPeriodStatus.LOCKED || "PAID".equalsIgnoreCase(payroll.getPaymentStatus())) {
                                throw new IllegalStateException("Hoa hồng ID " + sc.getCommissionId()
                                        + " thuộc kỳ lương đã chi trả (LOCKED), không thể sửa hoặc hủy dịch vụ.");
                            }
                            if (payroll.getPeriodStatus() == PayrollPeriodStatus.CONFIRMED) {
                                throw new IllegalStateException("Hoa hồng đang thuộc kỳ lương đã trình duyệt/phê duyệt. Vui lòng trả bảng lương về Nháp (DRAFT) trước.");
                            }
                            if (payroll.getPayrollId() != null) {
                                draftPayrollIdsToRecalc.add(payroll.getPayrollId());
                            }
                        });
            }
            sc.setPayrollItem(null);
            serviceCommissionRepository.delete(sc);
            deletedAny = true;
        }

        if (deletedAny) {
            serviceCommissionRepository.flush();
        }
        return draftPayrollIdsToRecalc;
    }

    @Override
    public void recalculateCommissionsForPerformedService(PerformedService performedService) {
        if (performedService == null || performedService.getPerformedId() == null) {
            return;
        }
        Set<Long> affectedPayrollIds = new LinkedHashSet<>(cancelAndCaptureDraftPayrolls(performedService.getPerformedId()));
        List<ServiceCommission> newlyCreated = calculateAndReturnCommissions(performedService);

        if (payrollRepository != null) {
            for (ServiceCommission sc : newlyCreated) {
                if (sc.getStaff() == null || sc.getCalculatedAt() == null) continue;
                String periodCode = Payroll.formatPeriodCode(sc.getCalculatedAt().getYear(), sc.getCalculatedAt().getMonthValue());
                payrollRepository.findByPeriodCodeAndStaff_StaffId(periodCode, sc.getStaff().getStaffId())
                        .filter(p -> p.getPeriodStatus() == PayrollPeriodStatus.DRAFT && p.getPayrollId() != null)
                        .ifPresent(p -> affectedPayrollIds.add(p.getPayrollId()));
            }
        }

        if (payrollService != null) {
            for (Long payrollId : affectedPayrollIds) {
                payrollService.recalculateDraftItemAfterCommissionChange(payrollId);
            }
        }
    }

    @Override
    public void ensureCommissionsForInvoice(Invoice invoice) {
        if (invoice == null || invoice.getInvoiceId() == null || invoiceItemRepository == null) {
            return;
        }
        List<InvoiceItem> items = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoice.getInvoiceId());
        if (items == null || items.isEmpty()) {
            return;
        }
        for (InvoiceItem item : items) {
            if (item.getPerformedService() != null) {
                calculateCommissionsForPerformedService(item.getPerformedService());
            }
        }
    }

    private ServiceCommission createCommissionIfApplicable(
            PerformedService ps,
            StaffProfile staff,
            CommissionRoleType roleType,
            BigDecimal revenueBase
    ) {
        if (serviceCommissionRepository.existsByPerformedService_PerformedIdAndStaff_StaffIdAndRoleType(
                ps.getPerformedId(), staff.getStaffId(), roleType)) {
            return null;
        }

        CommissionPolicy policy = findBestPolicy(staff, ps.getService().getServiceId());
        if (policy == null || policy.getCommissionValue() == null) {
            return null;
        }

        BigDecimal commissionAmount = calculateAmount(policy, revenueBase);
        if (commissionAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        ServiceCommission sc = new ServiceCommission();
        sc.setPerformedService(ps);
        sc.setStaff(staff);
        sc.setRoleType(roleType);
        sc.setCommissionAmount(commissionAmount);
        sc.setStatus(CommissionStatus.PENDING);
        sc.setCalculatedAt(ps.getCompletedAt() != null ? ps.getCompletedAt() : LocalDateTime.now());
        return serviceCommissionRepository.save(sc);
    }

    private CommissionPolicy findBestPolicy(StaffProfile staff, Long serviceId) {
        if (commissionPolicyRepository == null || staff == null || staff.getStaffId() == null || serviceId == null) {
            return null;
        }
        List<Long> roleIds = resolveActiveRoleIds(staff);
        List<CommissionPolicy> candidates = new ArrayList<>();
        if (roleIds.isEmpty()) {
            List<CommissionPolicy> matched = commissionPolicyRepository.findApplicablePolicies(
                    staff.getStaffId(), null, serviceId);
            if (matched != null) candidates.addAll(matched);
        } else {
            for (Long roleId : roleIds) {
                List<CommissionPolicy> matched = commissionPolicyRepository.findApplicablePolicies(
                        staff.getStaffId(), roleId, serviceId);
                if (matched != null) candidates.addAll(matched);
            }
        }

        return candidates.stream()
                .filter(Objects::nonNull)
                .filter(cp -> Boolean.TRUE.equals(cp.getIsActive()))
                .max(Comparator
                        .comparingInt(this::specificityScore)
                        .thenComparing(cp -> cp.getPolicyId() != null ? cp.getPolicyId() : 0L))
                .orElse(null);
    }

    private int specificityScore(CommissionPolicy cp) {
        int score = 0;
        if (cp.getStaff() != null) score += 4;
        if (cp.getService() != null) score += 2;
        if (cp.getRole() != null) score += 1;
        return score;
    }

    private List<Long> resolveActiveRoleIds(StaffProfile staff) {
        if (staff.getUser() == null || staff.getUser().getRoles() == null) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (com.cvdcms.security.RbacCatalog.RoleView r : staff.getUser().getRoles()) {
            if (r != null && r.getRoleId() != null && !Boolean.FALSE.equals(r.getIsActive())) {
                ids.add(r.getRoleId());
            }
        }
        return ids;
    }

    private BigDecimal resolveRevenueBase(PerformedService ps) {
        if (ps.getFinalPrice() != null) {
            return ps.getFinalPrice().max(BigDecimal.ZERO);
        }
        BigDecimal unit = ps.getUnitPrice() != null ? ps.getUnitPrice() : BigDecimal.ZERO;
        BigDecimal qty = ps.getQuantity() != null ? ps.getQuantity() : BigDecimal.ONE;
        BigDecimal discount = ps.getDiscountAmount() != null ? ps.getDiscountAmount() : BigDecimal.ZERO;
        return unit.multiply(qty).subtract(discount).max(BigDecimal.ZERO);
    }

    private BigDecimal calculateAmount(CommissionPolicy policy, BigDecimal revenueBase) {
        BigDecimal value = policy.getCommissionValue();
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (policy.getCommissionType() == CommissionType.FIXED_AMOUNT) {
            return value.setScale(2, RoundingMode.HALF_UP);
        }
        if (revenueBase.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return revenueBase.multiply(value).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
