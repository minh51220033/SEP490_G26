package com.cvdcms.service.impl;

import com.cvdcms.DTO.RefundRequestDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.FinancialTxAllocationVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.RefundService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * [Phân hệ]: Quản lý Hoàn tiền (Hóa đơn & Ví tạm ứng)
 * [Vai trò]: Service xử lý nghiệp vụ hoàn tiền có kiểm soát quyền `REFUND_MANAGE`, chống ghi trùng theo `idempotencyKey`, khóa bi quan bản ghi tiền tệ, hỗ trợ hai chế độ hoàn hóa đơn (`reduceInvoiceTotal = true/false`), rollback phân bổ LIFO trên `financial_transactions.allocations_json`, tự động mở lại lượt khám khi phát sinh nợ lại và điều chỉnh điểm thành viên.
 */
@Service
@Transactional
public class RefundServiceImpl implements RefundService {

    private static final List<FinancialTxCategory> REFUND_CATEGORIES = List.of(FinancialTxCategory.PATIENT_REFUND);
    private static final List<String> REFUND_CATEGORY_NAMES = List.of(FinancialTxCategory.PATIENT_REFUND.name());
    private static final List<FinancialTxCategory> PAYMENT_CATEGORIES = List.of(FinancialTxCategory.PATIENT_PAYMENT);

    private final FinancialTransactionRepository financialTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SystemAuditLogRepository invoiceAuditLogRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final com.cvdcms.service.LoyaltyService loyaltyService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InvoiceItemRepository invoiceItemRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VisitRepository visitRepository;

    @org.springframework.context.annotation.Lazy
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.PaymentService paymentService;

    public void setInvoiceItemRepository(InvoiceItemRepository invoiceItemRepository) {
        this.invoiceItemRepository = invoiceItemRepository;
    }

    public void setVisitRepository(VisitRepository visitRepository) {
        this.visitRepository = visitRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RefundServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository,
            com.cvdcms.service.LoyaltyService loyaltyService
    ) {
        this.financialTransactionRepository = financialTransactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceAuditLogRepository = invoiceAuditLogRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.userRepository = userRepository;
        this.loyaltyService = loyaltyService;
    }

