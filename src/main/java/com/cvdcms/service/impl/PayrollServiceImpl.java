package com.cvdcms.service.impl;

import com.cvdcms.DTO.PayrollItemUpdateDTO;
import com.cvdcms.DTO.PayrollPeriodCreateDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.PayrollCalculationBreakdownVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.PayrollService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * [Phân hệ]: Tài chính - Bảng lương nhân sự (Compact v2 trên bảng `payrolls`)
 */
@Service
@Transactional
public class PayrollServiceImpl implements PayrollService {

    private final PayrollRepository payrollRepository;
    private final FinancialTransactionRepository financialTransactionRepository;
    private final StaffShiftRepository staffShiftRepository;
    private final ServiceCommissionRepository serviceCommissionRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    @Autowired
    public PayrollServiceImpl(
            PayrollRepository payrollRepository,
            FinancialTransactionRepository financialTransactionRepository,
            StaffShiftRepository staffShiftRepository,
            ServiceCommissionRepository serviceCommissionRepository,
            StaffProfileRepository staffProfileRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.payrollRepository = payrollRepository;
        this.financialTransactionRepository = financialTransactionRepository;
        this.staffShiftRepository = staffShiftRepository;
        this.serviceCommissionRepository = serviceCommissionRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PayrollPeriodView> getPeriods(
            Long branchId,
            List<Long> allowedBranchIds,
            Integer month,
            Integer year,
            PayrollStatus status,
            Pageable pageable
    ) {
        List<Long> targetBranchIds;
        if (allowedBranchIds != null) {
            if (allowedBranchIds.isEmpty()) {
                return new PageImpl<>(Collections.emptyList(), pageable, 0);
            }
            if (branchId != null) {
                if (!allowedBranchIds.contains(branchId)) {
                    return new PageImpl<>(Collections.emptyList(), pageable, 0);
                }
                targetBranchIds = List.of(branchId);
            } else {
                targetBranchIds = allowedBranchIds;
            }
        } else {
            targetBranchIds = branchId != null ? List.of(branchId) : null;
        }

        List<Payroll> allRows = payrollRepository.findAllWithDetailsByBranches(targetBranchIds);
        Map<String, List<Payroll>> grouped = new LinkedHashMap<>();
        for (Payroll p : allRows) {
            if (p.getBranch() == null || p.getPeriodCode() == null) continue;
            String key = p.getBranch().getBranchId() + "#" + p.getPeriodCode();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        }

        List<PayrollPeriodView> periods = new ArrayList<>();
        for (List<Payroll> group : grouped.values()) {
            PayrollPeriodView view = toPeriodView(group);
            if (month != null && !Objects.equals(month, view.getMonth())) continue;
            if (year != null && !Objects.equals(year, view.getYear())) continue;
            if (status != null && view.getStatus() != status) continue;
            periods.add(view);
        }

        int start = (int) pageable.getOffset();
        if (start >= periods.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, periods.size());
        }
        int end = Math.min(start + pageable.getPageSize(), periods.size());
        return new PageImpl<>(periods.subList(start, end), pageable, periods.size());
    }

    @Override
    @Transactional(readOnly = true)
    public PayrollPeriodView getPeriodDetail(Long periodId, Long currentUserId) {
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);
        List<Payroll> rows = payrollRepository.findByBranchAndPeriodCodeWithDetails(
                anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        return toPeriodView(rows);
    }

    @Override
    public List<PayrollItemView> getPeriodItems(Long periodId, Long currentUserId) {
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);
        List<Payroll> rows = payrollRepository.findByBranchAndPeriodCodeWithDetails(
                anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        PayrollPeriodView periodView = toPeriodView(rows);

        if (periodView.getStatus() == PayrollStatus.DRAFT && staffShiftRepository != null
                && periodView.getYear() != null && periodView.getMonth() != null) {
            LocalDate startDate = LocalDate.of(periodView.getYear(), periodView.getMonth(), 1);
            LocalDate endDate = startDate.plusMonths(1).minusDays(1);
            for (Payroll row : rows) {
                if (row.getStaff() == null || row.getStaff().getStaffId() == null) continue;
                BigDecimal syncedDays = resolveActualWorkDays(row.getStaff().getStaffId(), startDate, endDate);
                if (row.getWorkingDays() == null || row.getWorkingDays().compareTo(syncedDays) != 0) {
                    row.setWorkingDays(syncedDays);
                    payrollRepository.save(row);
                }
            }
        }
        return rows.stream().map(r -> toItemView(r, periodView)).toList();
    }

    @Override
    public PayrollPeriodView createPeriod(PayrollPeriodCreateDTO dto, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }
        requirePayrollPermission(currentUserId);
        validateBranchAccess(dto.getBranchId(), currentUserId);

        String periodCode = Payroll.formatPeriodCode(dto.getYear(), dto.getMonth());
        if (payrollRepository.existsByBranch_BranchIdAndPeriodCode(dto.getBranchId(), periodCode)) {
            throw new IllegalStateException("Kỳ lương tháng " + dto.getMonth() + "/" + dto.getYear() + " cho chi nhánh này đã tồn tại");
        }

        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh"));

        String periodName = dto.getPeriodName() != null && !dto.getPeriodName().isBlank()
                ? dto.getPeriodName().trim()
                : "Bảng lương tháng " + dto.getMonth() + "/" + dto.getYear() + " - " + branch.getBranchName();

