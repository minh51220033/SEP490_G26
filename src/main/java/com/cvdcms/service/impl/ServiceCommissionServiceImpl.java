package com.cvdcms.service.impl;

import com.cvdcms.DTO.CommissionPolicyView;
import com.cvdcms.DTO.ServiceCommissionView;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.CommissionRoleType;
import com.cvdcms.entity.enums.CommissionStatus;
import com.cvdcms.entity.enums.CommissionType;
import com.cvdcms.entity.enums.PayrollPeriodStatus;
import com.cvdcms.entity.enums.PerformedServiceStatus;
import com.cvdcms.repository.InvoiceItemRepository;
import com.cvdcms.repository.PayrollRepository;
import com.cvdcms.repository.ServiceCommissionRepository;
import com.cvdcms.service.CommissionPolicyService;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * [Phân hệ]: Tài chính - Tính toán và đồng bộ hoa hồng dịch vụ (đồng bộ với bảng `payrolls`)
 */
@Service
@Transactional
public class ServiceCommissionServiceImpl implements ServiceCommissionService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final CommissionPolicyService commissionPolicyService;
    private final InvoiceItemRepository invoiceItemRepository;

    private final Map<Long, ServiceCommissionView> commissionStore = new ConcurrentHashMap<>();
    private final AtomicLong commissionIdSeq = new AtomicLong(1L);

    @Autowired(required = false)
    private ServiceCommissionRepository serviceCommissionRepository;

    @Autowired(required = false)
    private PayrollRepository payrollRepository;

    @Lazy
    @Autowired(required = false)
    private PayrollService payrollService;

    public void setServiceCommissionRepository(ServiceCommissionRepository serviceCommissionRepository) {
        this.serviceCommissionRepository = serviceCommissionRepository;
    }

    public void setPayrollRepository(PayrollRepository payrollRepository) {
        this.payrollRepository = payrollRepository;
    }

    public void setPayrollService(PayrollService payrollService) {
        this.payrollService = payrollService;
    }

    @Autowired
    public ServiceCommissionServiceImpl(
            @Autowired(required = false) CommissionPolicyService commissionPolicyService,
            @Autowired(required = false) InvoiceItemRepository invoiceItemRepository
    ) {
        this.commissionPolicyService = commissionPolicyService;
        this.invoiceItemRepository = invoiceItemRepository;
    }

    @Override
    public void calculateCommissionsForPerformedService(PerformedService ps) {
        calculateAndReturnCommissions(ps);
    }

    private List<ServiceCommissionView> calculateAndReturnCommissions(PerformedService ps) {
        if (ps == null || ps.getPerformedId() == null || ps.getService() == null) {
            return List.of();
        }
        if (ps.getStatus() != PerformedServiceStatus.COMPLETED) {
            return List.of();
        }

        BigDecimal revenueBase = resolveRevenueBase(ps);
        List<ServiceCommissionView> created = new ArrayList<>();

        StaffProfile doctor = ps.getDoctor();
        if (doctor != null && doctor.getStaffId() != null) {
            ServiceCommissionView docSc = createCommissionIfApplicable(ps, doctor, CommissionRoleType.MAIN_DOCTOR, revenueBase);
            if (docSc != null) {
                created.add(docSc);
            }
        }

        StaffProfile assistant = ps.getAssistant();
        if (assistant != null && assistant.getStaffId() != null
                && (doctor == null || !assistant.getStaffId().equals(doctor.getStaffId()))) {
            ServiceCommissionView astSc = createCommissionIfApplicable(ps, assistant, CommissionRoleType.ASSISTANT, revenueBase);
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
        if (performedId == null) {
            return Set.of();
        }
        if (serviceCommissionRepository != null) {
            List<ServiceCommission> existing = serviceCommissionRepository.findByPerformedService_PerformedIdForUpdate(performedId);
            if (existing == null || existing.isEmpty()) {
                return Set.of();
            }
            Set<Long> draftPayrollIdsToRecalc = new LinkedHashSet<>();
            for (ServiceCommission sc : existing) {
                validateCommissionCancellable(sc.getCommissionId(), sc.getStatus(), sc.getStaff(), sc.getCalculatedAt(), draftPayrollIdsToRecalc);
                sc.setPayroll(null);
                serviceCommissionRepository.delete(sc);
            }
            return draftPayrollIdsToRecalc;
        }

        List<ServiceCommissionView> existing = commissionStore.values().stream()
                .filter(sc -> sc.getPerformedService() != null
                        && Objects.equals(performedId, sc.getPerformedService().getPerformedId()))
                .toList();
        if (existing.isEmpty()) {
            return Set.of();
        }

        Set<Long> draftPayrollIdsToRecalc = new LinkedHashSet<>();
        for (ServiceCommissionView sc : existing) {
            validateCommissionCancellable(sc.getCommissionId(), sc.getStatus(), sc.getStaff(), sc.getCalculatedAt(), draftPayrollIdsToRecalc);
            sc.setPayroll(null);
            if (sc.getCommissionId() != null) {
                commissionStore.remove(sc.getCommissionId());
            }
        }
        return draftPayrollIdsToRecalc;
    }

    private void validateCommissionCancellable(
            Long commissionId,
            CommissionStatus status,
            StaffProfile staff,
            LocalDateTime calculatedAt,
            Set<Long> draftPayrollIdsToRecalc
    ) {
        if (status == CommissionStatus.PAID) {
            throw new IllegalStateException("Hoa hồng ID " + commissionId
                    + " đã được chi trả (PAID). Không thể hủy hoặc sửa dịch vụ đã tất toán lương.");
        }
        if (status != CommissionStatus.PENDING) {
            throw new IllegalStateException("Hoa hồng ID " + commissionId
                    + " đang ở trạng thái " + status + ", không thể tự động hủy.");
        }
        if (payrollRepository != null && staff != null && calculatedAt != null) {
            String periodCode = Payroll.formatPeriodCode(calculatedAt.getYear(), calculatedAt.getMonthValue());
            payrollRepository.findByPeriodCodeAndStaff_StaffId(periodCode, staff.getStaffId())
                    .ifPresent(payroll -> {
                        if (payroll.getPeriodStatus() == PayrollPeriodStatus.LOCKED || "PAID".equalsIgnoreCase(payroll.getPaymentStatus())) {
                            throw new IllegalStateException("Hoa hồng ID " + commissionId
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
    }

    @Override
    public void recalculateCommissionsForPerformedService(PerformedService performedService) {
        if (performedService == null || performedService.getPerformedId() == null) {
            return;
        }
        Set<Long> affectedPayrollIds = new LinkedHashSet<>(cancelAndCaptureDraftPayrolls(performedService.getPerformedId()));
        List<ServiceCommissionView> newlyCreated = calculateAndReturnCommissions(performedService);

        if (payrollRepository != null) {
            for (ServiceCommissionView sc : newlyCreated) {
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

    private ServiceCommissionView createCommissionIfApplicable(
            PerformedService ps,
            StaffProfile staff,
            CommissionRoleType roleType,
            BigDecimal revenueBase
    ) {
        if (serviceCommissionRepository != null) {
            if (serviceCommissionRepository.existsByPerformedService_PerformedIdAndStaff_StaffIdAndRoleType(
                    ps.getPerformedId(), staff.getStaffId(), roleType)) {
                return null;
            }
        } else {
            boolean alreadyExists = commissionStore.values().stream()
                    .anyMatch(sc -> sc.getPerformedService() != null
                            && Objects.equals(ps.getPerformedId(), sc.getPerformedService().getPerformedId())
                            && sc.getStaff() != null
                            && Objects.equals(staff.getStaffId(), sc.getStaff().getStaffId())
                            && sc.getRoleType() == roleType);
            if (alreadyExists) {
                return null;
            }
        }

        CommissionPolicyView policy = findBestPolicy(staff, ps.getService().getServiceId());
        if (policy == null || policy.getCommissionValue() == null) {
            return null;
        }

        BigDecimal commissionAmount = calculateAmount(policy, revenueBase);
        if (commissionAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        LocalDateTime calculatedAt = ps.getCompletedAt() != null ? ps.getCompletedAt() : LocalDateTime.now();
        if (serviceCommissionRepository != null) {
            ServiceCommission entity = new ServiceCommission();
            entity.setPerformedService(ps);
            entity.setStaff(staff);
            entity.setRoleType(roleType);
            entity.setCommissionAmount(commissionAmount);
            entity.setStatus(CommissionStatus.PENDING);
            entity.setCalculatedAt(calculatedAt);
            ServiceCommission saved = serviceCommissionRepository.save(entity);
            return toView(saved);
        }

        ServiceCommissionView sc = new ServiceCommissionView();
        sc.setCommissionId(commissionIdSeq.getAndIncrement());
        sc.setPerformedService(ps);
        sc.setStaff(staff);
        sc.setRoleType(roleType);
        sc.setCommissionAmount(commissionAmount);
        sc.setStatus(CommissionStatus.PENDING);
        sc.setCalculatedAt(calculatedAt);
        commissionStore.put(sc.getCommissionId(), sc);
        return sc;
    }

    private CommissionPolicyView findBestPolicy(StaffProfile staff, Long serviceId) {
        if (commissionPolicyService == null || staff == null || staff.getStaffId() == null || serviceId == null) {
            return null;
        }
        List<Long> roleIds = resolveActiveRoleIds(staff);
        List<CommissionPolicyView> allPolicies = commissionPolicyService.getAllPolicies();
        if (allPolicies == null || allPolicies.isEmpty()) {
            return null;
        }

        return allPolicies.stream()
                .filter(Objects::nonNull)
                .filter(cp -> Boolean.TRUE.equals(cp.getIsActive()))
                .filter(cp -> cp.getStaff() == null || Objects.equals(staff.getStaffId(), cp.getStaff().getStaffId()))
                .filter(cp -> cp.getService() == null || Objects.equals(serviceId, cp.getService().getServiceId()))
                .filter(cp -> cp.getRoleId() == null || roleIds.contains(cp.getRoleId()))
                .max(Comparator
                        .comparingInt(this::specificityScore)
                        .thenComparing(cp -> cp.getPolicyId() != null ? cp.getPolicyId() : 0L))
                .orElse(null);
    }

    private int specificityScore(CommissionPolicyView cp) {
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

    @Override
    @Transactional(readOnly = true)
    public boolean hasCommissionsForPerformedService(Long performedId) {
        if (performedId == null) {
            return false;
        }
        if (serviceCommissionRepository != null) {
            return serviceCommissionRepository.existsByPerformedService_PerformedId(performedId);
        }
        return commissionStore.values().stream()
                .anyMatch(sc -> sc.getPerformedService() != null
                        && Objects.equals(performedId, sc.getPerformedService().getPerformedId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceCommissionView> findPendingUnboundCommissionsForStaffInPeriod(
            Long staffId, LocalDateTime start, LocalDateTime end) {
        if (staffId == null) {
            return List.of();
        }
        return findPendingUnboundCommissionsForStaffListInPeriod(List.of(staffId), start, end);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceCommissionView> findPendingUnboundCommissionsForStaffListInPeriod(
            List<Long> staffIds, LocalDateTime start, LocalDateTime end) {
        if (staffIds == null || staffIds.isEmpty()) {
            return List.of();
        }
        if (serviceCommissionRepository != null) {
            return serviceCommissionRepository
                    .findUnboundByStaffIdsAndPeriod(CommissionStatus.PENDING, staffIds, start, end)
                    .stream()
                    .map(this::toView)
                    .toList();
        }
        return commissionStore.values().stream()
                .filter(sc -> sc.getStatus() == CommissionStatus.PENDING && sc.getPayroll() == null)
                .filter(sc -> sc.getStaff() != null && staffIds.contains(sc.getStaff().getStaffId()))
                .filter(sc -> {
                    LocalDateTime dt = sc.getCalculatedAt();
                    if (dt == null) return false;
                    return (start == null || !dt.isBefore(start)) && (end == null || dt.isBefore(end));
                })
                .toList();
    }

    @Override
    public void markCommissionsPaid(Collection<Long> commissionIds) {
        if (commissionIds == null || commissionIds.isEmpty()) {
            return;
        }
        if (serviceCommissionRepository != null) {
            List<ServiceCommission> items = serviceCommissionRepository.findAllById(commissionIds);
            List<ServiceCommission> toSave = new ArrayList<>();
            for (ServiceCommission sc : items) {
                if (sc != null && sc.getStatus() == CommissionStatus.PENDING) {
                    sc.setStatus(CommissionStatus.PAID);
                    toSave.add(sc);
                }
            }
            if (!toSave.isEmpty()) {
                serviceCommissionRepository.saveAll(toSave);
            }
            return;
        }
        for (Long id : commissionIds) {
            ServiceCommissionView sc = commissionStore.get(id);
            if (sc != null && sc.getStatus() == CommissionStatus.PENDING) {
                sc.setStatus(CommissionStatus.PAID);
            }
        }
    }

    private ServiceCommissionView toView(ServiceCommission entity) {
        ServiceCommissionView view = new ServiceCommissionView();
        view.setCommissionId(entity.getCommissionId());
        view.setPerformedService(entity.getPerformedService());
        view.setStaff(entity.getStaff());
        view.setRoleType(entity.getRoleType());
        view.setCommissionAmount(entity.getCommissionAmount());
        view.setStatus(entity.getStatus());
        view.setCalculatedAt(entity.getCalculatedAt());
        view.setPayroll(entity.getPayroll());
        view.setNotes(entity.getNotes());
        return view;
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

    private BigDecimal calculateAmount(CommissionPolicyView policy, BigDecimal revenueBase) {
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
