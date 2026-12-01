package com.cvdcms.service.impl;

import com.cvdcms.DTO.OperatingExpenseRequestDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.OperatingExpense;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.ExpenseSourceType;
import com.cvdcms.entity.enums.RefundMethod;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.OperatingExpenseRepository;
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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [Phân hệ]: Tài chính - Chi phí hoạt động phòng khám
 * [Vai trò]: Triển khai nghiệp vụ quản lý phiếu chi vận hành (lọc, xem chi tiết, lập phiếu thủ công, cập nhật kèm audit log, hủy phiếu và tổng hợp chi phí hiệu lực).
 */
@Service
@Transactional
public class OperatingExpenseServiceImpl implements OperatingExpenseService {

    private final OperatingExpenseRepository operatingExpenseRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final SystemAuditLogRepository systemAuditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public OperatingExpenseServiceImpl(
            OperatingExpenseRepository operatingExpenseRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository,
            SystemAuditLogRepository systemAuditLogRepository
    ) {
        this.operatingExpenseRepository = operatingExpenseRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.userRepository = userRepository;
        this.systemAuditLogRepository = systemAuditLogRepository;
    }

    public OperatingExpenseServiceImpl(
            OperatingExpenseRepository operatingExpenseRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository
    ) {
        this(operatingExpenseRepository, branchRepository, staffProfileRepository, userRepository, null);
    }

