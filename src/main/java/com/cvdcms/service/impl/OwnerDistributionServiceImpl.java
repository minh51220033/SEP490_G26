package com.cvdcms.service.impl;

import com.cvdcms.DTO.OwnerDistributionItemDTO;
import com.cvdcms.DTO.OwnerDistributionRequestDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.FinancialTxAllocationVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.OwnerDistributionService;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * [Phân hệ]: Tài chính - Phân chia lợi nhuận chủ sở hữu
 * [Vai trò]: Triển khai quy trình lập đề xuất, phê duyệt, từ chối và xác nhận chi trả lợi nhuận cho các chủ sở hữu/cổ đông trên bảng {@code financial_transactions} (tách biệt khỏi chi phí hoạt động).
 */
@Service
@Transactional
public class OwnerDistributionServiceImpl implements OwnerDistributionService {

    private final FinancialTransactionRepository financialTransactionRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public OwnerDistributionServiceImpl(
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
    public Page<FinancialTransaction> getDistributions(
            Integer month,
            Integer year,
            OwnerDistributionStatus status,
            Pageable pageable
    ) {
        return getDistributions(null, month, year, status, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialTransaction> getDistributions(
            List<Long> allowedBranchIds,
            Integer month,
            Integer year,
            OwnerDistributionStatus status,
            Pageable pageable
    ) {
        if (allowedBranchIds != null && allowedBranchIds.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }
        FinancialTxStatus txStatus = FinancialTxStatus.fromOwnerDistributionStatus(status);
        List<FinancialTransaction> all = financialTransactionRepository.findOwnerDistributionsFiltered(allowedBranchIds, txStatus);
        List<FinancialTransaction> filtered = all == null ? Collections.emptyList() : all.stream()
                .filter(d -> month == null || month.equals(d.getMonth()))
                .filter(d -> year == null || year.equals(d.getYear()))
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
    public FinancialTransaction getDistributionDetail(Long distributionId) {
        return financialTransactionRepository.findWithDetailsById(distributionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt phân chia lợi nhuận: " + distributionId));
    }

    @Override
    public FinancialTransaction createProposal(OwnerDistributionRequestDTO dto, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Người dùng chưa đăng nhập");
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));

        if (!Boolean.TRUE.equals(currentUser.getIsActive()) || !"ACTIVE".equalsIgnoreCase(currentUser.getStatus())) {
            throw new AccessDeniedException("Tài khoản người dùng đã bị vô hiệu hóa");
        }

        boolean isAdmin = userRepository.hasActiveAdminRole(currentUserId);
        Branch branch = null;
        if (dto.getBranchId() != null) {
            validateBranchAccess(dto.getBranchId(), currentUserId);
            branch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh: " + dto.getBranchId()));
        } else {
            if (!isAdmin && !userRepository.hasActivePermission(currentUserId, "FINANCE_OWNER_DISTRIBUTIONS")) {
                throw new AccessDeniedException("Bạn không có quyền lập đề xuất phân chia lợi nhuận toàn hệ thống");
            }
        }

        if (dto.getDistributableAmount() == null || dto.getDistributableAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Lợi nhuận có thể chia phải lớn hơn 0");
        }

        BigDecimal retainedAmount = dto.getRetainedAmount() != null ? dto.getRetainedAmount() : BigDecimal.ZERO;
        if (retainedAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Số tiền giữ lại tái đầu tư không được âm");
        }
        if (retainedAmount.compareTo(dto.getDistributableAmount()) >= 0) {
            throw new IllegalArgumentException("Số tiền giữ lại (" + retainedAmount + " đ) không được lớn hơn hoặc bằng tổng lợi nhuận (" + dto.getDistributableAmount() + " đ)");
        }

        BigDecimal maxAvailablePool = dto.getDistributableAmount().subtract(retainedAmount);

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new IllegalArgumentException("Danh sách người nhận phân phối không được để trống");
        }

        java.util.Set<Long> recipientIds = new java.util.HashSet<>();
        BigDecimal calculatedTotal = BigDecimal.ZERO;
        BigDecimal totalPercentage = BigDecimal.ZERO;

        StaffProfile submitter = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);

        FinancialTransaction distribution = new FinancialTransaction();
        distribution.setDirection(FinancialDirection.OUT);
        distribution.setTxCategory(FinancialTxCategory.OWNER_DISTRIBUTION);
        distribution.setDistributionCode("PP" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        distribution.setTransactedAt(LocalDateTime.now());
        distribution.setBranch(branch);
        distribution.getBankSnapshotSafe().setCompanyWide(branch == null);
        distribution.setMonth(dto.getMonth());
        distribution.setYear(dto.getYear());
        distribution.setDistributableAmount(dto.getDistributableAmount());
        distribution.setRetainedAmount(retainedAmount);
        distribution.setBasisNotes(dto.getBasisNotes() != null ? dto.getBasisNotes().trim() : null);
        distribution.setStatus(FinancialTxStatus.SUBMITTED);
        distribution.setCreatedBy(currentUser);
        distribution.setSubmittedBy(submitter);
        distribution.setSubmittedAt(LocalDateTime.now());
        distribution.setPaymentMethod(RefundMethod.BANK_TRANSFER);

        List<FinancialTxAllocationVO> allocItems = new ArrayList<>();
        long seq = 1L;
        LocalDateTime now = LocalDateTime.now();

        for (OwnerDistributionItemDTO itemDTO : dto.getItems()) {
            if (itemDTO.getRecipientStaffId() == null) {
                throw new IllegalArgumentException("Chưa chọn thành viên nhận phân phối");
            }

            if (!recipientIds.add(itemDTO.getRecipientStaffId())) {
                throw new IllegalArgumentException("Trùng lặp người nhận trong danh sách phân bổ (Staff ID: " + itemDTO.getRecipientStaffId() + ")");
            }

            if (itemDTO.getAmount() == null || itemDTO.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Số tiền chia cho từng thành viên phải lớn hơn 0");
            }

            StaffProfile recipient = staffProfileRepository.findById(itemDTO.getRecipientStaffId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chủ sở hữu / cổ đông: " + itemDTO.getRecipientStaffId()));

            if (recipient.getStatus() != StaffStatus.ACTIVE) {
                throw new IllegalArgumentException("Thành viên " + recipient.getFullName() + " hiện không ở trạng thái hoạt động");
            }

            FinancialTxAllocationVO vo = FinancialTxAllocationVO.builder()
                    .allocationId(seq++)
                    .recipientStaffId(recipient.getStaffId())
                    .recipientStaffCode(recipient.getStaffCode())
                    .recipientStaffName(recipient.getFullName())
                    .percentage(itemDTO.getPercentage())
                    .amount(itemDTO.getAmount())
                    .notes(itemDTO.getNote() != null ? itemDTO.getNote().trim() : null)
                    .createdAt(now)
                    .build();

            calculatedTotal = calculatedTotal.add(itemDTO.getAmount());
            if (itemDTO.getPercentage() != null) {
                totalPercentage = totalPercentage.add(itemDTO.getPercentage());
            }

            allocItems.add(vo);
        }

        if (calculatedTotal.compareTo(maxAvailablePool) > 0) {
            throw new IllegalArgumentException("Tổng số tiền phân chia (" + calculatedTotal
                    + " đ) vượt quá ngân sách khả dụng sau khi giữ lại (" + maxAvailablePool
                    + " đ = " + dto.getDistributableAmount() + " đ - " + retainedAmount + " đ)");
        }

        if (totalPercentage.compareTo(new BigDecimal("100.00")) > 0) {
            throw new IllegalArgumentException("Tổng tỷ lệ phân phối (" + totalPercentage + "%) vượt quá 100%");
        }

        distribution.setAllocations(allocItems);
        distribution.setTotalDistributedAmount(calculatedTotal);

        return financialTransactionRepository.save(distribution);
    }

    @Override
    public FinancialTransaction approveDistribution(Long distributionId, Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_OWNER_DISTRIBUTIONS"))) {
            throw new AccessDeniedException("Bạn không có quyền phê duyệt phân chia lợi nhuận");
        }

        FinancialTransaction distribution = getDistributionDetail(distributionId);
        if (distribution.getStatus() != FinancialTxStatus.SUBMITTED) {
            throw new IllegalStateException("Đề xuất phải ở trạng thái Chờ duyệt (SUBMITTED)");
        }

        BigDecimal maxAvailablePool = distribution.getDistributableAmount().subtract(distribution.getRetainedAmount());
        if (distribution.getTotalDistributedAmount().compareTo(maxAvailablePool) > 0) {
            throw new IllegalStateException("Dữ liệu ngân sách không hợp lệ: Tổng chia (" + distribution.getTotalDistributedAmount()
                    + " đ) vượt quá quỹ khả dụng (" + maxAvailablePool + " đ)");
        }

        StaffProfile approver = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);
        User approverUser = userRepository.findById(currentUserId).orElse(null);

        distribution.setStatus(FinancialTxStatus.APPROVED);
        distribution.setApprovedBy(approver);
        distribution.setApprovedByUser(approverUser);
        distribution.setApprovedAt(LocalDateTime.now());
        distribution.setRejectionReason(null);

        return financialTransactionRepository.save(distribution);
    }

    @Override
    public FinancialTransaction rejectDistribution(Long distributionId, String reason, Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_OWNER_DISTRIBUTIONS"))) {
            throw new AccessDeniedException("Bạn không có quyền từ chối phê duyệt phân chia lợi nhuận");
        }

        FinancialTransaction distribution = getDistributionDetail(distributionId);
        if (distribution.getStatus() != FinancialTxStatus.SUBMITTED) {
            throw new IllegalStateException("Đề xuất không ở trạng thái Chờ duyệt (SUBMITTED)");
        }

        distribution.setStatus(FinancialTxStatus.REJECTED);
        distribution.setRejectionReason(reason != null ? reason.trim() : "Quản trị viên từ chối phê duyệt");

        return financialTransactionRepository.save(distribution);
    }

