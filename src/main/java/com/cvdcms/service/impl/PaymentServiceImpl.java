package com.cvdcms.service.impl;

import com.cvdcms.DTO.PaymentRequestDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.AppointmentLifecycleService;
import com.cvdcms.service.PaymentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * [Phân hệ]: Thu tiền Hóa đơn & Quản lý Ví tạm ứng (Ví cọc)
 * [Vai trò]: Service lõi xử lý thu tiền một phần/đủ cho hóa đơn (bao gồm trừ ví tạm ứng, lưu snapshot ngân hàng, phân bổ FIFO, chốt quyền lợi/hoa hồng/hoàn tất lượt khám, tích điểm chống cộng trùng), nạp ví tạm ứng và chống ghi trùng giao dịch bằng khóa bi quan cùng `idempotencyKey`/`transactionRef`.
 */
@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PaymentServiceImpl.class);

    private static final List<FinancialTxCategory> PAYMENT_AND_DEPOSIT_CATEGORIES = List.of(
            FinancialTxCategory.PATIENT_PAYMENT, FinancialTxCategory.PATIENT_DEPOSIT);
    private static final List<String> PAYMENT_AND_DEPOSIT_CATEGORY_NAMES = List.of(
            FinancialTxCategory.PATIENT_PAYMENT.name(), FinancialTxCategory.PATIENT_DEPOSIT.name());

    private final FinancialTransactionRepository financialTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SystemAuditLogRepository invoiceAuditLogRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository;
    private final PromotionRepository promotionRepository;
    private final UserRepository userRepository;
    private final com.cvdcms.service.LoyaltyService loyaltyService;
    private final com.cvdcms.service.InvoiceService invoiceService;
    private final VisitRepository visitRepository;
    private final AppointmentLifecycleService appointmentLifecycleService;
    private com.cvdcms.service.PaymentAllocationService paymentAllocationService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher careEventPublisher;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ServiceCommissionService serviceCommissionService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InvoiceItemRepository invoiceItemRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TreatmentPlanRepository treatmentPlanRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public PaymentServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PromotionRepository promotionRepository,
            UserRepository userRepository,
            com.cvdcms.service.LoyaltyService loyaltyService,
            @org.springframework.context.annotation.Lazy com.cvdcms.service.InvoiceService invoiceService,
            VisitRepository visitRepository,
            AppointmentLifecycleService appointmentLifecycleService,
            com.cvdcms.service.PaymentAllocationService paymentAllocationService
    ) {
        this.financialTransactionRepository = financialTransactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceAuditLogRepository = invoiceAuditLogRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.patientLoyaltyLedgerRepository = patientLoyaltyLedgerRepository;
        this.promotionRepository = promotionRepository;
        this.userRepository = userRepository;
        this.loyaltyService = loyaltyService;
        this.invoiceService = invoiceService;
        this.visitRepository = visitRepository;
        this.appointmentLifecycleService = appointmentLifecycleService;
        this.paymentAllocationService = paymentAllocationService;
    }

    public PaymentServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PromotionRepository promotionRepository,
            UserRepository userRepository,
            com.cvdcms.service.LoyaltyService loyaltyService,
            com.cvdcms.service.InvoiceService invoiceService
    ) {
        this(financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                patientLoyaltyLedgerRepository, promotionRepository, userRepository,
                loyaltyService, invoiceService, null, null, null);
    }

    public PaymentServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PromotionRepository promotionRepository,
            UserRepository userRepository,
            com.cvdcms.service.LoyaltyService loyaltyService,
            com.cvdcms.service.InvoiceService invoiceService,
            VisitRepository visitRepository,
            AppointmentLifecycleService appointmentLifecycleService
    ) {
        this(financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                patientLoyaltyLedgerRepository, promotionRepository, userRepository,
                loyaltyService, invoiceService, visitRepository, appointmentLifecycleService, null);
    }

    public PaymentServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PromotionRepository promotionRepository,
            UserRepository userRepository,
            com.cvdcms.service.LoyaltyService loyaltyService
    ) {
        this(financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                patientLoyaltyLedgerRepository, promotionRepository, userRepository, loyaltyService,
                null, null, null, null);
    }

    public PaymentServiceImpl(
            FinancialTransactionRepository financialTransactionRepository,
            InvoiceRepository invoiceRepository,
            SystemAuditLogRepository invoiceAuditLogRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PromotionRepository promotionRepository,
            UserRepository userRepository
    ) {
        this(financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                patientLoyaltyLedgerRepository, promotionRepository, userRepository, null,
                null, null, null, null);
    }

    public void setPaymentAllocationService(com.cvdcms.service.PaymentAllocationService paymentAllocationService) {
        this.paymentAllocationService = paymentAllocationService;
    }

    public void setServiceCommissionService(com.cvdcms.service.ServiceCommissionService serviceCommissionService) {
        this.serviceCommissionService = serviceCommissionService;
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
    public FinancialTransaction processPayment(PaymentRequestDTO request, Long cashierUserId) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu thanh toán không hợp lệ.");
        }

        if (request.getInvoiceId() == null) {
            throw new IllegalArgumentException("Giao dịch thanh toán bắt buộc phải gắn với mã hóa đơn (invoiceId).");
        }

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền thanh toán phải lớn hơn 0.");
        }

        Invoice invoice = invoiceRepository.findByIdForUpdate(request.getInvoiceId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn ID: " + request.getInvoiceId()));

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Hóa đơn đã bị hủy, không thể tiếp nhận thanh toán.");
        }

        Branch branch = invoice.getBranch();
        PatientProfile patient = invoice.getPatientProfile();

        StaffProfile cashier = getValidStaffProfile(cashierUserId, branch != null ? branch.getBranchId() : null);

        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            idempotencyKey = idempotencyKey.trim();
            Optional<FinancialTransaction> existingOpt = financialTransactionRepository
                    .findByIdempotencyKeyNative(PAYMENT_AND_DEPOSIT_CATEGORY_NAMES, idempotencyKey);
            if (existingOpt != null && existingOpt.isPresent()) {
                FinancialTransaction existing = existingOpt.get();
                boolean matches = existing.getInvoice() != null && existing.getInvoice().getInvoiceId().equals(invoice.getInvoiceId())
                        && (patient == null || (existing.getPatientProfile() != null && existing.getPatientProfile().getProfileId().equals(patient.getProfileId())))
                        && (branch == null || (existing.getBranch() != null && existing.getBranch().getBranchId().equals(branch.getBranchId())))
                        && existing.getAmount().compareTo(request.getAmount()) == 0
                        && (request.getPaymentMethod() == null || existing.getPaymentMethod() == request.getPaymentMethod())
                        && existing.getPaymentType() == PaymentType.PAYMENT;

                if (matches) {
                    return existing;
                } else {
                    throw new IllegalStateException("Khóa giao dịch (idempotencyKey: " + idempotencyKey + ") đã được sử dụng cho giao dịch khác.");
                }
            }
        }

        if (request.getTransactionRef() != null && !request.getTransactionRef().trim().isEmpty()) {
            Optional<FinancialTransaction> existingRefOpt = financialTransactionRepository
                    .findByTransactionRefNative(request.getTransactionRef().trim());
            if (existingRefOpt != null && existingRefOpt.isPresent()) {
                FinancialTransaction existingRef = existingRefOpt.get();
                boolean matches = existingRef.getInvoice() != null && existingRef.getInvoice().getInvoiceId().equals(invoice.getInvoiceId())
                        && existingRef.getAmount().compareTo(request.getAmount()) == 0;
                if (matches) {
                    return existingRef;
                } else {
                    throw new IllegalStateException("Mã tham chiếu giao dịch (" + request.getTransactionRef() + ") đã được sử dụng với nội dung khác.");
                }
            }
        }

        if (invoice.getPaymentStatus() == InvoicePaymentStatus.PAID || invoice.getRemainingDebt().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Hóa đơn này đã được thanh toán toàn bộ. Số nợ hiện tại là 0 đ.");
        }
        if (request.getAmount().compareTo(invoice.getRemainingDebt()) > 0) {
            throw new IllegalArgumentException("Số tiền thanh toán (" + request.getAmount() + " đ) vượt quá số nợ còn lại (" + invoice.getRemainingDebt() + " đ).");
        }

        Long patientProfileId = patient.getProfileId();
        if (request.getPaymentMethod() == PaymentMethod.DEPOSIT_WALLET) {
            PatientProfile lockedPatient = patientProfileRepository.findByIdForUpdate(patientProfileId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + patientProfileId));

            if (lockedPatient.getDepositBalance().compareTo(request.getAmount()) < 0) {
                throw new IllegalStateException("Số dư tạm ứng (" + lockedPatient.getDepositBalance() + " đ) không đủ để thanh toán số tiền (" + request.getAmount() + " đ).");
            }

            lockedPatient.setDepositBalance(lockedPatient.getDepositBalance().subtract(request.getAmount()));
            patientProfileRepository.save(lockedPatient);
            patient = lockedPatient;
        }

        FinancialTransaction payment = new FinancialTransaction();
        payment.setDirection(FinancialDirection.IN);
        payment.setTxCategory(FinancialTxCategory.PATIENT_PAYMENT);
        payment.setStatus(FinancialTxStatus.COMPLETED);
        payment.setTransactedAt(LocalDateTime.now());
        payment.setPaymentCode("TT" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setInvoice(invoice);
        payment.setPatientProfile(patient);
        payment.setBranch(branch);
        payment.setCashier(cashier);
        if (cashier != null && cashier.getUser() != null) {
            payment.setCreatedBy(cashier.getUser());
        }
        payment.setPaymentType(PaymentType.PAYMENT);
        payment.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.CASH);
        payment.setAmount(request.getAmount());
        payment.setTransactionRef(request.getTransactionRef());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setNotes(request.getNotes());
        if (request.getSignatureData() != null && !request.getSignatureData().isBlank()) {
            payment.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    request.getSignatureData(), "payment"));
        }

        attachBankTransferSnapshot(payment, request, branch,
                (invoice != null ? invoice.getInvoiceCode() : "HD") + " TT");

        FinancialTransaction savedPayment = financialTransactionRepository.save(payment);
        if (savedPayment == null) {
            savedPayment = payment;
        }

        java.util.Map<Long, BigDecimal> planSettledBefore = snapshotPlanSettledAmountsForInvoice(invoice.getInvoiceId());

        if (paymentAllocationService != null) {
            paymentAllocationService.allocatePayment(savedPayment, request.getAmount());
        }

        BigDecimal oldPaid = invoice.getPaidAmount();
        BigDecimal newPaid = oldPaid.add(request.getAmount());
        BigDecimal newDebt = invoice.getTotalAmount().subtract(newPaid);

        invoice.setPaidAmount(newPaid);
        invoice.setRemainingDebt(newDebt);

        if (newDebt.compareTo(BigDecimal.ZERO) <= 0) {
            invoice.setRemainingDebt(BigDecimal.ZERO);
            invoice.setPaymentStatus(InvoicePaymentStatus.PAID);
            if (invoiceService != null) {
                invoiceService.finalizeInvoiceBenefits(invoice);
            }
            if (serviceCommissionService != null) {
                serviceCommissionService.ensureCommissionsForInvoice(invoice);
            }
            completeVisit(invoice, cashierUserId);
        } else {
            invoice.setPaymentStatus(InvoicePaymentStatus.PARTIAL);
        }
        invoiceRepository.save(invoice);

        syncTreatmentPlansAfterInvoiceChange(invoice.getInvoiceId(), planSettledBefore);

        SystemAuditLog auditLog = com.cvdcms.DTO.InvoiceAuditLogView.toAuditLog(
                invoice,
                "PAYMENT",
                null,
                null,
                null,
                null,
                oldPaid,
                newPaid,
                "Thanh toán hóa đơn (" + savedPayment.getPaymentCode() + ")",
                "Phương thức: " + formatPaymentMethodLabel(savedPayment.getPaymentMethod())
                        + ", Số tiền: " + formatVndAmount(savedPayment.getAmount())
                        + " đ, Nợ còn lại: " + formatVndAmount(invoice.getRemainingDebt()) + " đ",
                cashier
        );
        invoiceAuditLogRepository.save(auditLog);

        if (request.getPaymentMethod() != PaymentMethod.DEPOSIT_WALLET) {
            if (loyaltyService != null) {
                loyaltyService.recordPaymentPoints(savedPayment);
            } else {
                updateLoyaltyAndTier(patient, request.getAmount(), invoice);
            }
        }

        return savedPayment;
    }

    private void completeVisit(Invoice invoice, Long actorUserId) {
        if (invoice.getVisit() == null) {
            return;
        }
        Visit visit = visitRepository.lockById(invoice.getVisit().getVisitId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy lượt khám của hóa đơn."));
        if (visit.getStatus() == VisitStatus.COMPLETED) {
            appointmentLifecycleService.completeByVisit(visit.getVisitId(), actorUserId);
            return;
        }
        if (visit.getStatus() != VisitStatus.WAITING_PAYMENT) {
            throw new IllegalStateException("Chỉ hoàn tất lượt khám đang chờ thanh toán.");
        }

        List<Invoice> visitInvoices = invoiceRepository.findByVisit_VisitId(visit.getVisitId());
        if (visitInvoices != null) {
            boolean hasOtherDebt = visitInvoices.stream().anyMatch(inv ->
                    (invoice.getInvoiceId() == null || !inv.getInvoiceId().equals(invoice.getInvoiceId()))
                    && inv.getStatus() != InvoiceStatus.CANCELLED
                    && inv.getRemainingDebt() != null
                    && inv.getRemainingDebt().compareTo(BigDecimal.ZERO) > 0);
            if (hasOtherDebt) {
                log.info("Lượt khám {} chưa thể kết thúc vì vẫn còn hóa đơn khác có nợ.", visit.getVisitCode());
                return;
            }
        }

        if (invoiceService != null) {
            List<com.cvdcms.entity.PerformedService> unbilled = invoiceService.getUnbilledPerformedServices(visit.getVisitId());
            if (unbilled != null && !unbilled.isEmpty()) {
                log.info("Lượt khám {} chưa thể kết thúc vì còn {} dịch vụ hoàn tất chưa lập hóa đơn.", visit.getVisitCode(), unbilled.size());
                return;
            }
        }

        visit.setStatus(VisitStatus.COMPLETED);
        LocalDateTime nowCompleted = LocalDateTime.now();
        visit.setCompletedAt(nowCompleted);
        if (visit.getActualEndTime() == null) {
            visit.setActualEndTime(nowCompleted);
        }
        visitRepository.saveAndFlush(visit);
        appointmentLifecycleService.completeByVisit(visit.getVisitId(), actorUserId);
        if (careEventPublisher != null && visit.getVisitId() != null) {
            careEventPublisher.publishEvent(new com.cvdcms.event.ClinicQueueDomainEvent(
                    "VISIT_COMPLETED",
                    visit.getBranch() != null ? visit.getBranch().getBranchId() : null,
                    visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null,
                    visit.getVisitId(),
                    visit.getAppointmentId(),
                    VisitStatus.COMPLETED.name(),
                    "Hoàn tất thanh toán & kết thúc ca " + visit.getVisitCode(),
                    nowCompleted));
        }
    }

    private void attachBankTransferSnapshot(FinancialTransaction payment, PaymentRequestDTO request,
                                            Branch branch, String expectedContentPrefix) {
        if (payment.getPaymentMethod() != PaymentMethod.BANK_TRANSFER || branch == null) {
            return;
        }

        com.cvdcms.entity.vo.BranchBankAccountVO chosenAccount = null;
        Long requestedAccountId = request.getBankAccountId();
        List<com.cvdcms.entity.vo.BranchBankAccountVO> branchAccounts = branch.getBankAccountsSafe();
        if (requestedAccountId != null) {
            com.cvdcms.entity.vo.BranchBankAccountVO account = branchAccounts.stream()
                    .filter(a -> java.util.Objects.equals(a.getAccountId(), requestedAccountId))
                    .findFirst()
                    .orElse(null);
            if (account == null) {
                boolean existsElsewhere = branchRepository.findAll().stream()
                        .anyMatch(b -> !java.util.Objects.equals(b.getBranchId(), branch.getBranchId())
                                && b.getBankAccountsSafe().stream()
                                .anyMatch(a -> java.util.Objects.equals(a.getAccountId(), requestedAccountId)));
                if (existsElsewhere) {
                    throw new IllegalArgumentException("Tài khoản nhận tiền không thuộc chi nhánh giao dịch.");
                }
                throw new IllegalArgumentException(
                        "Không tìm thấy tài khoản ngân hàng ID: " + requestedAccountId);
            }
            if (!Boolean.TRUE.equals(account.getIsActive())) {
                throw new IllegalStateException("Tài khoản ngân hàng nhận tiền đã ngừng sử dụng.");
            }
            chosenAccount = account;
        } else {
            chosenAccount = branchAccounts.stream()
                    .filter(a -> Boolean.TRUE.equals(a.getIsActive()))
                    .sorted(java.util.Comparator
                            .comparing((com.cvdcms.entity.vo.BranchBankAccountVO a) -> !Boolean.TRUE.equals(a.getIsDefault()))
                            .thenComparing(a -> a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN,
                                    java.util.Comparator.reverseOrder()))
                    .findFirst()
                    .orElse(null);
        }

        if (chosenAccount == null) {
            throw new IllegalStateException("Chi nhánh chưa có tài khoản ngân hàng hoạt động để nhận chuyển khoản.");
        }

        payment.setBankAccountId(chosenAccount.getAccountId());
        payment.setBankBin(chosenAccount.getBankBin());
        payment.setBankName(chosenAccount.getBankName());
        payment.setBankAccountNumber(chosenAccount.getAccountNumber());
        payment.setBankAccountHolder(chosenAccount.getAccountHolderName());

        String expectedContent = request.getExpectedTransferContent();
        if (expectedContent == null || expectedContent.isBlank()) {
            String idempotencyKey = request.getIdempotencyKey();
            String refPart = idempotencyKey != null && idempotencyKey.length() >= 4
                    ? idempotencyKey.substring(Math.max(0, idempotencyKey.length() - 6))
                    : UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            expectedContent = expectedContentPrefix + refPart;
        }
        payment.setExpectedTransferContent(expectedContent.trim().toUpperCase());
    }

    private void updateLoyaltyAndTier(PatientProfile patient, BigDecimal amount, Invoice invoice) {
        BigDecimal spendPerPoint = new BigDecimal("10000.00");
        if (patient.getMembershipTier() != null && patient.getMembershipTier().getSpendPerPoint() != null) {
            spendPerPoint = patient.getMembershipTier().getSpendPerPoint();
        }

        int currentPoints = patient.getLoyaltyPointsBalance() != null ? patient.getLoyaltyPointsBalance() : 0;
        int earnedPoints = amount.divide(spendPerPoint, 0, RoundingMode.DOWN).intValue();
        if (earnedPoints > 0) {
            currentPoints += earnedPoints;
            patient.setLoyaltyPointsBalance(currentPoints);
        }
        BigDecimal totalSpent = (patient.getTotalAccumulatedSpend() != null ? patient.getTotalAccumulatedSpend() : BigDecimal.ZERO)
                .add(amount);
        patient.setTotalAccumulatedSpend(totalSpent);

        if (earnedPoints > 0) {
            PatientLoyaltyLedger entry = new PatientLoyaltyLedger();
            entry.setPatientProfile(patient);
            entry.setEntryType(com.cvdcms.entity.enums.LoyaltyLedgerEntryType.POINT_EARN);
            entry.setPointsDelta(earnedPoints);
            entry.setPointsBalanceAfter(currentPoints);
            entry.setReferenceType("INVOICE");
            entry.setReferenceId(invoice != null ? invoice.getInvoiceId() : null);
            entry.setNotes("Tích " + earnedPoints + " điểm từ thanh toán " + amount + " đ");
            patientLoyaltyLedgerRepository.save(entry);
        }

        List<Promotion> tiers = promotionRepository
                .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(com.cvdcms.entity.enums.PromotionRecordKind.MEMBERSHIP_TIER);
        Promotion highestQualifying = null;
        for (Promotion tier : tiers) {
            if (totalSpent.compareTo(tier.getMinTotalSpent()) >= 0) {
                highestQualifying = tier;
            }
        }
        if (highestQualifying != null && (patient.getMembershipTier() == null
                || !highestQualifying.getPromotionId().equals(patient.getMembershipTier().getPromotionId()))) {
            patient.setMembershipTier(highestQualifying);
        }
        patientProfileRepository.save(patient);
    }

    @Override
    public FinancialTransaction processAdvanceDeposit(PaymentRequestDTO request, Long cashierUserId) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu nộp tạm ứng không hợp lệ.");
        }

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền tạm ứng phải lớn hơn 0.");
        }

        if (request.getPaymentMethod() == PaymentMethod.DEPOSIT_WALLET) {
            throw new IllegalArgumentException("Không thể nạp tiền tạm ứng bằng nguồn Ví tạm ứng (DEPOSIT_WALLET). Chỉ chấp nhận tiền mặt hoặc chuyển khoản.");
        }

        if (request.getProfileId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn hồ sơ bệnh nhân để nộp tạm ứng.");
        }
        if (request.getBranchId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn chi nhánh tiếp nhận tạm ứng.");
        }

        PatientProfile patient = patientProfileRepository.findByIdForUpdate(request.getProfileId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + request.getProfileId()));

        Branch branch = branchRepository.findById(request.getBranchId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh ID: " + request.getBranchId()));

        StaffProfile cashier = getValidStaffProfile(cashierUserId, branch.getBranchId());

        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.trim().isEmpty()) {
            idempotencyKey = idempotencyKey.trim();
            Optional<FinancialTransaction> existingOpt = financialTransactionRepository
                    .findByIdempotencyKeyNative(PAYMENT_AND_DEPOSIT_CATEGORY_NAMES, idempotencyKey);
            if (existingOpt != null && existingOpt.isPresent()) {
                FinancialTransaction existing = existingOpt.get();
                boolean matches = existing.getPatientProfile() != null && existing.getPatientProfile().getProfileId().equals(patient.getProfileId())
                        && existing.getBranch() != null && existing.getBranch().getBranchId().equals(branch.getBranchId())
                        && existing.getAmount().compareTo(request.getAmount()) == 0
                        && (request.getPaymentMethod() == null || existing.getPaymentMethod() == request.getPaymentMethod())
                        && existing.getPaymentType() == PaymentType.ADVANCE_DEPOSIT;

                if (matches) {
                    return existing;
                } else {
                    throw new IllegalStateException("Khóa giao dịch (idempotencyKey: " + idempotencyKey + ") đã được sử dụng cho giao dịch khác.");
                }
            }
        }

        if (request.getTransactionRef() != null && !request.getTransactionRef().trim().isEmpty()) {
            Optional<FinancialTransaction> existingRefOpt = financialTransactionRepository
                    .findByTransactionRefNative(request.getTransactionRef().trim());
            if (existingRefOpt != null && existingRefOpt.isPresent()) {
                FinancialTransaction existingRef = existingRefOpt.get();
                boolean matches = existingRef.getPatientProfile().getProfileId().equals(patient.getProfileId())
                        && existingRef.getAmount().compareTo(request.getAmount()) == 0
                        && existingRef.getPaymentType() == PaymentType.ADVANCE_DEPOSIT;
                if (matches) {
                    return existingRef;
                } else {
                    throw new IllegalStateException("Mã tham chiếu tạm ứng (" + request.getTransactionRef() + ") đã được sử dụng với nội dung khác.");
                }
            }
        }

        BigDecimal currentBalance = patient.getDepositBalance() != null ? patient.getDepositBalance() : BigDecimal.ZERO;
        patient.setDepositBalance(currentBalance.add(request.getAmount()));
        patientProfileRepository.save(patient);

        FinancialTransaction payment = new FinancialTransaction();
        payment.setDirection(FinancialDirection.IN);
        payment.setTxCategory(FinancialTxCategory.PATIENT_DEPOSIT);
        payment.setStatus(FinancialTxStatus.COMPLETED);
        payment.setTransactedAt(LocalDateTime.now());
        payment.setPaymentCode("TU" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setPatientProfile(patient);
        payment.setBranch(branch);
        payment.setCashier(cashier);
        if (cashier != null && cashier.getUser() != null) {
            payment.setCreatedBy(cashier.getUser());
        }
        payment.setPaymentType(PaymentType.ADVANCE_DEPOSIT);
        payment.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.CASH);
        payment.setAmount(request.getAmount());
        payment.setTransactionRef(request.getTransactionRef());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setNotes(request.getNotes() != null ? request.getNotes() : "Nạp tiền tạm ứng điều trị");
        if (request.getSignatureData() != null && !request.getSignatureData().isBlank()) {
            payment.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                    request.getSignatureData(), "deposit"));
        }

        attachBankTransferSnapshot(payment, request, branch,
                "TU" + patient.getProfileId() + " REF");

        FinancialTransaction saved = financialTransactionRepository.save(payment);
        if (saved == null) {
            saved = payment;
        }

        if (loyaltyService != null) {
            loyaltyService.recordPaymentPoints(saved);
        } else {
            updateLoyaltyAndTier(patient, request.getAmount(), null);
        }

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialTransaction> getPayments(
            Long branchId,
            PaymentType paymentType,
            PaymentMethod paymentMethod,
            String keyword,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        Collection<FinancialTxCategory> categories = paymentType == null
                ? PAYMENT_AND_DEPOSIT_CATEGORIES
                : List.of(paymentType == PaymentType.ADVANCE_DEPOSIT
                        ? FinancialTxCategory.PATIENT_DEPOSIT
                        : FinancialTxCategory.PATIENT_PAYMENT);
        Collection<FinancialPaymentMethod> methods = toFinancialPaymentMethods(paymentMethod);
        return financialTransactionRepository.findFilteredPatientTransactions(
                categories, branchId, methods, startDate, endDate, keyword, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getPaymentsByInvoiceId(Long invoiceId) {
        return financialTransactionRepository.findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtDesc(
                invoiceId, PAYMENT_AND_DEPOSIT_CATEGORIES);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getPatientDepositHistory(Long profileId) {
        return financialTransactionRepository.findByPatientProfile_ProfileIdAndTxCategoryInOrderByTransactedAtDesc(
                profileId, List.of(FinancialTxCategory.PATIENT_DEPOSIT));
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialTransaction> getPatientDepositHistory(Long profileId, List<Long> allowedBranchIds) {
        if (allowedBranchIds == null) {
            return getPatientDepositHistory(profileId);
        }
        if (allowedBranchIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return financialTransactionRepository.findByPatientAndBranchesAndCategories(
                profileId, allowedBranchIds, List.of(FinancialTxCategory.PATIENT_DEPOSIT));
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialTransaction getPaymentById(Long paymentId) {
        return financialTransactionRepository.findWithDetailsById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu thu ID: " + paymentId));
    }

    public static Collection<FinancialPaymentMethod> toFinancialPaymentMethods(PaymentMethod pm) {
        if (pm == null) {
            return null;
        }
        return switch (pm) {
            case CASH -> List.of(FinancialPaymentMethod.CASH);
            case BANK_TRANSFER -> List.of(FinancialPaymentMethod.BANK_TRANSFER, FinancialPaymentMethod.VIETQR);
            case POS_CARD -> List.of(FinancialPaymentMethod.CARD);
            case DEPOSIT_WALLET -> List.of(FinancialPaymentMethod.WALLET_DEPOSIT);
        };
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<Long, BigDecimal> snapshotPlanSettledAmountsForInvoice(Long invoiceId) {
        if (invoiceId == null || invoiceItemRepository == null) {
            return java.util.Collections.emptyMap();
        }
        List<InvoiceItem> planItems = invoiceItemRepository.findWithPlanDetailsByInvoiceId(invoiceId);
        if (planItems == null || planItems.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        java.util.Map<Long, BigDecimal> map = new java.util.LinkedHashMap<>();
        for (InvoiceItem ii : planItems) {
            TreatmentPlan plan = (ii.getPerformedService() != null && ii.getPerformedService().getPlanItem() != null)
                    ? ii.getPerformedService().getPlanItem().getPlan() : null;
            if (plan == null || plan.getPlanId() == null || plan.getStatus() == TreatmentPlanStatus.CANCELLED) {
                continue;
            }
            BigDecimal settled = computeSettledAmountForPlanItem(ii);
            map.merge(plan.getPlanId(), settled, BigDecimal::add);
        }
        return map;
    }

    @Override
    public void syncTreatmentPlansAfterInvoiceChange(Long invoiceId, java.util.Map<Long, BigDecimal> settledBefore) {
        if (invoiceId == null || invoiceItemRepository == null || treatmentPlanRepository == null) {
            return;
        }
        java.util.Map<Long, BigDecimal> settledAfter = snapshotPlanSettledAmountsForInvoice(invoiceId);
        java.util.Set<Long> affectedPlanIds = new java.util.LinkedHashSet<>();
        if (settledBefore != null) {
            affectedPlanIds.addAll(settledBefore.keySet());
        }
        affectedPlanIds.addAll(settledAfter.keySet());
        if (affectedPlanIds.isEmpty()) {
            return;
        }
        for (Long planId : affectedPlanIds) {
            BigDecimal before = settledBefore != null ? settledBefore.getOrDefault(planId, BigDecimal.ZERO) : BigDecimal.ZERO;
            BigDecimal after = settledAfter.getOrDefault(planId, BigDecimal.ZERO);
            BigDecimal delta = after.subtract(before);
            if (delta.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            TreatmentPlan plan = treatmentPlanRepository.findByIdForUpdate(planId).orElse(null);
            if (plan == null || plan.getStatus() == TreatmentPlanStatus.CANCELLED) {
                continue;
            }
            BigDecimal currentPaid = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
            BigDecimal updatedPaid = currentPaid.add(delta).max(BigDecimal.ZERO);
            BigDecimal estimated = plan.getEstimatedCost();
            if (estimated != null && estimated.compareTo(BigDecimal.ZERO) > 0 && updatedPaid.compareTo(estimated) > 0) {
                updatedPaid = estimated;
            }
            plan.setTotalPaidAmount(updatedPaid);
            recalculatePlanInstallments(plan);
            treatmentPlanRepository.save(plan);
        }
    }

    @Override
    public void reconcileTreatmentPlansFromInvoices(List<TreatmentPlan> plans) {
        if (plans == null || plans.isEmpty() || invoiceItemRepository == null || treatmentPlanRepository == null) {
            return;
        }
        List<Long> planIds = plans.stream()
                .filter(p -> p != null && p.getPlanId() != null && p.getStatus() != TreatmentPlanStatus.CANCELLED)
                .map(TreatmentPlan::getPlanId)
                .distinct()
                .toList();
        if (planIds.isEmpty()) {
            return;
        }
        List<InvoiceItem> items = invoiceItemRepository.findActivePlanInvoiceItems(planIds, InvoicePaymentStatus.CANCELLED);
        if (items == null || items.isEmpty()) {
            return;
        }
        java.util.Map<Long, BigDecimal> settledByPlan = new java.util.LinkedHashMap<>();
        for (InvoiceItem ii : items) {
            TreatmentPlan plan = (ii.getPerformedService() != null && ii.getPerformedService().getPlanItem() != null)
                    ? ii.getPerformedService().getPlanItem().getPlan() : null;
            if (plan == null || plan.getPlanId() == null) {
                continue;
            }
            BigDecimal settled = computeSettledAmountForPlanItem(ii);
            if (settled.compareTo(BigDecimal.ZERO) > 0) {
                settledByPlan.merge(plan.getPlanId(), settled, BigDecimal::add);
            }
        }
        for (TreatmentPlan tp : plans) {
            if (tp == null || tp.getPlanId() == null || tp.getStatus() == TreatmentPlanStatus.CANCELLED) {
                continue;
            }
            BigDecimal settledFromInvoices = settledByPlan.getOrDefault(tp.getPlanId(), BigDecimal.ZERO);
            BigDecimal currentPaid = tp.getTotalPaidAmount() != null ? tp.getTotalPaidAmount() : BigDecimal.ZERO;
            if (settledFromInvoices.compareTo(currentPaid) > 0) {
                BigDecimal estimated = tp.getEstimatedCost();
                BigDecimal targetPaid = (estimated != null && estimated.compareTo(BigDecimal.ZERO) > 0
                        && settledFromInvoices.compareTo(estimated) > 0)
                        ? estimated : settledFromInvoices;
                TreatmentPlan managed = treatmentPlanRepository.findByIdForUpdate(tp.getPlanId()).orElse(null);
                if (managed != null && managed.getStatus() != TreatmentPlanStatus.CANCELLED) {
                    BigDecimal managedPaid = managed.getTotalPaidAmount() != null ? managed.getTotalPaidAmount() : BigDecimal.ZERO;
                    if (targetPaid.compareTo(managedPaid) > 0) {
                        managed.setTotalPaidAmount(targetPaid);
                        recalculatePlanInstallments(managed);
                        treatmentPlanRepository.save(managed);
                    }
                }
                tp.setTotalPaidAmount(targetPaid);
                recalculatePlanInstallments(tp);
            }
        }
    }

    private BigDecimal computeSettledAmountForPlanItem(InvoiceItem ii) {
        if (ii == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal paid = ii.getPaidAmount() != null ? ii.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal payable = ii.getPayableAmount() != null ? ii.getPayableAmount() : BigDecimal.ZERO;
        BigDecimal gross = ii.getFinalAmount() != null ? ii.getFinalAmount() : payable;
        if (gross.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        boolean itemFullyPaid = ii.getPaymentStatus() == InvoiceItemPaymentStatus.PAID
                || (payable.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(payable) >= 0)
                || (payable.compareTo(BigDecimal.ZERO) == 0
                && ii.getInvoice() != null
                && ii.getInvoice().getPaymentStatus() == InvoicePaymentStatus.PAID);
        if (itemFullyPaid) {
            return gross;
        }
        return paid.compareTo(BigDecimal.ZERO) > 0 ? paid.min(gross) : BigDecimal.ZERO;
    }

    private void recalculatePlanInstallments(TreatmentPlan plan) {
        if (plan == null || plan.getInstallments() == null || plan.getInstallments().isEmpty()) {
            return;
        }
        BigDecimal unallocated = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
        LocalDate today = LocalDate.now();
        for (com.cvdcms.entity.vo.TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
            BigDecimal expected = inst.getExpectedAmount() != null ? inst.getExpectedAmount() : BigDecimal.ZERO;
            if (unallocated.compareTo(BigDecimal.ZERO) <= 0) {
                inst.setPaidAmount(BigDecimal.ZERO);
                inst.setStatus(inst.getExpectedDate() != null && inst.getExpectedDate().isBefore(today)
                        ? TreatmentPlanInstallmentStatus.OVERDUE
                        : TreatmentPlanInstallmentStatus.PENDING);
            } else if (unallocated.compareTo(expected) >= 0) {
                inst.setPaidAmount(expected);
                inst.setStatus(TreatmentPlanInstallmentStatus.PAID);
                unallocated = unallocated.subtract(expected);
            } else {
                inst.setPaidAmount(unallocated);
                inst.setStatus(TreatmentPlanInstallmentStatus.PARTIAL);
                unallocated = BigDecimal.ZERO;
            }
        }
        if (unallocated.compareTo(BigDecimal.ZERO) > 0) {
            com.cvdcms.entity.vo.TreatmentPlanInstallmentVO last = plan.getInstallments().get(plan.getInstallments().size() - 1);
            last.setPaidAmount((last.getPaidAmount() != null ? last.getPaidAmount() : BigDecimal.ZERO).add(unallocated));
        }
    }

    private static String formatPaymentMethodLabel(PaymentMethod method) {
        if (method == null) {
            return "Khác";
        }
        return switch (method) {
            case CASH -> "Tiền mặt";
            case BANK_TRANSFER -> "Chuyển khoản ngân hàng";
            case POS_CARD -> "Thẻ POS";
            case DEPOSIT_WALLET -> "Ví tạm ứng";
        };
    }

    private static String formatVndAmount(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return String.format(java.util.Locale.US, "%,.0f", amount);
    }
}
