package com.cvdcms.service.impl;

import com.cvdcms.DTO.OperatingExpenseRequestDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.ExpenseSourceType;
import com.cvdcms.entity.enums.FinancialDirection;
import com.cvdcms.entity.enums.FinancialTxCategory;
import com.cvdcms.entity.enums.FinancialTxStatus;
import com.cvdcms.entity.enums.RefundMethod;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.FinancialTransactionRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.OperatingExpenseService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * [Phân hệ]: Tài chính - Chi phí hoạt động phòng khám
 * [Vai trò]: Triển khai nghiệp vụ quản lý phiếu chi vận hành trên bảng {@code financial_transactions} (lọc, xem chi tiết, lập phiếu thủ công, cập nhật kèm audit log, hủy phiếu và tổng hợp chi phí hiệu lực).
 */
@Service
@Transactional
public class OperatingExpenseServiceImpl implements OperatingExpenseService {

    private final FinancialTransactionRepository financialTransactionRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final SystemAuditLogRepository systemAuditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public OperatingExpenseServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository,
            SystemAuditLogRepository systemAuditLogRepository
    ) {
        this.financialTransactionRepository = financialTransactionRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.userRepository = userRepository;
        this.systemAuditLogRepository = systemAuditLogRepository;
    }

    public OperatingExpenseServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository
    ) {
        this(financialTransactionRepository, branchRepository, staffProfileRepository, userRepository, null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialTransaction> getExpenses(
            Long branchId,
            List<Long> allowedBranchIds,
            String category,
            ExpenseSourceType sourceType,
            RefundMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            Boolean isCancelled,
            String keyword,
            Pageable pageable
    ) {
        List<Long> targetBranchIds = resolveTargetBranchIds(branchId, allowedBranchIds);
        if (targetBranchIds != null && targetBranchIds.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        List<FinancialTransaction> all = financialTransactionRepository.findOperatingExpensesByBranches(targetBranchIds);
        List<FinancialTransaction> filtered = filterExpenses(
                all, category, sourceType, paymentMethod, startDate, endDate, isCancelled, keyword);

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
    public FinancialTransaction getExpenseDetail(Long expenseId, Long currentUserId) {
        FinancialTransaction expense = financialTransactionRepository.findWithDetailsById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu chi với ID: " + expenseId));

        if (currentUserId != null && !userRepository.hasActiveAdminRole(currentUserId)) {
            validateBranchAccess(expense.getBranch().getBranchId(), currentUserId);
        }

        return expense;
    }

    @Override
    public FinancialTransaction createManualExpense(OperatingExpenseRequestDTO dto, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        validateBranchAccess(dto.getBranchId(), currentUserId);

        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Chi nhánh không tồn tại"));

        LocalDate expenseDate = dto.getExpenseDate() != null ? dto.getExpenseDate() : LocalDate.now();

        FinancialTransaction expense = new FinancialTransaction();
        expense.setDirection(FinancialDirection.OUT);
        expense.setTxCategory(FinancialTxCategory.OPERATING_EXPENSE);
        expense.setStatus(FinancialTxStatus.COMPLETED);
        expense.setExpenseCode("CP" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        expense.setBranch(branch);
        expense.setCategory(dto.getCategory().trim());
        expense.setAmount(dto.getAmount());
        expense.setExpenseDate(expenseDate);
        expense.setTransactedAt(expenseDate.atTime(LocalDateTime.now().toLocalTime()));
        expense.setRecipientName(dto.getRecipientName() != null ? dto.getRecipientName().trim() : null);
        expense.setPaymentMethod(dto.getPaymentMethod() != null ? dto.getPaymentMethod() : RefundMethod.BANK_TRANSFER);
        expense.setSourceType(ExpenseSourceType.MANUAL);
        expense.setDescription(dto.getDescription().trim());
        if (dto.getSignatureData() != null && !dto.getSignatureData().isBlank()) {
            expense.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    dto.getSignatureData(), "expense"));
        }
        expense.setCreatedBy(currentUser);
        expense.setIsCancelled(false);

        return financialTransactionRepository.save(expense);
    }

    @Override
    public FinancialTransaction cancelExpense(Long expenseId, String reason, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        FinancialTransaction expense = financialTransactionRepository.findById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu chi với ID: " + expenseId));

        validateBranchAccess(expense.getBranch().getBranchId(), currentUserId);

        if (expense.getSourceType() != ExpenseSourceType.MANUAL) {
            throw new IllegalStateException("Không thể hủy phiếu chi tự động từ nguồn " + expense.getSourceType()
                    + ". Phiếu chi bảng lương/tạm ứng được quản lý tập trung tại module Bảng lương.");
        }

        if (Boolean.TRUE.equals(expense.getIsCancelled())) {
            throw new IllegalStateException("Phiếu chi này đã bị hủy trước đó.");
        }

        expense.setIsCancelled(true);
        expense.setCancelledReason(reason != null ? reason.trim() : "Hủy phiếu chi");
        expense.setCancelledBy(currentUser);
        expense.setCancelledAt(LocalDateTime.now());

        return financialTransactionRepository.save(expense);
    }

    @Override
    public void cancelAutomatedPayrollExpense(Long periodId, String reason, Long currentUserId) {
        if (periodId == null) {
            return;
        }
        List<FinancialTransaction> linked = financialTransactionRepository.findByPayroll_PayrollIdAndTxCategoryIn(
                periodId, List.of(FinancialTxCategory.PAYROLL_PAYOUT, FinancialTxCategory.OPERATING_EXPENSE));
        if (linked == null || linked.isEmpty()) {
            List<FinancialTransaction> all = financialTransactionRepository.findOperatingExpensesByBranches(null);
            linked = all == null ? List.of() : all.stream()
                    .filter(e -> periodId.equals(e.getPayrollPeriodId()))
                    .toList();
        }
        User currentUser = currentUserId != null ? userRepository.findById(currentUserId).orElse(null) : null;
        for (FinancialTransaction expense : linked) {
            if (!Boolean.TRUE.equals(expense.getIsCancelled())) {
                expense.setIsCancelled(true);
                expense.setCancelledReason(reason != null ? reason.trim() : "Hủy phiếu chi do bảng lương bị từ chối/hủy");
                expense.setCancelledBy(currentUser);
                expense.setCancelledAt(LocalDateTime.now());
                financialTransactionRepository.save(expense);
            }
        }
    }

    @Override
    public FinancialTransaction updateManualExpense(Long expenseId, OperatingExpenseRequestDTO dto, String editReason, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        FinancialTransaction expense = financialTransactionRepository.findById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu chi với ID: " + expenseId));

        if (expense.getSourceType() != ExpenseSourceType.MANUAL) {
            throw new IllegalStateException("Chỉ có thể chỉnh sửa phiếu chi thủ công (MANUAL). Phiếu chi từ nguồn "
                    + expense.getSourceType() + " không được phép sửa trực tiếp.");
        }

        if (expense.getBranch() != null) {
            validateBranchAccess(expense.getBranch().getBranchId(), currentUserId);
        }

        if (Boolean.TRUE.equals(expense.getIsCancelled())) {
            throw new IllegalStateException("Không thể chỉnh sửa phiếu chi đã bị hủy.");
        }

        if (editReason == null || editReason.trim().isEmpty()) {
            throw new IllegalArgumentException("Bắt buộc nhập lý do chỉnh sửa phiếu chi.");
        }

        BigDecimal oldAmount = expense.getAmount();
        String oldCategory = expense.getCategory();
        LocalDate oldExpenseDate = expense.getExpenseDate();
        String oldRecipient = expense.getRecipientName();
        RefundMethod oldMethod = expense.getRefundMethod();
        String oldDescription = expense.getDescription();
        Long oldBranchId = expense.getBranch() != null ? expense.getBranch().getBranchId() : null;

        if (dto.getBranchId() != null && (expense.getBranch() == null || !dto.getBranchId().equals(expense.getBranch().getBranchId()))) {
            validateBranchAccess(dto.getBranchId(), currentUserId);
            Branch newBranch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Chi nhánh mới không tồn tại"));
            expense.setBranch(newBranch);
        }

        LocalDate newDate = dto.getExpenseDate() != null ? dto.getExpenseDate() : LocalDate.now();
        expense.setCategory(dto.getCategory().trim());
        expense.setAmount(dto.getAmount());
        expense.setExpenseDate(newDate);
        expense.setTransactedAt(newDate.atTime(
                expense.getTransactedAt() != null ? expense.getTransactedAt().toLocalTime() : LocalDateTime.now().toLocalTime()));
        expense.setRecipientName(dto.getRecipientName() != null ? dto.getRecipientName().trim() : null);
        expense.setPaymentMethod(dto.getPaymentMethod() != null ? dto.getPaymentMethod() : RefundMethod.BANK_TRANSFER);
        expense.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : "");
        if (dto.getSignatureData() != null && !dto.getSignatureData().isBlank()) {
            expense.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    dto.getSignatureData(), "expense"));
        }

        FinancialTransaction saved = financialTransactionRepository.save(expense);
        if (saved == null) {
            saved = expense;
        }

        if (systemAuditLogRepository != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> oldValues = new LinkedHashMap<>();
                oldValues.put("amount", oldAmount != null ? oldAmount.toString() : null);
                oldValues.put("category", oldCategory);
                oldValues.put("expenseDate", oldExpenseDate != null ? oldExpenseDate.toString() : null);
                oldValues.put("recipientName", oldRecipient);
                oldValues.put("paymentMethod", oldMethod != null ? oldMethod.name() : null);
                oldValues.put("description", oldDescription);
                oldValues.put("branchId", oldBranchId);

                Map<String, Object> newValues = new LinkedHashMap<>();
                newValues.put("amount", saved.getAmount() != null ? saved.getAmount().toString() : null);
                newValues.put("category", saved.getCategory());
                newValues.put("expenseDate", saved.getExpenseDate() != null ? saved.getExpenseDate().toString() : null);
                newValues.put("recipientName", saved.getRecipientName());
                newValues.put("paymentMethod", saved.getRefundMethod() != null ? saved.getRefundMethod().name() : null);
                newValues.put("description", saved.getDescription());
                newValues.put("branchId", saved.getBranch() != null ? saved.getBranch().getBranchId() : null);
                newValues.put("editReason", editReason.trim());

                SystemAuditLog auditLog = new SystemAuditLog();
                auditLog.setUser(currentUser);
                auditLog.setBranch(saved.getBranch());
                auditLog.setAction("UPDATE_MANUAL_EXPENSE");
                auditLog.setEntityTable("financial_transactions");
                auditLog.setEntityId(saved.getExpenseId());
                auditLog.setOldValuesJson(mapper.writeValueAsString(oldValues));
                auditLog.setNewValuesJson(mapper.writeValueAsString(newValues));
                systemAuditLogRepository.save(auditLog);
            } catch (Exception ex) {
                throw new IllegalStateException("Không thể ghi nhật ký kiểm toán cho chi phí: " + ex.getMessage(), ex);
            }
        }

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalActiveExpenses(Long branchId, List<Long> allowedBranchIds, LocalDate startDate, LocalDate endDate) {
        return getTotalActiveExpenses(branchId, allowedBranchIds, null, null, null, startDate, endDate, null);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalActiveExpenses(
            Long branchId,
            List<Long> allowedBranchIds,
            String category,
            ExpenseSourceType sourceType,
            RefundMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            String keyword
    ) {
        List<Long> targetBranchIds = resolveTargetBranchIds(branchId, allowedBranchIds);
        if (targetBranchIds != null && targetBranchIds.isEmpty()) {
            return BigDecimal.ZERO;
        }

        List<FinancialTransaction> all = financialTransactionRepository.findOperatingExpensesByBranches(targetBranchIds);
        List<FinancialTransaction> filtered = filterExpenses(
                all, category, sourceType, paymentMethod, startDate, endDate, Boolean.FALSE, keyword);

        return filtered.stream()
                .map(e -> e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public List<String> getCommonExpenseCategories() {
        return List.of(
                "Chi phí thuê mặt bằng",
                "Điện nước & Tiện ích",
                "Vật tư y tế tiêu hao ngoài kho",
                "Bảo trì thiết bị nha khoa",
                "Quảng cáo & Marketing",
                "Văn phòng phẩm & Hành chính",
                "Chi phí vận chuyển & Labo",
                "Tiếp khách & Hội họp",
                "Đào tạo chuyên môn",
                "Chi phí khác"
        );
    }

    private List<Long> resolveTargetBranchIds(Long branchId, List<Long> allowedBranchIds) {
        if (allowedBranchIds != null) {
            if (allowedBranchIds.isEmpty()) {
                return Collections.emptyList();
            }
            if (branchId != null) {
                if (!allowedBranchIds.contains(branchId)) {
                    return Collections.emptyList();
                }
                return List.of(branchId);
            }
            return allowedBranchIds;
        }
        return branchId != null ? List.of(branchId) : null;
    }

    private List<FinancialTransaction> filterExpenses(
            List<FinancialTransaction> source,
            String category,
            ExpenseSourceType sourceType,
            RefundMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            Boolean isCancelled,
            String keyword
    ) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        String catTrim = (category != null && !category.trim().isEmpty()) ? category.trim() : null;
        String kwLower = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim().toLowerCase(Locale.ROOT) : null;

        return source.stream()
                .filter(e -> catTrim == null || catTrim.equalsIgnoreCase(e.getCategory()))
                .filter(e -> sourceType == null || e.getSourceType() == sourceType)
                .filter(e -> paymentMethod == null || e.getRefundMethod() == paymentMethod)
                .filter(e -> {
                    LocalDate d = e.getExpenseDate();
                    if (startDate != null && (d == null || d.isBefore(startDate))) return false;
                    if (endDate != null && (d == null || d.isAfter(endDate))) return false;
                    return true;
                })
                .filter(e -> isCancelled == null || isCancelled.equals(e.getIsCancelled()))
                .filter(e -> {
                    if (kwLower == null) return true;
                    return containsIgnoreCase(e.getExpenseCode(), kwLower)
                            || containsIgnoreCase(e.getCategory(), kwLower)
                            || containsIgnoreCase(e.getRecipientName(), kwLower)
                            || containsIgnoreCase(e.getDescription(), kwLower);
                })
                .toList();
    }

    private boolean containsIgnoreCase(String value, String kwLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(kwLower);
    }

    private void validateBranchAccess(Long branchId, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }
        if (userRepository.hasActiveAdminRole(currentUserId)) {
            return;
        }
        java.util.Set<Long> activeBranches = staffProfileRepository != null
                ? staffProfileRepository.findByUser_UserId(currentUserId)
                        .map(com.cvdcms.entity.StaffProfile::getActiveBranchIds)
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
        if (!userRepository.hasActivePermission(currentUserId, "FINANCE_EXPENSES")) {
            throw new AccessDeniedException("Bạn không có quyền quản lý chi phí vận hành (FINANCE_EXPENSES)");
        }
    }
}