    @Override
    public FinancialTransaction payDistribution(Long distributionId, RefundMethod paymentMethod, String paymentReference, Long currentUserId) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_OWNER_DISTRIBUTIONS"))) {
            throw new AccessDeniedException("Bạn không có quyền xác nhận chi trả lợi nhuận");
        }

        FinancialTransaction distribution = getDistributionDetail(distributionId);
        if (distribution.getStatus() != FinancialTxStatus.APPROVED) {
            throw new IllegalStateException("Đề xuất phân chia phải được phê duyệt (APPROVED) trước khi chi trả");
        }

        StaffProfile payer = staffProfileRepository.findByUser_UserId(currentUserId).orElse(null);

        distribution.setStatus(FinancialTxStatus.PAID);
        distribution.setPaidBy(payer);
        distribution.setPaidAt(LocalDateTime.now());
        distribution.setPaymentMethod(paymentMethod != null ? paymentMethod : RefundMethod.BANK_TRANSFER);
        distribution.setPaymentReference(paymentReference != null ? paymentReference.trim() : null);

        return financialTransactionRepository.save(distribution);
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
            boolean isMultiBranch = activeBranches.isEmpty()
                    && userRepository.findById(currentUserId).map(u -> u.getBranch() == null || branchId.equals(u.getBranch().getBranchId())).orElse(false);
            if (!isMultiBranch) {
                throw new AccessDeniedException("Bạn không có quyền truy cập dữ liệu của chi nhánh này");
            }
        }
    }
}
