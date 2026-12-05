package com.cvdcms.service.impl;

import com.cvdcms.DTO.SalaryAdvanceRequestDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.SalaryAdvanceService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * [Phân hệ]: Tài chính - Tạm ứng lương nhân viên
 * [Vai trò]: Triển khai quy trình nghiệp vụ đề nghị, phê duyệt, từ chối và giải ngân tạm ứng lương trên bảng {@code financial_transactions} (tự động phát sinh phiếu chi vận hành khi chi tiền).
 */
@Service
@Transactional
public class SalaryAdvanceServiceImpl implements SalaryAdvanceService {

    private final FinancialTransactionRepository financialTransactionRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public SalaryAdvanceServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            StaffProfileRepository staffProfileRepository,
            BranchRepository branchRepository,
            UserRepository userRepository
    ) {
        this.financialTransactionRepository = financialTransactionRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialTransaction> getAdvances(
            Long branchId,
            List<Long> allowedBranchIds,
            SalaryAdvanceStatus status,
            Long staffId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String keyword,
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

        FinancialTxStatus txStatus = FinancialTxStatus.fromSalaryAdvanceStatus(status);
        List<FinancialTransaction> all = financialTransactionRepository.findSalaryAdvancesFiltered(
                targetBranchIds, txStatus, staffId, startDate, endDate);

        String kw = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        List<FinancialTransaction> filtered = all == null ? Collections.emptyList() : all.stream()
                .filter(a -> {
                    if (kw == null) return true;
                    return containsIgnoreCase(a.getAdvanceCode(), kw)
                            || (a.getStaff() != null && (containsIgnoreCase(a.getStaff().getFullName(), kw)
                                    || containsIgnoreCase(a.getStaff().getStaffCode(), kw)))
                            || containsIgnoreCase(a.getReason(), kw)
                            || containsIgnoreCase(a.getNotes(), kw);
                })
                .toList();

        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtered);
        }
        int start = (int) pageable.getOffset();
        if (start >= filtered.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, filtered.size());
        }
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        return new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialTransaction getAdvanceDetail(Long advanceId, Long currentUserId) {
        FinancialTransaction advance = financialTransactionRepository.findWithDetailsById(advanceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn tạm ứng: " + advanceId));

        if (currentUserId != null && !userRepository.isSystemAdmin(currentUserId)) {
            validateBranchAccess(advance.getBranch().getBranchId(), currentUserId);
        }

        return advance;
    }

    @Override
    public FinancialTransaction createAdvanceRequest(SalaryAdvanceRequestDTO dto, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        if (!Boolean.TRUE.equals(currentUser.getIsActive()) || !"ACTIVE".equalsIgnoreCase(currentUser.getStatus())) {
            throw new AccessDeniedException("Tài khoản người dùng đã bị vô hiệu hóa");
        }

        StaffProfile staff = staffProfileRepository.findById(dto.getStaffId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân viên"));

        if (staff.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Nhân viên " + staff.getFullName() + " hiện không ở trạng thái hoạt động (ACTIVE)");
        }

        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.valueOf(1000)) < 0) {
            throw new IllegalArgumentException("Số tiền tạm ứng tối thiểu là 1.000 VNĐ");
        }
        if (dto.getReason() == null || dto.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Lý do tạm ứng không được để trống");
        }

        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh"));

        validateBranchAccess(branch.getBranchId(), currentUserId);

        boolean hasAssignment = staff.getActiveBranchIds().contains(branch.getBranchId());
        if (!hasAssignment) {
            throw new IllegalArgumentException("Nhân viên " + staff.getFullName() + " không có phân công hoạt động tại chi nhánh " + branch.getBranchName());
        }

        FinancialTransaction advance = new FinancialTransaction();
        advance.setDirection(FinancialDirection.OUT);
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceCode("TU" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        advance.setTransactedAt(LocalDateTime.now());
        advance.setStaff(staff);
        advance.setBranch(branch);
        advance.setAmount(dto.getAmount());
        advance.setReason(dto.getReason().trim());
        advance.setPaymentMethod(dto.getPaymentMethod() != null ? dto.getPaymentMethod() : RefundMethod.BANK_TRANSFER);
        advance.setStatus(FinancialTxStatus.PENDING);
        advance.setAllocatedAmount(BigDecimal.ZERO);
        advance.setRemainingAmount(dto.getAmount());
        advance.setCreatedBy(currentUser);
        advance.setNotes(dto.getNotes() != null ? dto.getNotes().trim() : null);

        return financialTransactionRepository.save(advance);
    }

    @Override
    public FinancialTransaction approveAdvance(Long advanceId, Long approverUserId) {
        if (approverUserId == null || (!userRepository.hasActiveAdminRole(approverUserId)
                && !userRepository.hasActivePermission(approverUserId, "FINANCE_PAYROLL_ADVANCES"))) {
            throw new AccessDeniedException("Bạn không có quyền duyệt đơn tạm ứng lương");
        }

        FinancialTransaction advance = financialTransactionRepository.findByIdForUpdate(advanceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn tạm ứng: " + advanceId));

        if (advance.getStatus() != FinancialTxStatus.PENDING) {
            throw new IllegalStateException("Đơn tạm ứng không ở trạng thái chờ duyệt (PENDING)");
        }

        User approverUser = userRepository.findById(approverUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin Quản trị viên"));

        advance.setStatus(FinancialTxStatus.APPROVED);
        advance.setApprovedByUser(approverUser);
        StaffProfile approverStaff = staffProfileRepository.findByUser_UserId(approverUserId).orElse(null);
        if (approverStaff != null) {
            advance.setApprovedBy(approverStaff);
        } else {
            StaffProfile fallback = new StaffProfile();
            fallback.setFullName(approverUser.getUsername());
            advance.setApprovedBy(fallback);
        }
        advance.setApprovedAt(LocalDateTime.now());

        return financialTransactionRepository.save(advance);
    }

    @Override
    public FinancialTransaction payAdvance(Long advanceId, RefundMethod paymentMethod, Long payerUserId) {
        if (payerUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User payerUser = userRepository.findById(payerUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        if (!Boolean.TRUE.equals(payerUser.getIsActive()) || !"ACTIVE".equalsIgnoreCase(payerUser.getStatus())) {
            throw new AccessDeniedException("Tài khoản người dùng đã bị vô hiệu hóa");
        }

        FinancialTransaction advance = financialTransactionRepository.findByIdForUpdate(advanceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn tạm ứng: " + advanceId));

        validateBranchAccess(advance.getBranch().getBranchId(), payerUserId);

        if (advance.getStatus() != FinancialTxStatus.APPROVED) {
            throw new IllegalStateException("Đơn tạm ứng phải được duyệt (APPROVED) trước khi chi tiền");
        }

        if (paymentMethod != null) {
            advance.setPaymentMethod(paymentMethod);
        }
        advance.setStatus(FinancialTxStatus.PAID);
        advance.setPaidAt(LocalDateTime.now());
        advance.setAllocatedAmount(BigDecimal.ZERO);
        advance.setRemainingAmount(advance.getAmount());

        FinancialTransaction savedAdvance = financialTransactionRepository.save(advance);
        if (savedAdvance == null) {
            savedAdvance = advance;
        }

        Long savedAdvanceId = savedAdvance.getAdvanceId();
        List<FinancialTransaction> branchExpenses = savedAdvance.getBranch() != null
                ? financialTransactionRepository.findOperatingExpensesByBranches(List.of(savedAdvance.getBranch().getBranchId()))
                : Collections.emptyList();
        boolean expenseExists = savedAdvanceId != null && branchExpenses != null && branchExpenses.stream()
                .anyMatch(e -> savedAdvanceId.equals(e.getSalaryAdvanceTxId()));

        if (!expenseExists) {
            FinancialTransaction expense = new FinancialTransaction();
            expense.setDirection(FinancialDirection.OUT);
            expense.setTxCategory(FinancialTxCategory.OPERATING_EXPENSE);
            expense.setStatus(FinancialTxStatus.COMPLETED);
            expense.setExpenseCode("CP" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
            expense.setBranch(savedAdvance.getBranch());
            expense.setCategory("Tạm ứng lương");
            expense.setAmount(savedAdvance.getAmount());
            expense.setExpenseDate(LocalDate.now());
            expense.setTransactedAt(LocalDateTime.now());
            expense.setRecipientName(savedAdvance.getStaff().getFullName());
            expense.setPaymentMethod(savedAdvance.getRefundMethod());
            expense.setSourceType(ExpenseSourceType.SALARY_ADVANCE);
            expense.setSalaryAdvanceTxId(savedAdvanceId);
            expense.setDescription("Chi tạm ứng lương cho " + savedAdvance.getStaff().getFullName()
                    + " (" + savedAdvance.getAdvanceCode() + ") - Lý do: " + savedAdvance.getReason());
            expense.setCreatedBy(payerUser);
            expense.setIsCancelled(false);
            financialTransactionRepository.save(expense);
        }

        return savedAdvance;
    }

    @Override
    public FinancialTransaction rejectAdvance(Long advanceId, String reason, Long rejecterUserId) {
        if (rejecterUserId == null || (!userRepository.hasActiveAdminRole(rejecterUserId)
                && !userRepository.hasActivePermission(rejecterUserId, "FINANCE_PAYROLL_ADVANCES"))) {
            throw new AccessDeniedException("Bạn không có quyền từ chối đơn tạm ứng lương");
        }

        FinancialTransaction advance = financialTransactionRepository.findByIdForUpdate(advanceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn tạm ứng: " + advanceId));

        if (advance.getStatus() != FinancialTxStatus.PENDING) {
            throw new IllegalStateException("Chỉ có thể từ chối đơn ở trạng thái chờ duyệt (PENDING)");
        }

        advance.setStatus(FinancialTxStatus.REJECTED);
        advance.setNotes((advance.getNotes() != null ? advance.getNotes() + " | " : "") + "Từ chối: " + reason);

        return financialTransactionRepository.save(advance);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getActiveAdvancesForStaff(Long staffId) {
        List<FinancialTransaction> paid = financialTransactionRepository.findPaidSalaryAdvancesByStaff(staffId);
        if (paid == null) {
            return Collections.emptyList();
        }
        return paid.stream()
                .filter(a -> a.getRemainingAmount() != null && a.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0)
                .toList();
    }

    private boolean containsIgnoreCase(String value, String kwLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(kwLower);
    }

    private void validateBranchAccess(Long branchId, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }
        if (userRepository.isSystemAdmin(currentUserId)) {
            return;
        }
        java.util.Set<Long> activeBranches = new java.util.LinkedHashSet<>(userRepository.findManagedBranchIds(currentUserId));
        if (staffProfileRepository != null) {
            staffProfileRepository.findByUser_UserId(currentUserId)
                    .ifPresent(sp -> activeBranches.addAll(sp.getActiveBranchIds()));
        }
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