    /**
     * [Chức năng]: Tìm kiếm và phân trang danh sách phiếu chi vận hành theo chi nhánh, danh mục, nguồn chi, phương thức, khoảng ngày, trạng thái hủy và từ khóa.
     * [Mục đích]: Áp dụng giới hạn phạm vi chi nhánh được phép (allowedBranchIds) để chống xem chéo chi nhánh và truy vấn OperatingExpenseRepository.findFilteredExpenses.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<OperatingExpense> getExpenses(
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

        return operatingExpenseRepository.findFilteredExpenses(
                targetBranchIds,
                category,
                sourceType,
                paymentMethod,
                startDate,
                endDate,
                isCancelled,
                keyword,
                pageable
        );
    }

    /**
     * [Chức năng]: Lấy thông tin chi tiết của một phiếu chi vận hành theo ID.
     * [Mục đích]: Tải đầy đủ chi tiết phiếu chi kèm kiểm tra quyền truy cập chi nhánh nếu người dùng không phải Admin.
     */
    @Override
    @Transactional(readOnly = true)
    public OperatingExpense getExpenseDetail(Long expenseId, Long currentUserId) {
        OperatingExpense expense = operatingExpenseRepository.findWithDetailsById(expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu chi với ID: " + expenseId));

        if (currentUserId != null && !userRepository.hasActiveAdminRole(currentUserId)) {
            validateBranchAccess(expense.getBranch().getBranchId(), currentUserId);
        }

        return expense;
    }

    /**
     * [Chức năng]: Lập mới một phiếu chi vận hành thủ công (MANUAL) tại chi nhánh chỉ định.
     * [Mục đích]: Xác thực đăng nhập và quyền chi nhánh (FINANCE_EXPENSES), lưu chữ ký số nếu có, thiết lập nguồn MANUAL và lưu bản ghi vào bảng operating_expenses.
     */
    @Override
    public OperatingExpense createManualExpense(OperatingExpenseRequestDTO dto, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        validateBranchAccess(dto.getBranchId(), currentUserId);

        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Chi nhánh không tồn tại"));

        OperatingExpense expense = new OperatingExpense();
        expense.setBranch(branch);
        expense.setCategory(dto.getCategory().trim());
        expense.setAmount(dto.getAmount());
        expense.setExpenseDate(dto.getExpenseDate() != null ? dto.getExpenseDate() : LocalDate.now());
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

        return operatingExpenseRepository.save(expense);
    }

    /**
     * [Chức năng]: Hủy mềm một phiếu chi vận hành thủ công kèm lý do, người hủy và thời điểm hủy.
     * [Mục đích]: Kiểm tra quyền chi nhánh, chặn hủy phiếu chi tự động từ bảng lương/tạm ứng hoặc phiếu đã hủy trước đó, sau đó cập nhật cờ isCancelled trong bảng operating_expenses.
     */
    @Override
    public OperatingExpense cancelExpense(Long expenseId, String reason, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        OperatingExpense expense = operatingExpenseRepository.findById(expenseId)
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

        return operatingExpenseRepository.save(expense);
    }

    /**
     * [Chức năng]: Hủy tự động phiếu chi vận hành gắn với một kỳ lương khi kỳ lương bị hủy hoặc trả về.
     * [Mục đích]: Tìm phiếu chi theo payrollPeriodId và cập nhật trạng thái hủy mềm để đảm bảo chi phí thực tế khớp với trạng thái bảng lương.
     */
    @Override
    public void cancelAutomatedPayrollExpense(Long periodId, String reason, Long currentUserId) {
        if (periodId == null) {
            return;
        }
        operatingExpenseRepository.findByPayrollId(periodId).ifPresent(expense -> {
            if (!Boolean.TRUE.equals(expense.getIsCancelled())) {
                expense.setIsCancelled(true);
                expense.setCancelledReason(reason != null ? reason.trim() : "Hủy phiếu chi do bảng lương bị từ chối/hủy");
                User currentUser = currentUserId != null ? userRepository.findById(currentUserId).orElse(null) : null;
                expense.setCancelledBy(currentUser);
                expense.setCancelledAt(LocalDateTime.now());
                operatingExpenseRepository.save(expense);
            }
        });
    }

    /**
     * [Chức năng]: Cập nhật thông tin phiếu chi vận hành thủ công (MANUAL) và ghi nhận nhật ký kiểm toán thay đổi.
     * [Mục đích]: Kiểm tra quyền trên chi nhánh cũ và chi nhánh mới, chặn sửa phiếu tự động hoặc đã hủy, yêu cầu bắt buộc có lý do chỉnh sửa, lưu cập nhật vào operating_expenses và ghi bản ghi JSON cũ/mới vào system_audit_logs.
     */
    @Override
    public OperatingExpense updateManualExpense(Long expenseId, OperatingExpenseRequestDTO dto, String editReason, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin người dùng"));

        OperatingExpense expense = operatingExpenseRepository.findById(expenseId)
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

        // Lưu đúng dữ liệu trước khi sửa (bao gồm chi nhánh cũ trước khi cập nhật sang chi nhánh mới)
        BigDecimal oldAmount = expense.getAmount();
        String oldCategory = expense.getCategory();
        LocalDate oldExpenseDate = expense.getExpenseDate();
        String oldRecipient = expense.getRecipientName();
        RefundMethod oldMethod = expense.getPaymentMethod();
        String oldDescription = expense.getDescription();
        Long oldBranchId = expense.getBranch() != null ? expense.getBranch().getBranchId() : null;

        if (dto.getBranchId() != null && (expense.getBranch() == null || !dto.getBranchId().equals(expense.getBranch().getBranchId()))) {
            validateBranchAccess(dto.getBranchId(), currentUserId);
            Branch newBranch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Chi nhánh mới không tồn tại"));
            expense.setBranch(newBranch);
        }

        expense.setCategory(dto.getCategory().trim());
        expense.setAmount(dto.getAmount());
        expense.setExpenseDate(dto.getExpenseDate() != null ? dto.getExpenseDate() : LocalDate.now());
        expense.setRecipientName(dto.getRecipientName() != null ? dto.getRecipientName().trim() : null);
        expense.setPaymentMethod(dto.getPaymentMethod() != null ? dto.getPaymentMethod() : RefundMethod.BANK_TRANSFER);
        expense.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : "");
        if (dto.getSignatureData() != null && !dto.getSignatureData().isBlank()) {
            expense.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    dto.getSignatureData(), "expense"));
        }

        OperatingExpense saved = operatingExpenseRepository.save(expense);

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
                newValues.put("paymentMethod", saved.getPaymentMethod() != null ? saved.getPaymentMethod().name() : null);
                newValues.put("description", saved.getDescription());
                newValues.put("branchId", saved.getBranch() != null ? saved.getBranch().getBranchId() : null);
                newValues.put("editReason", editReason.trim());

                SystemAuditLog auditLog = new SystemAuditLog();
                auditLog.setUser(currentUser);
                auditLog.setBranch(saved.getBranch());
                auditLog.setAction("UPDATE_MANUAL_EXPENSE");
                auditLog.setEntityTable("operating_expenses");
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

    /**
     * [Chức năng]: Tính tổng số tiền các phiếu chi vận hành còn hiệu lực theo chi nhánh và khoảng ngày.
     * [Mục đích]: Ủy quyền sang hàm tổng hợp chi phí đầy đủ tham số để phục vụ báo cáo và thẻ tổng quan.
     */
    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalActiveExpenses(Long branchId, List<Long> allowedBranchIds, LocalDate startDate, LocalDate endDate) {
        return getTotalActiveExpenses(branchId, allowedBranchIds, null, null, null, startDate, endDate, null);
    }

    /**
     * [Chức năng]: Tính tổng số tiền các phiếu chi vận hành chưa bị hủy theo đầy đủ bộ lọc (chi nhánh, danh mục, nguồn, phương thức, khoảng ngày, từ khóa).
     * [Mục đích]: Giới hạn dữ liệu trong phạm vi chi nhánh được phép và truy vấn OperatingExpenseRepository.sumFilteredActiveExpenses.
     */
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
        List<Long> targetBranchIds;
        if (allowedBranchIds != null) {
            if (allowedBranchIds.isEmpty()) {
                return BigDecimal.ZERO;
            }
            if (branchId != null) {
                if (!allowedBranchIds.contains(branchId)) {
                    return BigDecimal.ZERO;
                }
                targetBranchIds = List.of(branchId);
            } else {
                targetBranchIds = allowedBranchIds;
            }
        } else {
            targetBranchIds = branchId != null ? List.of(branchId) : null;
        }

        return operatingExpenseRepository.sumFilteredActiveExpenses(
                targetBranchIds,
                category,
                sourceType,
                paymentMethod,
                startDate,
                endDate,
                keyword
        );
    }

    /**
     * [Chức năng]: Trả về danh sách các hạng mục chi phí vận hành phổ biến của phòng khám nha khoa.
     * [Mục đích]: Cung cấp danh mục chuẩn để hiển thị trên bộ lọc và form lập/chỉnh sửa phiếu chi.
     */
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

    /**
     * [Hàm hỗ trợ]: Kiểm tra người dùng có quyền truy cập chi nhánh mục tiêu và quyền nghiệp vụ FINANCE_EXPENSES hay không (Admin được miễn kiểm tra).
     */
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