    public RefundServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository
    ) {
        this(financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                userRepository, null);
    }

    private StaffProfile getValidStaffProfile(Long userId, Long branchId) {
        if (userId == null) {
            throw new IllegalArgumentException("Không xác định được danh tính người dùng thực hiện (userId is null).");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản người dùng ID: " + userId));

        if (!Boolean.TRUE.equals(user.getIsActive()) || !"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalStateException("Tài khoản người dùng đang bị khóa hoặc ngưng hoạt động.");
        }

        StaffProfile staff = staffProfileRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new IllegalStateException("Tài khoản chưa được liên kết với hồ sơ nhân sự (StaffProfile). Vui lòng liên hệ Quản trị viên."));

        if (staff.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalStateException("Hồ sơ nhân viên (" + staff.getStaffCode() + " - " + staff.getFullName() + ") không ở trạng thái hoạt động (ACTIVE).");
        }

        boolean isAdmin = userRepository.hasActiveAdminRole(userId);
        if (!isAdmin && !userRepository.hasActivePermission(userId, "REFUND_MANAGE")) {
            throw new org.springframework.security.access.AccessDeniedException("Bạn không có quyền thực hiện hoàn tiền (REFUND_MANAGE).");
        }
        boolean isSystemAdmin = userRepository.isSystemAdmin(userId);
        if (!isSystemAdmin && branchId != null) {
            java.util.Set<Long> activeBranches = new java.util.LinkedHashSet<>(userRepository.findManagedBranchIds(userId));
            activeBranches.addAll(staff.getActiveBranchIds());
            boolean hasAssignment = activeBranches.contains(branchId);
            if (!hasAssignment) {
                boolean matchesUserBranch = activeBranches.isEmpty()
                        && user.getBranch() != null && branchId.equals(user.getBranch().getBranchId());
                if (!matchesUserBranch) {
                    throw new IllegalStateException("Nhân sự (" + staff.getFullName() + ") không có phân công hoạt động hợp lệ tại chi nhánh ID: " + branchId);
                }
            }
        }

        return staff;
    }

    @Override
    public FinancialTransaction processRefund(RefundRequestDTO request, Long staffUserId) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu hoàn tiền không hợp lệ.");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền hoàn trả phải lớn hơn 0.");
        }
        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Lý do hoàn tiền không được để trống.");
        }

        String idempotencyKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty())
                ? request.getIdempotencyKey().trim()
                : UUID.randomUUID().toString();

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<FinancialTransaction> existingOpt = financialTransactionRepository
                    .findByIdempotencyKeyNative(REFUND_CATEGORY_NAMES, idempotencyKey);
            if (existingOpt != null && existingOpt.isPresent()) {
                FinancialTransaction existing = existingOpt.get();
                if (existing.getBranch() != null) {
                    getValidStaffProfile(staffUserId, existing.getBranch().getBranchId());
                } else if (staffUserId != null) {
                    getValidStaffProfile(staffUserId, null);
                }

                boolean matchesAmount = existing.getAmount() != null && existing.getAmount().compareTo(request.getAmount()) == 0;
                boolean matchesPatient = request.getProfileId() == null || (existing.getPatientProfile() != null && existing.getPatientProfile().getProfileId().equals(request.getProfileId()));
                boolean matchesInvoice = (request.getInvoiceId() == null && existing.getInvoice() == null)
                        || (request.getInvoiceId() != null && existing.getInvoice() != null && existing.getInvoice().getInvoiceId().equals(request.getInvoiceId()));
                boolean matchesBranch = request.getBranchId() == null || (existing.getBranch() != null && existing.getBranch().getBranchId().equals(request.getBranchId()));
                boolean matchesMethod = request.getRefundMethod() == null || existing.getRefundMethod() == request.getRefundMethod();
                boolean reqReduce = Boolean.TRUE.equals(request.getReduceInvoiceTotal());
                boolean existReduce = Boolean.TRUE.equals(existing.getReduceInvoiceTotal());
                boolean matchesReduce = (reqReduce == existReduce);

                if (matchesAmount && matchesPatient && matchesInvoice && matchesBranch && matchesMethod && matchesReduce) {
                    return existing;
                } else {
                    throw new IllegalStateException("Xung đột khóa idempotency: Khóa hoàn tiền (" + request.getIdempotencyKey() + ") đã được sử dụng cho một giao dịch khác với thông tin không trùng khớp.");
                }
            }
        }

        Invoice invoice = null;
        PatientProfile patient;
        Branch branch;

        if (request.getInvoiceId() != null) {
            invoice = invoiceRepository.findByIdForUpdate(request.getInvoiceId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn ID: " + request.getInvoiceId()));

            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                throw new IllegalStateException("Không thể hoàn tiền cho hóa đơn đã bị hủy.");
            }

            if (request.getAmount().compareTo(invoice.getPaidAmount()) > 0) {
                throw new IllegalArgumentException("Số tiền hoàn (" + request.getAmount() + " đ) vượt quá số tiền đã thực thu của hóa đơn (" + invoice.getPaidAmount() + " đ).");
            }

            patient = invoice.getPatientProfile();
            branch = invoice.getBranch();

            if (request.getProfileId() != null && patient != null
                    && !request.getProfileId().equals(patient.getProfileId())) {
                throw new IllegalArgumentException("Bệnh nhân được chọn không khớp với chủ sở hữu hóa đơn ID: " + invoice.getInvoiceId());
            }
            if (request.getBranchId() != null && branch != null
                    && !request.getBranchId().equals(branch.getBranchId())) {
                throw new IllegalArgumentException("Chi nhánh hoàn tiền không khớp với chi nhánh phát hành hóa đơn (" + branch.getBranchName() + ").");
            }
        } else {
            if (request.getProfileId() == null || request.getBranchId() == null) {
                throw new IllegalArgumentException("Thiếu thông tin bệnh nhân hoặc chi nhánh hoàn tiền.");
            }
            patient = patientProfileRepository.findByIdForUpdate(request.getProfileId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + request.getProfileId()));
            branch = branchRepository.findById(request.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh ID: " + request.getBranchId()));

            BigDecimal currentDeposit = patient.getDepositBalance() != null ? patient.getDepositBalance() : BigDecimal.ZERO;
            if (request.getAmount().compareTo(currentDeposit) > 0) {
                throw new IllegalArgumentException("Số tiền hoàn (" + request.getAmount() + " đ) vượt quá số dư ví tạm ứng hiện tại (" + currentDeposit + " đ).");
            }

            patient.setDepositBalance(currentDeposit.subtract(request.getAmount()));
            patientProfileRepository.save(patient);
        }

        StaffProfile staff = getValidStaffProfile(staffUserId, branch.getBranchId());

        FinancialTransaction refund = new FinancialTransaction();
        refund.setDirection(FinancialDirection.OUT);
        refund.setTxCategory(FinancialTxCategory.PATIENT_REFUND);
        refund.setStatus(FinancialTxStatus.COMPLETED);
        refund.setTransactedAt(LocalDateTime.now());
        refund.setRefundCode("HT" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        refund.setIdempotencyKey(idempotencyKey);
        refund.setInvoice(invoice);
        refund.setPatientProfile(patient);
        refund.setBranch(branch);
        refund.setAmount(request.getAmount());
        refund.setRefundMethod(request.getRefundMethod() != null ? request.getRefundMethod() : RefundMethod.CASH);
        refund.setReason(request.getReason() + (invoice == null ? " (Hoàn tiền từ số dư ví tạm ứng)" : (Boolean.TRUE.equals(request.getReduceInvoiceTotal()) ? " (Kèm giảm nghĩa vụ hóa đơn)" : "")));
        refund.setReduceInvoiceTotal(Boolean.TRUE.equals(request.getReduceInvoiceTotal()));
        if (request.getSignatureData() != null && !request.getSignatureData().isBlank()) {
            refund.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    request.getSignatureData(), "refund"));
        }
        refund.setRefundedBy(staff);
        if (staff != null && staff.getUser() != null) {
            refund.setCreatedBy(staff.getUser());
        }

        FinancialTransaction savedRefund = financialTransactionRepository.save(refund);
        if (savedRefund == null) {
            savedRefund = refund;
        }

        if (invoice != null) {
            java.util.Map<Long, BigDecimal> planSettledBefore = paymentService != null
                    ? paymentService.snapshotPlanSettledAmountsForInvoice(invoice.getInvoiceId())
                    : java.util.Collections.emptyMap();
            BigDecimal oldPaid = invoice.getPaidAmount();
            BigDecimal newPaid = oldPaid.subtract(request.getAmount());
            invoice.setPaidAmount(newPaid);

            if (Boolean.TRUE.equals(request.getReduceInvoiceTotal())) {
                BigDecimal oldTotal = invoice.getTotalAmount();
                BigDecimal oldDiscount = Optional.ofNullable(invoice.getDiscountAmount()).orElse(BigDecimal.ZERO);

                BigDecimal surchRoll = BigDecimal.ZERO;
                BigDecimal unrefunded = request.getAmount();

                if (invoice.getSurchargePaidAmount() != null && invoice.getSurchargePaidAmount().compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal surchPaid = invoice.getSurchargePaidAmount();
                    surchRoll = unrefunded.min(surchPaid);
                    BigDecimal currentSurcharge = invoice.getSurchargeAmount() != null ? invoice.getSurchargeAmount() : BigDecimal.ZERO;
                    surchRoll = surchRoll.min(currentSurcharge);
                    invoice.setSurchargeAmount(currentSurcharge.subtract(surchRoll).max(BigDecimal.ZERO));
                    invoice.setSurchargePaidAmount(surchPaid.subtract(surchRoll).max(BigDecimal.ZERO));
                    invoice.setSurchargeRemainingDebt(invoice.getSurchargeAmount().subtract(invoice.getSurchargePaidAmount()).max(BigDecimal.ZERO));
                    rollbackSurchargeAllocations(invoice.getInvoiceId(), surchRoll, savedRefund.getRefundCode());
                    unrefunded = unrefunded.subtract(surchRoll);
                }

                if (invoiceItemRepository != null && unrefunded.compareTo(BigDecimal.ZERO) > 0) {
                    List<InvoiceItem> items = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoice.getInvoiceId());
                    if (items != null && !items.isEmpty()) {
                        for (int i = items.size() - 1; i >= 0 && unrefunded.compareTo(BigDecimal.ZERO) > 0; i--) {
                            InvoiceItem it = items.get(i);
                            BigDecimal itPaid = it.getPaidAmount() != null ? it.getPaidAmount() : BigDecimal.ZERO;
                            if (itPaid.compareTo(BigDecimal.ZERO) > 0) {
                                BigDecimal itRollback = unrefunded.min(itPaid);
                                BigDecimal payable = it.getPayableAmount() != null ? it.getPayableAmount() : (it.getFinalAmount() != null ? it.getFinalAmount() : BigDecimal.ZERO);
                                BigDecimal newPayable = payable.subtract(itRollback).max(BigDecimal.ZERO);
                                it.setPayableAmount(newPayable);
                                BigDecimal currentDiscount = it.getDiscountAmount() != null ? it.getDiscountAmount() : BigDecimal.ZERO;
                                it.setDiscountAmount(currentDiscount.add(itRollback));

                                BigDecimal newItPaid = itPaid.subtract(itRollback).max(BigDecimal.ZERO);
                                BigDecimal newItDebt = newPayable.subtract(newItPaid).max(BigDecimal.ZERO);
                                it.setPaidAmount(newItPaid);
                                it.setRemainingDebt(newItDebt);
                                it.setPaymentStatus(newItDebt.compareTo(BigDecimal.ZERO) == 0 ? InvoiceItemPaymentStatus.PAID : (newItPaid.compareTo(BigDecimal.ZERO) > 0 ? InvoiceItemPaymentStatus.PARTIAL : InvoiceItemPaymentStatus.UNPAID));
                                invoiceItemRepository.save(it);
                                rollbackItemAllocations(invoice.getInvoiceId(), it.getItemId(), itRollback, savedRefund.getRefundCode());
                                unrefunded = unrefunded.subtract(itRollback);
                            }
                        }
                    }
                }

                BigDecimal discountIncrease = request.getAmount().subtract(surchRoll);
                BigDecimal newDiscount = oldDiscount.add(discountIncrease);
                invoice.setDiscountAmount(newDiscount);

                BigDecimal totalService = Optional.ofNullable(invoice.getTotalServiceAmount()).orElse(BigDecimal.ZERO);
                BigDecimal totalMedicine = Optional.ofNullable(invoice.getTotalMedicineAmount()).orElse(BigDecimal.ZERO);
                BigDecimal updatedSurcharge = Optional.ofNullable(invoice.getSurchargeAmount()).orElse(BigDecimal.ZERO);
                BigDecimal promoDiscount = Optional.ofNullable(invoice.getPromotionDiscount()).orElse(BigDecimal.ZERO);
                BigDecimal pointDiscount = Optional.ofNullable(invoice.getPointDiscount()).orElse(BigDecimal.ZERO);

                BigDecimal beforeDiscount = totalService.add(totalMedicine).add(updatedSurcharge);
                BigDecimal newTotal;
                if (beforeDiscount.compareTo(BigDecimal.ZERO) > 0) {
                    newTotal = beforeDiscount.subtract(newDiscount).subtract(promoDiscount).subtract(pointDiscount).max(BigDecimal.ZERO);
                } else if (oldTotal != null) {
                    newTotal = oldTotal.subtract(request.getAmount()).max(BigDecimal.ZERO);
                } else {
                    newTotal = BigDecimal.ZERO;
                }

                invoice.setTotalAmount(newTotal);
                BigDecimal newDebt = newTotal.subtract(newPaid).max(BigDecimal.ZERO);
                invoice.setRemainingDebt(newDebt);

                if (newDebt.compareTo(BigDecimal.ZERO) > 0) {
                    invoice.setPaymentStatus(newPaid.compareTo(BigDecimal.ZERO) > 0 ? InvoicePaymentStatus.PARTIAL : InvoicePaymentStatus.UNPAID);
                } else {
                    invoice.setPaymentStatus(InvoicePaymentStatus.PAID);
                }

                if (invoice.getRemainingDebt().compareTo(BigDecimal.ZERO) > 0 && invoice.getVisit() != null && visitRepository != null) {
                    Visit visit = invoice.getVisit();
                    if (visit.getStatus() == VisitStatus.COMPLETED) {
                        visit.setStatus(VisitStatus.WAITING_PAYMENT);
                        visit.setCompletedAt(null);
                        visitRepository.save(visit);
                    }
                }

                invoiceRepository.save(invoice);

                SystemAuditLog refundLog = com.cvdcms.DTO.InvoiceAuditLogView.toAuditLog(
                        invoice,
                        "REFUND",
                        null,
                        null,
                        null,
                        null,
                        oldPaid,
                        newPaid,
                        "Hoàn tiền (" + refund.getRefundCode() + "): " + request.getReason(),
                        "Hoàn tiền thực thu: " + request.getAmount() + " đ qua " + refund.getRefundMethod() + ". Đã trả còn: " + newPaid + " đ",
                        staff
                );
                invoiceAuditLogRepository.save(refundLog);

                SystemAuditLog adjustLog = com.cvdcms.DTO.InvoiceAuditLogView.toAuditLog(
                        invoice,
                        "ADJUST",
                        oldTotal,
                        newTotal,
                        null,
                        null,
                        null,
                        null,
                        "Giảm giá trị hóa đơn do hoàn hủy dịch vụ (" + refund.getRefundCode() + ")",
                        "Tổng tiền điều chỉnh giảm từ " + oldTotal + " đ về " + newTotal + " đ. Nợ còn lại: " + invoice.getRemainingDebt() + " đ",
                        staff
                );
                invoiceAuditLogRepository.save(adjustLog);
            } else {
                BigDecimal newDebt = invoice.getTotalAmount().subtract(newPaid);
                invoice.setRemainingDebt(newDebt);

                if (newDebt.compareTo(BigDecimal.ZERO) > 0) {
                    invoice.setPaymentStatus(newPaid.compareTo(BigDecimal.ZERO) > 0 ? InvoicePaymentStatus.PARTIAL : InvoicePaymentStatus.UNPAID);
                } else {
                    invoice.setPaymentStatus(InvoicePaymentStatus.PAID);
                }

                if (invoiceItemRepository != null) {
                    List<InvoiceItem> items = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoice.getInvoiceId());
                    BigDecimal unrefunded = request.getAmount();

                    if (invoice.getSurchargePaidAmount() != null && invoice.getSurchargePaidAmount().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal surchPaid = invoice.getSurchargePaidAmount();
                        BigDecimal surchRoll = unrefunded.min(surchPaid);
                        invoice.setSurchargePaidAmount(surchPaid.subtract(surchRoll));
                        BigDecimal surchDebt = invoice.getSurchargeRemainingDebt() != null ? invoice.getSurchargeRemainingDebt() : BigDecimal.ZERO;
                        invoice.setSurchargeRemainingDebt(surchDebt.add(surchRoll));
                        rollbackSurchargeAllocations(invoice.getInvoiceId(), surchRoll, savedRefund.getRefundCode());
                        unrefunded = unrefunded.subtract(surchRoll);
                    }

                    if (items != null && !items.isEmpty() && unrefunded.compareTo(BigDecimal.ZERO) > 0) {
                        for (int i = items.size() - 1; i >= 0 && unrefunded.compareTo(BigDecimal.ZERO) > 0; i--) {
                            InvoiceItem it = items.get(i);
                            BigDecimal itPaid = it.getPaidAmount() != null ? it.getPaidAmount() : BigDecimal.ZERO;
                            if (itPaid.compareTo(BigDecimal.ZERO) > 0) {
                                BigDecimal itRollback = unrefunded.min(itPaid);
                                BigDecimal newItPaid = itPaid.subtract(itRollback);
                                BigDecimal payable = it.getPayableAmount() != null ? it.getPayableAmount() : (it.getFinalAmount() != null ? it.getFinalAmount() : BigDecimal.ZERO);
                                BigDecimal newItDebt = payable.subtract(newItPaid).max(BigDecimal.ZERO);
                                it.setPaidAmount(newItPaid);
                                it.setRemainingDebt(newItDebt);
                                it.setPaymentStatus(newItDebt.compareTo(BigDecimal.ZERO) == 0 ? InvoiceItemPaymentStatus.PAID : (newItPaid.compareTo(BigDecimal.ZERO) > 0 ? InvoiceItemPaymentStatus.PARTIAL : InvoiceItemPaymentStatus.UNPAID));
                                invoiceItemRepository.save(it);
                                rollbackItemAllocations(invoice.getInvoiceId(), it.getItemId(), itRollback, savedRefund.getRefundCode());
                                unrefunded = unrefunded.subtract(itRollback);
                            }
                        }
                    }
                }

                if (invoice.getRemainingDebt().compareTo(BigDecimal.ZERO) > 0 && invoice.getVisit() != null && visitRepository != null) {
                    Visit visit = invoice.getVisit();
                    if (visit.getStatus() == VisitStatus.COMPLETED) {
                        visit.setStatus(VisitStatus.WAITING_PAYMENT);
                        visit.setCompletedAt(null);
                        visitRepository.save(visit);
                    }
                }

                invoiceRepository.save(invoice);

                SystemAuditLog log = com.cvdcms.DTO.InvoiceAuditLogView.toAuditLog(
                        invoice,
                        "REFUND",
                        null,
                        null,
                        null,
                        null,
                        oldPaid,
                        newPaid,
                        "Hoàn tiền (" + refund.getRefundCode() + "): " + request.getReason(),
                        "Số tiền hoàn: " + request.getAmount() + " đ qua " + refund.getRefundMethod() + ". Nợ cập nhật lại: " + invoice.getRemainingDebt() + " đ",
                        staff
                );
                invoiceAuditLogRepository.save(log);
            }

            if (paymentService != null) {
                paymentService.syncTreatmentPlansAfterInvoiceChange(invoice.getInvoiceId(), planSettledBefore);
            }
        }

        if (loyaltyService != null) {
            loyaltyService.recordRefundAdjustment(savedRefund);
        }

        return savedRefund;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialTransaction> getRefunds(
            Long branchId,
            RefundMethod refundMethod,
            String keyword,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        Collection<FinancialPaymentMethod> methods = toFinancialMethods(refundMethod);
        return financialTransactionRepository.findFilteredPatientTransactions(
                REFUND_CATEGORIES, branchId, methods, startDate, endDate, keyword, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getRefundsByInvoiceId(Long invoiceId) {
        return financialTransactionRepository.findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtDesc(
                invoiceId, REFUND_CATEGORIES);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getRefundsByProfileId(Long profileId) {
        return financialTransactionRepository.findByPatientProfile_ProfileIdAndTxCategoryInOrderByTransactedAtDesc(
                profileId, REFUND_CATEGORIES);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getRefundsByProfileId(Long profileId, List<Long> allowedBranchIds) {
        return financialTransactionRepository.findByPatientAndBranchesAndCategories(
                profileId, allowedBranchIds, REFUND_CATEGORIES);
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialTransaction getRefundById(Long refundId) {
        return financialTransactionRepository.findWithDetailsById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu hoàn tiền ID: " + refundId));
    }

    private void rollbackSurchargeAllocations(Long invoiceId, BigDecimal amountToRollback, String refundCode) {
        rollbackInvoiceAllocations(invoiceId, null, true, amountToRollback, refundCode);
    }

    private void rollbackItemAllocations(Long invoiceId, Long itemId, BigDecimal amountToRollback, String refundCode) {
        rollbackInvoiceAllocations(invoiceId, itemId, false, amountToRollback, refundCode);
    }

    private void rollbackInvoiceAllocations(
            Long invoiceId,
            Long itemId,
            boolean surchargeOnly,
            BigDecimal amountToRollback,
            String refundCode
    ) {
        if (invoiceId == null || amountToRollback == null || amountToRollback.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        List<FinancialTransaction> payments = financialTransactionRepository
                .findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtAscTxIdAsc(invoiceId, PAYMENT_CATEGORIES);
        if (payments == null || payments.isEmpty()) {
            return;
        }

        List<FinancialTransaction> lifoPayments = new ArrayList<>(payments);
        lifoPayments.sort(Comparator
                .comparing(FinancialTransaction::getTransactedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(tx -> tx.getTxId() != null ? tx.getTxId() : 0L)
                .reversed());

        BigDecimal remaining = amountToRollback;
        for (FinancialTransaction tx : lifoPayments) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            List<FinancialTxAllocationVO> allocs = tx.getAllocationsSafe();
            if (allocs.isEmpty()) {
                continue;
            }
            boolean modified = false;
            List<FinancialTxAllocationVO> kept = new ArrayList<>();
            for (int i = allocs.size() - 1; i >= 0; i--) {
                FinancialTxAllocationVO vo = allocs.get(i);
                boolean matches = surchargeOnly
                        ? "SURCHARGE".equalsIgnoreCase(vo.getItemType())
                        : (itemId != null && itemId.equals(vo.getInvoiceItemId()));
                if (!matches || remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    kept.add(0, vo);
                    continue;
                }
                BigDecimal currentAlloc = vo.getAmount() != null ? vo.getAmount() : BigDecimal.ZERO;
                if (currentAlloc.compareTo(BigDecimal.ZERO) <= 0) {
                    kept.add(0, vo);
                    continue;
                }
                BigDecimal delta = remaining.min(currentAlloc);
                BigDecimal updated = currentAlloc.subtract(delta);
                modified = true;
                remaining = remaining.subtract(delta);
                if (updated.compareTo(BigDecimal.ZERO) > 0) {
                    vo.setAmount(updated);
                    appendRefundNote(vo, refundCode, delta);
                    vo.setUpdatedAt(LocalDateTime.now());
                    kept.add(0, vo);
                }
            }
            if (modified) {
                tx.setAllocations(kept);
                financialTransactionRepository.save(tx);
            }
        }
    }

    private void appendRefundNote(FinancialTxAllocationVO vo, String refundCode, BigDecimal refundedAmount) {
        String addition = "[Hoàn " + refundedAmount.stripTrailingZeros().toPlainString() + " đ - " + refundCode + "]";
        String existing = vo.getNotes();
        String merged = (existing == null || existing.isBlank()) ? addition : existing + " " + addition;
        vo.setNotes(merged.length() > 255 ? merged.substring(0, 255) : merged);
    }

    private static Collection<FinancialPaymentMethod> toFinancialMethods(RefundMethod rm) {
        if (rm == null) {
            return null;
        }
        return switch (rm) {
            case CASH -> List.of(FinancialPaymentMethod.CASH);
            case BANK_TRANSFER -> List.of(FinancialPaymentMethod.BANK_TRANSFER, FinancialPaymentMethod.VIETQR);
        };
    }
}