        List<Payroll> created = populatePeriodRows(branch, periodCode, dto.getMonth(), dto.getYear(), periodName, Collections.emptyMap());
        if (created.isEmpty()) {
            throw new IllegalStateException("Chi nhánh chưa có nhân sự ACTIVE đủ điều kiện để lập bảng lương kỳ này.");
        }
        return toPeriodView(created);
    }

    private record ManualAdjustment(BigDecimal bonus, BigDecimal deduction, String note) {}

    private List<Payroll> populatePeriodRows(
            Branch branch, String periodCode, int month, int year, String periodName,
            Map<Long, ManualAdjustment> preservedAdjustments) {
        LocalDate periodStartDate = LocalDate.of(year, month, 1);
        LocalDate periodEndDate = periodStartDate.plusMonths(1).minusDays(1);

        List<StaffProfile> allActiveStaff = staffProfileRepository.findByStatus(StaffStatus.ACTIVE);

        Set<Long> processedStaffIds = new HashSet<>();
        List<StaffProfile> targetStaffList = new ArrayList<>();

        for (StaffProfile staff : allActiveStaff) {
            if (staff == null || staff.getStaffId() == null) continue;
            List<com.cvdcms.entity.vo.StaffEmploymentProfileVO.BranchAssignmentVO> activeAssignments =
                    staff.getBranchAssignmentsList().stream()
                            .filter(a -> a != null && a.getBranchId() != null
                                    && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                                    && (a.getStartDate() == null || !a.getStartDate().isAfter(periodEndDate))
                                    && (a.getEndDate() == null || !a.getEndDate().isBefore(periodStartDate)))
                            .toList();

            boolean eligibleForBranch = false;
            if (!activeAssignments.isEmpty()) {
                for (var assignment : activeAssignments) {
                    if (!branch.getBranchId().equals(assignment.getBranchId())) continue;
                    if (activeAssignments.size() > 1 && !Boolean.TRUE.equals(assignment.getIsPrimary())) continue;
                    eligibleForBranch = true;
                    break;
                }
            } else if (staff.getPrimaryBranch() != null && branch.getBranchId().equals(staff.getPrimaryBranch().getBranchId())) {
                eligibleForBranch = true;
            }
            if (!eligibleForBranch) continue;
            if (payrollRepository.existsByPeriodCodeAndStaff_StaffId(periodCode, staff.getStaffId())) continue;

            if (processedStaffIds.add(staff.getStaffId())) {
                targetStaffList.add(staff);
            }
        }
        targetStaffList.sort(Comparator.comparing(StaffProfile::getStaffId));

        LocalDateTime periodStartDateTime = periodStartDate.atStartOfDay();
        LocalDateTime periodEndDateExclusive = periodEndDate.plusDays(1).atStartOfDay();
        Map<Long, BigDecimal> reservedByAdvanceId = collectReservedAdvanceAmounts(null);

        List<Payroll> savedRows = new ArrayList<>();
        for (StaffProfile staff : targetStaffList) {
            Payroll row = new Payroll();
            row.setPeriodCode(periodCode);
            row.setBranch(branch);
            row.setStaff(staff);
            row.setPeriodStatus(PayrollPeriodStatus.DRAFT);
            row.setPaymentStatus(PayrollItemStatus.UNPAID.name());

            BigDecimal base = nz(staff.getBaseSalary());
            BigDecimal allowance = nz(staff.getAllowanceAmount());
            row.setBaseSalarySnapshot(base);
            row.setWorkingDays(resolveActualWorkDays(staff.getStaffId(), periodStartDate, periodEndDate));

            ManualAdjustment adj = preservedAdjustments != null ? preservedAdjustments.get(staff.getStaffId()) : null;
            BigDecimal bonus = adj != null ? nz(adj.bonus()) : BigDecimal.ZERO;
            BigDecimal deduction = adj != null ? nz(adj.deduction()) : BigDecimal.ZERO;
            String note = adj != null ? adj.note() : null;
            row.setNotes(note);

            List<Long> boundCommissionIds = new ArrayList<>();
            BigDecimal commission = BigDecimal.ZERO;
            if (serviceCommissionRepository != null) {
                List<ServiceCommission> lockedComms = serviceCommissionRepository.findPendingUnboundCommissionsForStaffInPeriodForUpdate(
                        staff.getStaffId(), periodStartDateTime, periodEndDateExclusive);
                if (lockedComms != null) {
                    for (ServiceCommission sc : lockedComms) {
                        if (sc.getCommissionAmount() != null) {
                            commission = commission.add(sc.getCommissionAmount());
                        }
                        if (sc.getCommissionId() != null) {
                            boundCommissionIds.add(sc.getCommissionId());
                        }
                    }
                }
            }
            row.setCommissionAmount(commission);

            BigDecimal grossIncome = base.add(allowance).add(bonus).add(commission);
            BigDecimal netSalary = grossIncome.subtract(deduction).max(BigDecimal.ZERO);
            row.setGrossIncome(grossIncome);
            row.setNetSalary(netSalary);

            List<PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot> allocs = new ArrayList<>();
            BigDecimal allocatedAdvance = reserveAdvanceSnapshots(staff.getStaffId(), netSalary, reservedByAdvanceId, allocs);
            BigDecimal remainingPayable = netSalary.subtract(allocatedAdvance).max(BigDecimal.ZERO);

            row.setCalculationBreakdown(PayrollCalculationBreakdownVO.builder()
                    .periodName(periodName)
                    .month(month)
                    .year(year)
                    .workflowStatus(PayrollStatus.DRAFT.name())
                    .allowanceAmount(allowance)
                    .bonusAmount(bonus)
                    .deductionAmount(deduction)
                    .advanceAllocatedAmount(allocatedAdvance)
                    .remainingPayable(remainingPayable)
                    .nonTaxableIncome(BigDecimal.ZERO)
                    .insuranceEmployeeDeduction(BigDecimal.ZERO)
                    .insuranceEmployerAmount(BigDecimal.ZERO)
                    .insuranceParticipationStatus(InsuranceParticipationStatus.EXEMPT.name())
                    .personalDeductionAmount(BigDecimal.ZERO)
                    .dependentDeductionAmount(BigDecimal.ZERO)
                    .taxableIncome(BigDecimal.ZERO)
                    .assessableIncome(BigDecimal.ZERO)
                    .pitAmount(BigDecimal.ZERO)
                    .commissionIds(boundCommissionIds)
                    .advanceAllocations(allocs)
                    .build());

            savedRows.add(payrollRepository.save(row));
        }
        return savedRows;
    }

    @Override
    public PayrollItemView updateItem(Long itemId, PayrollItemUpdateDTO dto, Long currentUserId) {
        Payroll row = payrollRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dòng lương: " + itemId));
        validateBranchAccess(row.getBranch().getBranchId(), currentUserId);
        requirePayrollPermission(currentUserId);

        if (resolveWorkflowStatus(row) != PayrollStatus.DRAFT) {
            throw new IllegalStateException("Chỉ có thể chỉnh sửa dòng lương khi kỳ lương ở trạng thái Nháp (DRAFT)");
        }

        BigDecimal bonus = nz(dto.getBonusAmount());
        BigDecimal deduction = nz(dto.getDeductionAmount());
        if (bonus.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException("Tiền thưởng không được âm");
        if (deduction.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException("Khoản giảm trừ không được âm");

        PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
        BigDecimal grossIncome = nz(row.getBaseSalarySnapshot())
                .add(nz(vo.getAllowanceAmount()))
                .add(bonus)
                .add(nz(row.getCommissionAmount()));
        if (deduction.compareTo(grossIncome) > 0) {
            throw new IllegalArgumentException("Khoản giảm trừ (" + deduction + " đ) vượt quá tổng thu nhập Gross (" + grossIncome + " đ). Không cho phép lương Net âm.");
        }
        if ((bonus.compareTo(BigDecimal.ZERO) > 0 || deduction.compareTo(BigDecimal.ZERO) > 0)
                && (dto.getNote() == null || dto.getNote().trim().isEmpty())) {
            throw new IllegalArgumentException("Bắt buộc nhập lý do/ghi chú khi điều chỉnh thưởng hoặc giảm trừ lương.");
        }

        BigDecimal netSalary = grossIncome.subtract(deduction).max(BigDecimal.ZERO);
        row.setGrossIncome(grossIncome);
        row.setNetSalary(netSalary);
        row.setNotes(dto.getNote() != null ? dto.getNote().trim() : null);

        Map<Long, BigDecimal> reservedOthers = collectReservedAdvanceAmounts(row.getPayrollId());
        List<PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot> allocs = new ArrayList<>();
        BigDecimal allocatedAdvance = reserveAdvanceSnapshots(row.getStaff().getStaffId(), netSalary, reservedOthers, allocs);
        BigDecimal remainingPayable = netSalary.subtract(allocatedAdvance).max(BigDecimal.ZERO);

        vo.setBonusAmount(bonus);
        vo.setDeductionAmount(deduction);
        vo.setAdvanceAllocatedAmount(allocatedAdvance);
        vo.setRemainingPayable(remainingPayable);
        vo.setAdvanceAllocations(allocs);
        row.setCalculationBreakdown(vo);

        Payroll saved = payrollRepository.save(row);
        List<Payroll> siblings = payrollRepository.findByBranchAndPeriodCodeWithDetails(
                saved.getBranch().getBranchId(), saved.getPeriodCode());
        return toItemView(saved, toPeriodView(siblings));
    }

    @Override
    public void recalculateDraftItemAfterCommissionChange(Long payrollItemId) {
        if (payrollItemId == null) return;
        Payroll row = payrollRepository.findByIdForUpdate(payrollItemId).orElse(null);
        if (row == null || resolveWorkflowStatus(row) != PayrollStatus.DRAFT) return;

        PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
        LocalDate start = LocalDate.of(resolveYear(row), resolveMonth(row), 1);
        LocalDateTime startDt = start.atStartOfDay();
        LocalDateTime endDt = start.plusMonths(1).atStartOfDay();

        BigDecimal newCommission = BigDecimal.ZERO;
        List<Long> commIds = new ArrayList<>();
        if (serviceCommissionRepository != null && row.getStaff() != null) {
            List<ServiceCommission> comms = serviceCommissionRepository.findPendingUnboundCommissionsForStaffInPeriodForUpdate(
                    row.getStaff().getStaffId(), startDt, endDt);
            if (comms != null) {
                for (ServiceCommission sc : comms) {
                    if (sc.getStatus() == CommissionStatus.PENDING
                            && (sc.getPerformedService() == null || sc.getPerformedService().getStatus() == PerformedServiceStatus.COMPLETED)
                            && sc.getCommissionAmount() != null) {
                        newCommission = newCommission.add(sc.getCommissionAmount());
                        if (sc.getCommissionId() != null) commIds.add(sc.getCommissionId());
                    }
                }
            }
        }
        row.setCommissionAmount(newCommission);
        BigDecimal grossIncome = nz(row.getBaseSalarySnapshot())
                .add(nz(vo.getAllowanceAmount()))
                .add(nz(vo.getBonusAmount()))
                .add(newCommission);
        BigDecimal netSalary = grossIncome.subtract(nz(vo.getDeductionAmount())).max(BigDecimal.ZERO);
        row.setGrossIncome(grossIncome);
        row.setNetSalary(netSalary);

        Map<Long, BigDecimal> reservedOthers = collectReservedAdvanceAmounts(row.getPayrollId());
        List<PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot> allocs = new ArrayList<>();
        BigDecimal allocatedAdvance = reserveAdvanceSnapshots(row.getStaff().getStaffId(), netSalary, reservedOthers, allocs);
        vo.setAdvanceAllocatedAmount(allocatedAdvance);
        vo.setRemainingPayable(netSalary.subtract(allocatedAdvance).max(BigDecimal.ZERO));
        vo.setCommissionIds(commIds);
        vo.setAdvanceAllocations(allocs);
        row.setCalculationBreakdown(vo);
        payrollRepository.save(row);
    }

    @Override
    public PayrollPeriodView recalculatePeriod(Long periodId, Long currentUserId) {
        requirePayrollPermission(currentUserId);
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        Long branchId = anchor.getBranch().getBranchId();
        String periodCode = anchor.getPeriodCode();
        validateBranchAccess(branchId, currentUserId);

        List<Payroll> oldRows = payrollRepository.lockByBranchAndPeriodCode(branchId, periodCode);
        if (oldRows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId);
        if (resolveWorkflowStatus(oldRows.get(0)) != PayrollStatus.DRAFT) {
            throw new IllegalStateException("Chỉ có thể tính toán lại khi kỳ lương ở trạng thái Nháp (DRAFT)");
        }

        PayrollCalculationBreakdownVO firstVo = ensureBreakdown(oldRows.get(0));
        String periodName = firstVo.getPeriodName();
        int month = resolveMonth(oldRows.get(0));
        int year = resolveYear(oldRows.get(0));
        Branch branch = oldRows.get(0).getBranch();

        Map<Long, ManualAdjustment> preserved = new HashMap<>();
        for (Payroll old : oldRows) {
            PayrollCalculationBreakdownVO vo = ensureBreakdown(old);
            preserved.put(old.getStaff().getStaffId(),
                    new ManualAdjustment(nz(vo.getBonusAmount()), nz(vo.getDeductionAmount()), old.getNotes()));
        }

        payrollRepository.deleteAll(oldRows);
        payrollRepository.flush();

        List<Payroll> rebuilt = populatePeriodRows(branch, periodCode, month, year, periodName, preserved);
        return toPeriodView(rebuilt);
    }

    @Override
    public PayrollPeriodView submitPeriod(Long periodId, Long currentUserId) {
        requirePayrollPermission(currentUserId);
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);

        List<Payroll> rows = payrollRepository.lockByBranchAndPeriodCode(anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty()) throw new IllegalStateException("Bảng lương chưa có nhân viên nào. Không thể trình duyệt.");
        if (resolveWorkflowStatus(rows.get(0)) != PayrollStatus.DRAFT) {
            throw new IllegalStateException("Kỳ lương không ở trạng thái Nháp (DRAFT)");
        }

        StaffProfile submitter = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        for (Payroll row : rows) {
            row.setPeriodStatus(PayrollPeriodStatus.CONFIRMED);
            PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
            vo.setWorkflowStatus(PayrollStatus.SUBMITTED.name());
            vo.setSubmittedByStaffId(submitter != null ? submitter.getStaffId() : null);
            vo.setSubmittedAt(now);
            vo.setRejectionReason(null);
            row.setCalculationBreakdown(vo);
        }
        payrollRepository.saveAll(rows);
        return toPeriodView(rows);
    }

    @Override
    public PayrollPeriodView approvePeriod(Long periodId, Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_PAYROLL"))) {
            throw new AccessDeniedException("Bạn không có quyền phê duyệt bảng lương");
        }
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        List<Payroll> rows = payrollRepository.lockByBranchAndPeriodCode(anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty() || resolveWorkflowStatus(rows.get(0)) != PayrollStatus.SUBMITTED) {
            throw new IllegalStateException("Kỳ lương phải ở trạng thái Chờ duyệt (SUBMITTED) mới có thể phê duyệt");
        }

        User approverUser = userRepository.findById(currentUserId).orElse(null);
        StaffProfile approverStaff = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);
        LocalDateTime now = LocalDateTime.now();

        for (Payroll row : rows) {
            row.setPeriodStatus(PayrollPeriodStatus.CONFIRMED);
            row.setApprovedBy(approverUser);
            PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
            vo.setWorkflowStatus(PayrollStatus.APPROVED.name());
            vo.setApprovedByStaffId(approverStaff != null ? approverStaff.getStaffId() : null);
            vo.setApprovedAt(now);
            vo.setRejectionReason(null);
            row.setCalculationBreakdown(vo);
        }
        payrollRepository.saveAll(rows);
        return toPeriodView(rows);
    }

    @Override
    public PayrollPeriodView rejectPeriod(Long periodId, String reason, Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_PAYROLL"))) {
            throw new AccessDeniedException("Bạn không có quyền từ chối duyệt bảng lương");
        }
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        List<Payroll> rows = payrollRepository.lockByBranchAndPeriodCode(anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId);

        PayrollStatus currentStatus = resolveWorkflowStatus(rows.get(0));
        if (currentStatus == PayrollStatus.PAID) {
            throw new IllegalStateException("Kỳ lương đã được chi trả (PAID), không thể từ chối hoặc trả về sửa đổi");
        }
        if (currentStatus != PayrollStatus.SUBMITTED && currentStatus != PayrollStatus.APPROVED) {
            throw new IllegalStateException("Chỉ có thể từ chối hoặc trả về sửa đổi đối với kỳ lương ở trạng thái Chờ duyệt (SUBMITTED) hoặc Đã duyệt (APPROVED)");
        }

        String finalReason = reason != null ? reason.trim() : "Quản trị viên từ chối phê duyệt";
        for (Payroll row : rows) {
            row.setPeriodStatus(PayrollPeriodStatus.DRAFT);
            row.setApprovedBy(null);
            PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
            vo.setWorkflowStatus(PayrollStatus.DRAFT.name());
            vo.setApprovedByStaffId(null);
            vo.setApprovedAt(null);
            vo.setRejectionReason(finalReason);
            row.setCalculationBreakdown(vo);
        }
        payrollRepository.saveAll(rows);
        return toPeriodView(rows);
    }

    @Override
    public PayrollPeriodView payPeriod(Long periodId, RefundMethod paymentMethod, String paymentReference, Long currentUserId) {
        if (currentUserId == null) throw new AccessDeniedException("Người dùng chưa đăng nhập");
        requirePayrollPermission(currentUserId);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);

        List<Payroll> rows = payrollRepository.lockByBranchAndPeriodCode(anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty()) throw new IllegalStateException("Bảng lương không có dòng dữ liệu nào");

        PayrollStatus status = resolveWorkflowStatus(rows.get(0));
        if (status == PayrollStatus.PAID) throw new IllegalStateException("Kỳ lương này đã được chi trả (PAID).");
        if (status != PayrollStatus.APPROVED) throw new IllegalStateException("Kỳ lương phải được phê duyệt (APPROVED) trước khi chi trả");

        // Khóa và tất toán các phiếu tạm ứng liên quan theo thứ tự ID tăng dần
        Map<Long, BigDecimal> totalNeededByAdvance = new LinkedHashMap<>();
        List<Long> allCommissionIds = new ArrayList<>();
        for (Payroll row : rows) {
            PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
            if (vo.getAdvanceAllocations() != null) {
                for (PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot a : vo.getAdvanceAllocations()) {
                    if (a.getAdvanceId() != null && a.getAllocatedAmount() != null && a.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
                        totalNeededByAdvance.merge(a.getAdvanceId(), a.getAllocatedAmount(), BigDecimal::add);
                    }
                }
            }
            if (vo.getCommissionIds() != null) {
                allCommissionIds.addAll(vo.getCommissionIds());
            }
        }

        List<Long> sortedAdvIds = totalNeededByAdvance.keySet().stream().sorted().toList();
        Map<Long, FinancialTransaction> lockedAdvances = new HashMap<>();
        for (Long advId : sortedAdvIds) {
            FinancialTransaction adv = financialTransactionRepository.findByIdForUpdate(advId)
                    .orElseThrow(() -> new IllegalStateException("Không tìm thấy phiếu tạm ứng ID: " + advId));
            BigDecimal needed = totalNeededByAdvance.get(advId);
            if (adv.getRemainingAmount().compareTo(needed) < 0) {
                throw new IllegalStateException("Khoản tạm ứng (" + adv.getAdvanceCode() + ") không đủ số dư để cấn trừ.");
            }
            lockedAdvances.put(advId, adv);
        }
        LocalDateTime settleTime = LocalDateTime.now();
        for (Long advId : sortedAdvIds) {
            FinancialTransaction adv = lockedAdvances.get(advId);
            BigDecimal needed = totalNeededByAdvance.get(advId);
            adv.setAllocatedAmount(adv.getAllocatedAmount().add(needed));
            adv.setRemainingAmount(adv.getRemainingAmount().subtract(needed));
            if (adv.getRemainingAmount().compareTo(BigDecimal.ZERO) == 0) {
                adv.setStatus(FinancialTxStatus.SETTLED);
            }
            adv.getAllocationsSafe().add(com.cvdcms.entity.vo.FinancialTxAllocationVO.builder()
                    .payrollId(anchor.getPayrollId())
                    .amount(needed)
                    .status(AdvanceAllocationStatus.SETTLED.name())
                    .notes("Cấn trừ vào kỳ lương " + anchor.getPeriodCode())
                    .createdAt(settleTime)
                    .build());
            financialTransactionRepository.save(adv);
        }

        StaffProfile payerStaff = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);
        RefundMethod method = paymentMethod != null ? paymentMethod : RefundMethod.BANK_TRANSFER;
        String ref = paymentReference != null ? paymentReference.trim() : null;
        LocalDateTime now = LocalDateTime.now();

        for (Payroll row : rows) {
            row.setPeriodStatus(PayrollPeriodStatus.LOCKED);
            row.setPaymentStatus(PayrollItemStatus.PAID.name());
            PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
            vo.setWorkflowStatus(PayrollStatus.PAID.name());
            vo.setPaidByStaffId(payerStaff != null ? payerStaff.getStaffId() : null);
            vo.setPaidAt(now);
            vo.setPaymentMethod(method.name());
            vo.setPaymentReference(ref);
            if (vo.getAdvanceAllocations() != null) {
                for (PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot a : vo.getAdvanceAllocations()) {
                    a.setStatus(AdvanceAllocationStatus.SETTLED.name());
                }
            }
            row.setCalculationBreakdown(vo);
        }
        payrollRepository.saveAll(rows);

        if (serviceCommissionRepository != null && !allCommissionIds.isEmpty()) {
            List<ServiceCommission> comms = serviceCommissionRepository.findAllById(allCommissionIds);
            for (ServiceCommission sc : comms) {
                if (sc.getStatus() == CommissionStatus.PENDING) {
                    sc.setStatus(CommissionStatus.PAID);
                }
            }
            serviceCommissionRepository.saveAll(comms);
        }

        PayrollPeriodView paidView = toPeriodView(rows);
        if (paidView.getTotalRemainingPayable().compareTo(BigDecimal.ZERO) > 0) {
            FinancialTransaction expense = new FinancialTransaction();
            expense.setDirection(FinancialDirection.OUT);
            expense.setTxCategory(FinancialTxCategory.PAYROLL_PAYOUT);
            expense.setStatus(FinancialTxStatus.COMPLETED);
            expense.setExpenseCode("CP" + LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
            expense.setBranch(paidView.getBranch());
            expense.setPayroll(rows.get(0));
            expense.setCategory("Chi trả lương nhân viên");
            expense.setAmount(paidView.getTotalRemainingPayable());
            expense.setExpenseDate(LocalDate.now());
            expense.setTransactedAt(now);
            expense.setRecipientName("Toàn thể nhân sự - Kỳ " + paidView.getMonth() + "/" + paidView.getYear());
            expense.setPaymentMethod(method);
            expense.setSourceType(ExpenseSourceType.PAYROLL);
            expense.setPayrollPeriodId(paidView.getPeriodId());
            expense.setPayrollMonth(Payroll.formatPeriodCode(paidView.getYear(), paidView.getMonth()));
            expense.setDescription("Thực chi trả bảng lương: " + paidView.getPeriodName()
                    + " (Tổng Gross: " + paidView.getTotalGrossSalary() + " VNĐ, Đã cấn trừ tạm ứng: "
                    + paidView.getTotalAdvanceAllocated() + " VNĐ, Thực chi: " + paidView.getTotalRemainingPayable() + " VNĐ)");
            expense.setCreatedBy(currentUser);
            expense.setIsCancelled(false);
            financialTransactionRepository.save(expense);
        }

        return paidView;
    }

    @Override
    public void deleteDraftPeriod(Long periodId, Long currentUserId) {
        requirePayrollPermission(currentUserId);
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);
        List<Payroll> rows = payrollRepository.lockByBranchAndPeriodCode(anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty()) return;
        if (resolveWorkflowStatus(rows.get(0)) != PayrollStatus.DRAFT) {
            throw new IllegalStateException("Chỉ có thể xóa kỳ lương ở trạng thái Nháp (DRAFT)");
        }
        payrollRepository.deleteAll(rows);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceCommission> getLateUnboundCommissionsForPeriod(Long periodId, Long currentUserId) {
        if (serviceCommissionRepository == null) return Collections.emptyList();
        Payroll anchor = payrollRepository.findWithDetailsById(periodId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kỳ lương: " + periodId));
        validateBranchAccess(anchor.getBranch().getBranchId(), currentUserId);
        List<Payroll> rows = payrollRepository.findByBranchAndPeriodCodeWithDetails(
                anchor.getBranch().getBranchId(), anchor.getPeriodCode());
        if (rows.isEmpty()) return Collections.emptyList();

        List<Long> staffIds = rows.stream()
                .map(r -> r.getStaff() != null ? r.getStaff().getStaffId() : null)
                .filter(Objects::nonNull).distinct().toList();
        Set<Long> boundIds = rows.stream()
                .map(r -> ensureBreakdown(r).getCommissionIds())
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .collect(Collectors.toSet());

        LocalDate start = LocalDate.of(resolveYear(anchor), resolveMonth(anchor), 1);
        List<ServiceCommission> unbound = serviceCommissionRepository.findUnboundPendingCommissionsForStaffListInPeriod(
                staffIds, start.atStartOfDay(), start.plusMonths(1).atStartOfDay());
        if (unbound == null) return Collections.emptyList();
        return unbound.stream().filter(sc -> !boundIds.contains(sc.getCommissionId())).toList();
    }

    // ===================== HELPERS =====================

    private Map<Long, BigDecimal> collectReservedAdvanceAmounts(Long excludePayrollId) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (Payroll p : payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.DRAFT)) {
            if (excludePayrollId != null && excludePayrollId.equals(p.getPayrollId())) continue;
            accumulateReserved(p, map);
        }
        for (Payroll p : payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.CONFIRMED)) {
            if (excludePayrollId != null && excludePayrollId.equals(p.getPayrollId())) continue;
            accumulateReserved(p, map);
        }
        return map;
    }

    private void accumulateReserved(Payroll p, Map<Long, BigDecimal> map) {
        PayrollCalculationBreakdownVO vo = p.getCalculationBreakdown();
        if (vo == null || vo.getAdvanceAllocations() == null) return;
        for (PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot a : vo.getAdvanceAllocations()) {
            if (a.getAdvanceId() != null && a.getAllocatedAmount() != null
                    && AdvanceAllocationStatus.RESERVED.name().equalsIgnoreCase(a.getStatus())) {
                map.merge(a.getAdvanceId(), a.getAllocatedAmount(), BigDecimal::add);
            }
        }
    }

    private BigDecimal reserveAdvanceSnapshots(
            Long staffId, BigDecimal netSalary,
            Map<Long, BigDecimal> reservedByAdvanceId,
            List<PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot> outAllocations) {
        if (netSalary.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        List<FinancialTransaction> paidAdvances = financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(staffId);
        if (paidAdvances == null || paidAdvances.isEmpty()) return BigDecimal.ZERO;

        List<FinancialTransaction> sorted = paidAdvances.stream()
                .filter(a -> a.getRemainingAmount() != null && a.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(FinancialTransaction::getAdvanceId))
                .toList();

        BigDecimal available = netSalary;
        BigDecimal totalAllocated = BigDecimal.ZERO;
        for (FinancialTransaction adv : sorted) {
            if (available.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal reservedElsewhere = reservedByAdvanceId.getOrDefault(adv.getAdvanceId(), BigDecimal.ZERO);
            BigDecimal effectiveRemaining = adv.getRemainingAmount().subtract(reservedElsewhere).max(BigDecimal.ZERO);
            if (effectiveRemaining.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal canAllocate = available.min(effectiveRemaining);
                outAllocations.add(PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot.builder()
                        .advanceId(adv.getAdvanceId())
                        .allocatedAmount(canAllocate)
                        .status(AdvanceAllocationStatus.RESERVED.name())
                        .build());
                reservedByAdvanceId.merge(adv.getAdvanceId(), canAllocate, BigDecimal::add);
                totalAllocated = totalAllocated.add(canAllocate);
                available = available.subtract(canAllocate);
            }
        }
        return totalAllocated;
    }

    private BigDecimal resolveActualWorkDays(Long staffId, LocalDate startDate, LocalDate endDate) {
        if (staffShiftRepository == null || staffId == null || startDate == null || endDate == null) {
            return BigDecimal.ZERO;
        }
        List<StaffShift> shifts = staffShiftRepository.findByStaff_StaffIdAndShiftDateBetween(staffId, startDate, endDate);
        if (shifts == null || shifts.isEmpty()) return BigDecimal.ZERO;
        long workedDays = shifts.stream()
                .filter(s -> s.getActualCheckIn() != null
                        || "ON_TIME".equalsIgnoreCase(s.getAttendanceStatus())
                        || "LATE".equalsIgnoreCase(s.getAttendanceStatus())
                        || "EARLY_LEAVE".equalsIgnoreCase(s.getAttendanceStatus()))
                .map(StaffShift::getShiftDate)
                .distinct()
                .count();
        return BigDecimal.valueOf(workedDays);
    }

    private PayrollPeriodView toPeriodView(List<Payroll> rows) {
        Payroll first = rows.get(0);
        PayrollCalculationBreakdownVO firstVo = ensureBreakdown(first);
        PayrollPeriodView period = new PayrollPeriodView();
        Long minId = rows.stream().map(Payroll::getPayrollId).filter(Objects::nonNull).min(Long::compareTo).orElse(first.getPayrollId());
        period.setPeriodId(minId);
        period.setBranch(first.getBranch());
        period.setMonth(resolveMonth(first));
        period.setYear(resolveYear(first));
        period.setPeriodName(firstVo.getPeriodName() != null && !firstVo.getPeriodName().isBlank()
                ? firstVo.getPeriodName()
                : "Bảng lương tháng " + period.getMonth() + "/" + period.getYear()
                + (first.getBranch() != null ? " - " + first.getBranch().getBranchName() : ""));
        period.setStatus(resolveWorkflowStatus(first));
        period.setSubmittedAt(firstVo.getSubmittedAt());
        period.setApprovedAt(firstVo.getApprovedAt());
        period.setRejectionReason(firstVo.getRejectionReason());
        period.setPaidAt(firstVo.getPaidAt());
        period.setPaymentReference(firstVo.getPaymentReference());
        period.setCreatedAt(first.getCreatedAt());
        if (firstVo.getPaymentMethod() != null) {
            try {
                period.setPaymentMethod(RefundMethod.valueOf(firstVo.getPaymentMethod()));
            } catch (IllegalArgumentException ignored) {
            }
        }

        BigDecimal totalSalary = BigDecimal.ZERO;
        BigDecimal totalBase = BigDecimal.ZERO;
        BigDecimal totalAllow = BigDecimal.ZERO;
        BigDecimal totalBonus = BigDecimal.ZERO;
        BigDecimal totalComm = BigDecimal.ZERO;
        BigDecimal totalDeduct = BigDecimal.ZERO;
        BigDecimal totalAdv = BigDecimal.ZERO;
        BigDecimal totalRem = BigDecimal.ZERO;
        BigDecimal totalGross = BigDecimal.ZERO;

        for (Payroll r : rows) {
            PayrollCalculationBreakdownVO vo = ensureBreakdown(r);
            totalSalary = totalSalary.add(nz(r.getNetSalary()));
            totalBase = totalBase.add(nz(r.getBaseSalarySnapshot()));
            totalAllow = totalAllow.add(nz(vo.getAllowanceAmount()));
            totalBonus = totalBonus.add(nz(vo.getBonusAmount()));
            totalComm = totalComm.add(nz(r.getCommissionAmount()));
            totalDeduct = totalDeduct.add(nz(vo.getDeductionAmount()));
            totalAdv = totalAdv.add(nz(vo.getAdvanceAllocatedAmount()));
            totalRem = totalRem.add(vo.getRemainingPayable() != null ? vo.getRemainingPayable() : nz(r.getNetSalary()));
            totalGross = totalGross.add(nz(r.getGrossIncome()));
        }

        period.setTotalSalary(totalSalary);
        period.setTotalBaseSalary(totalBase);
        period.setTotalAllowance(totalAllow);
        period.setTotalBonus(totalBonus);
        period.setTotalCommission(totalComm);
        period.setTotalDeduction(totalDeduct);
        period.setTotalAdvanceAllocated(totalAdv);
        period.setTotalRemainingPayable(totalRem);
        period.setTotalGrossSalary(totalGross);
        period.setTotalInsuranceEmployee(BigDecimal.ZERO);
        period.setTotalInsuranceEmployer(BigDecimal.ZERO);
        period.setTotalPitAmount(BigDecimal.ZERO);
        return period;
    }

    private PayrollItemView toItemView(Payroll row, PayrollPeriodView periodView) {
        PayrollCalculationBreakdownVO vo = ensureBreakdown(row);
        PayrollItemView item = new PayrollItemView();
        item.setItemId(row.getPayrollId());
        item.setPayrollPeriod(periodView);
        item.setStaff(row.getStaff());
        item.setPeriodMonth(periodView.getMonth());
        item.setPeriodYear(periodView.getYear());
        item.setBaseSalary(nz(row.getBaseSalarySnapshot()));
        item.setActualBaseSalary(nz(row.getBaseSalarySnapshot()));
        item.setActualWorkDays(nz(row.getWorkingDays()));
        item.setTotalAllowance(nz(vo.getAllowanceAmount()));
        item.setBonusAmount(nz(vo.getBonusAmount()));
        item.setTotalCommission(nz(row.getCommissionAmount()));
        item.setGrossSalary(nz(row.getGrossIncome()));
        item.setDeductionAmount(nz(vo.getDeductionAmount()));
        item.setNetSalary(nz(row.getNetSalary()));
        item.setAdvanceAllocatedAmount(nz(vo.getAdvanceAllocatedAmount()));
        item.setRemainingPayable(vo.getRemainingPayable() != null ? vo.getRemainingPayable() : nz(row.getNetSalary()));
        item.setPaymentStatus("PAID".equalsIgnoreCase(row.getPaymentStatus()) ? PayrollItemStatus.PAID : PayrollItemStatus.UNPAID);
        item.setNote(row.getNotes());
        item.setNonTaxableIncome(BigDecimal.ZERO);
        item.setInsuranceEmployeeDeduction(BigDecimal.ZERO);
        item.setInsuranceEmployerAmount(BigDecimal.ZERO);
        item.setInsuranceParticipationStatus(InsuranceParticipationStatus.EXEMPT);
        item.setPersonalDeductionAmount(BigDecimal.ZERO);
        item.setDependentDeductionAmount(BigDecimal.ZERO);
        item.setTaxableIncome(BigDecimal.ZERO);
        item.setAssessableIncome(BigDecimal.ZERO);
        item.setPitAmount(BigDecimal.ZERO);
        return item;
    }

    private static PayrollCalculationBreakdownVO ensureBreakdown(Payroll row) {
        if (row.getCalculationBreakdown() != null) {
            return row.getCalculationBreakdown();
        }
        return PayrollCalculationBreakdownVO.builder().build();
    }

    private static PayrollStatus resolveWorkflowStatus(Payroll row) {
        if (row.getCalculationBreakdown() != null && row.getCalculationBreakdown().getWorkflowStatus() != null) {
            try {
                return PayrollStatus.valueOf(row.getCalculationBreakdown().getWorkflowStatus().trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (row.getPeriodStatus() == PayrollPeriodStatus.LOCKED || "PAID".equalsIgnoreCase(row.getPaymentStatus())) {
            return PayrollStatus.PAID;
        }
        if (row.getPeriodStatus() == PayrollPeriodStatus.CONFIRMED) {
            return row.getApprovedBy() != null ? PayrollStatus.APPROVED : PayrollStatus.SUBMITTED;
        }
        return PayrollStatus.DRAFT;
    }

    private static int resolveYear(Payroll row) {
        if (row.getCalculationBreakdown() != null && row.getCalculationBreakdown().getYear() != null) {
            return row.getCalculationBreakdown().getYear();
        }
        if (row.getPeriodCode() != null && row.getPeriodCode().contains("-")) {
            try {
                return Integer.parseInt(row.getPeriodCode().split("-")[0]);
            } catch (NumberFormatException ignored) {
            }
        }
        return LocalDate.now().getYear();
    }

    private static int resolveMonth(Payroll row) {
        if (row.getCalculationBreakdown() != null && row.getCalculationBreakdown().getMonth() != null) {
            return row.getCalculationBreakdown().getMonth();
        }
        if (row.getPeriodCode() != null && row.getPeriodCode().contains("-")) {
            try {
                return Integer.parseInt(row.getPeriodCode().split("-")[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        return LocalDate.now().getMonthValue();
    }

    private static BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private void requirePayrollPermission(Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_PAYROLL"))) {
            throw new AccessDeniedException("Bạn không có quyền quản lý bảng lương (FINANCE_PAYROLL)");
        }
    }

    private void validateBranchAccess(Long branchId, Long currentUserId) {
        if (currentUserId == null) throw new AccessDeniedException("Người dùng chưa đăng nhập");
        if (userRepository.hasActiveAdminRole(currentUserId)) return;
        Set<Long> activeBranches = staffProfileRepository != null
                ? staffProfileRepository.findByUser_UserId(currentUserId)
                        .map(StaffProfile::getActiveBranchIds)
                        .orElse(Collections.emptySet())
                : Collections.emptySet();
        boolean hasAssignment = activeBranches.contains(branchId);
        if (!hasAssignment) {
            boolean matchesUserBranch = activeBranches.isEmpty()
                    && userRepository.findById(currentUserId).map(u -> u.getBranch() != null && branchId.equals(u.getBranch().getBranchId())).orElse(false);
            if (!matchesUserBranch) {
                throw new AccessDeniedException("Bạn không có quyền truy cập dữ liệu của chi nhánh này");
            }
        }
    }
}
