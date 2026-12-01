package com.cvdcms.service;

import com.cvdcms.DTO.PatientDocumentView;
import com.cvdcms.DTO.PortalProfileForm;
import com.cvdcms.DTO.PortalProfileView;
import com.cvdcms.DTO.PortalRecordOverviewDTO;
import com.cvdcms.entity.enums.*;
import com.cvdcms.security.PortalAccess;

import com.cvdcms.entity.*;
import com.cvdcms.repository.PatientSearchRepository;
import com.cvdcms.repository.PatientVisitReadRepository;
import com.cvdcms.repository.PatientAuditRepository;
import com.cvdcms.DTO.VisitView;
import com.cvdcms.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Transactional
public class PortalPatientService {
    private final PortalAccess access;
    private final PatientProfileRepository profiles;
    private final AccountPatientProfileRepository links;
    private final BranchRepository branches;
    private final PatientSearchRepository duplicates;
    private final PatientVisitReadRepository visits;
    private final ClinicalExaminationRepository examinations;
    private final ExaminationDiagnosisRepository diagnoses;
    private final PerformedServiceRepository performed;
    private final PrescriptionRepository prescriptions;
    private final MedicalAttachmentRepository photos;
    private final TreatmentPlanRepository plans;
    private final PatientAuditRepository audit;
    private final ObjectMapper mapper;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;
    @Autowired(required = false)
    private InvoiceRepository invoiceRepository;
    @Autowired(required = false)
    private PatientDocumentStorageService documentStorageService;

    private static final Pattern FDI_TOOTH_PATTERN = Pattern.compile("\\b([1-8][1-8])\\b");
    private static final Set<String> VALID_FDI_TEETH = Set.of(
            "18", "17", "16", "15", "14", "13", "12", "11",
            "21", "22", "23", "24", "25", "26", "27", "28",
            "31", "32", "33", "34", "35", "36", "37", "38",
            "41", "42", "43", "44", "45", "46", "47", "48",
            "55", "54", "53", "52", "51", "61", "62", "63", "64", "65",
            "71", "72", "73", "74", "75", "85", "84", "83", "82", "81"
    );

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public PortalPatientService(PortalAccess access, PatientProfileRepository profiles,
            AccountPatientProfileRepository links, BranchRepository branches,
            PatientSearchRepository duplicates, PatientVisitReadRepository visits,
            ClinicalExaminationRepository examinations, ExaminationDiagnosisRepository diagnoses,
            PerformedServiceRepository performed, PrescriptionRepository prescriptions,
            PatientAuditRepository audit, MedicalAttachmentRepository photos,
            TreatmentPlanRepository plans, ObjectMapper mapper) {
        this.access = access; this.profiles = profiles; this.links = links; this.branches = branches;
        this.duplicates = duplicates; this.visits = visits; this.examinations = examinations;
        this.diagnoses = diagnoses; this.performed = performed; this.prescriptions = prescriptions;
        this.audit = audit; this.photos = photos; this.plans = plans; this.mapper = mapper;
    }

    public List<PortalProfileView> list(HttpSession session) {
        User user = access.requireUser(session);
        Map<Long, PortalProfileView> owned = new LinkedHashMap<>();
        links.findByAccount_UserIdOrderByProfile_ProfileIdDesc(user.getUserId())
                .forEach(link -> owned.put(link.getProfile().getProfileId(),
                        PortalProfileView.from(link.getProfile(),
                                link.getAccessType() == AccountPatientProfile.AccessType.SELF)));
        // Hồ sơ tạo qua luồng /profile cũ được gắn vào cùng bảng quyền khi mở portal.
        profiles.findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(user.getUserId())
                .forEach(profile -> {
                    if (links.findByProfile_ProfileId(profile.getProfileId()).isEmpty()) {
                        AccountPatientProfile link = new AccountPatientProfile();
                        link.setAccount(user);
                        link.setProfile(profile);
                        link.setAccessType(Boolean.TRUE.equals(profile.getIsDefault())
                                ? AccountPatientProfile.AccessType.SELF
                                : AccountPatientProfile.AccessType.DEPENDENT);
                        links.save(link);
                        owned.putIfAbsent(profile.getProfileId(),
                                PortalProfileView.from(profile, Boolean.TRUE.equals(profile.getIsDefault())));
                    }
                });

        // 1. Tự động liên kết nếu tìm thấy hồ sơ có cùng số điện thoại và chưa thuộc tài khoản nào
        if (owned.isEmpty() && user.getPhoneNumber() != null && !user.getPhoneNumber().isBlank()) {
            for (PatientProfile p : profiles.findByPhoneNumber(user.getPhoneNumber())) {
                if (p.getUser() == null && links.findByProfile_ProfileId(p.getProfileId()).isEmpty()) {
                    p.setUser(user);
                    if (owned.isEmpty()) p.setIsDefault(true);
                    profiles.save(p);
                    AccountPatientProfile link = new AccountPatientProfile();
                    link.setAccount(user);
                    link.setProfile(p);
                    link.setAccessType(Boolean.TRUE.equals(p.getIsDefault())
                            ? AccountPatientProfile.AccessType.SELF
                            : AccountPatientProfile.AccessType.DEPENDENT);
                    links.save(link);
                    owned.putIfAbsent(p.getProfileId(),
                            PortalProfileView.from(p, Boolean.TRUE.equals(p.getIsDefault())));
                }
            }
        }

        // 2. Nếu tài khoản bệnh nhân vẫn chưa có bất kỳ hồ sơ nào, tự động khởi tạo hồ sơ cá nhân ban đầu
        if (owned.isEmpty()) {
            Branch defaultBranch = branches.findByIsActiveTrueOrderByBranchNameAsc().stream().findFirst().orElse(null);
            if (defaultBranch != null) {
                PatientProfile starter = new PatientProfile();
                starter.setUser(user);
                starter.setPatientCode("BN" + String.format("%06d", user.getUserId()));
                starter.setFullName(user.getUsername() != null ? user.getUsername() : "Bệnh nhân");
                starter.setPhoneNumber(user.getPhoneNumber() != null ? user.getPhoneNumber() : "0900000000");
                starter.setDob(LocalDate.of(2000, 1, 1));
                starter.setGender("Khác");
                starter.setAddress("Chưa cập nhật địa chỉ");
                starter.setPreferredBranch(defaultBranch);
                starter.setIsDefault(true);
                starter.setStatus("ACTIVE");
                starter = profiles.save(starter);

                AccountPatientProfile link = new AccountPatientProfile();
                link.setAccount(user);
                link.setProfile(starter);
                link.setAccessType(AccountPatientProfile.AccessType.SELF);
                links.save(link);
                owned.put(starter.getProfileId(), PortalProfileView.from(starter, true));
            }
        }

        return owned.values().stream()
                .sorted(Comparator.comparing(PortalProfileView::self).reversed()
                        .thenComparing(Comparator.comparing(PortalProfileView::defaultProfile).reversed())
                        .thenComparing(PortalProfileView::id, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PortalProfileView get(HttpSession session, Long id) {
        PatientProfile profile = access.requireProfile(access.requireUser(session), id);
        return view(profile);
    }

    @Transactional(readOnly = true)
    public List<Branch> branches(HttpSession session) {
        access.requireUser(session);
        return branches.findByIsActiveTrueOrderByBranchNameAsc();
    }

    @Transactional(readOnly = true)
    public boolean hasDuplicateCandidates(
            HttpSession session, String name, LocalDate dob, String phone, Long excludeId) {
        access.requireUser(session);
        String normalizedName = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        String normalizedPhone = phone == null ? "" : phone.trim();
        if (normalizedPhone.isEmpty() && (normalizedName.isEmpty() || dob == null)) return false;
        return duplicates.candidates(null, normalizedPhone, dob, normalizedName, PageRequest.of(0, 15))
                .stream().anyMatch(p -> !p.getProfileId().equals(excludeId));
    }

    public PortalProfileView create(HttpSession session, PortalProfileForm form) {
        User user = access.requireUser(session);
        Branch branch = activeBranch(form.branchId());
        requireDuplicateConfirmation(session, form, null);
        PatientProfile profile = new PatientProfile();
        profile.setUser(user);
        profile.setPatientCode("BN" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        profile.setIsDefault(false);
        profile.setStatus("ACTIVE");
        profile.setMedicalHistoryCompleted(false);
        apply(profile, form, branch);
        profiles.saveAndFlush(profile);
        AccountPatientProfile link = new AccountPatientProfile();
        link.setAccount(user);
        link.setProfile(profile);
        link.setAccessType(AccountPatientProfile.AccessType.DEPENDENT);
        links.save(link);
        audit(user, profile, "CREATE_DEPENDENT", null, snapshot(profile));
        return view(profile);
    }

    public PortalProfileView update(HttpSession session, Long id, PortalProfileForm form) {
        User user = access.requireUser(session);
        PatientProfile profile = access.requireProfile(user, id);
        Branch branch = activeBranch(form.branchId());
        requireDuplicateConfirmation(session, form, id);
        Map<String, Object> before = snapshot(profile);
        apply(profile, form, branch);
        profiles.save(profile);
        audit(user, profile, "UPDATE_DEPENDENT", before, snapshot(profile));
        return view(profile);
    }

    @Transactional(readOnly = true)
    public List<VisitView> visits(HttpSession session, Long id) {
        access.requireProfile(access.requireUser(session), id);
        return visits.forPatient(id).stream().map(VisitView::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PhotoView> photos(HttpSession session, Long id) {
        access.requireProfile(access.requireUser(session), id);
        return photos.findByOwnerTypeAndPatientProfile_ProfileIdOrderByCreatedAtDesc(
                        com.cvdcms.entity.enums.AttachmentOwnerType.CLINICAL_PHOTO, id).stream()
                .map(photo -> {
                    var meta = photo.getFileMeta();
                    return new PhotoView(
                            photo.getFileUrl(),
                            meta != null ? meta.getCaption() : null,
                            photo.getVisit() == null ? null : photo.getVisit().getVisitCode(),
                            meta != null && meta.getPhotoStage() != null ? meta.getPhotoStage() : "BEFORE",
                            meta != null && meta.getPhotoCategory() != null ? meta.getPhotoCategory() : "INTRAORAL",
                            meta != null && meta.getCapturedAt() != null ? meta.getCapturedAt() : photo.getCreatedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlanView> plans(HttpSession session, Long id) {
        access.requireProfile(access.requireUser(session), id);
        return plans.findByProfileIdWithDetails(id).stream()
                .filter(plan -> plan.getStatus() != com.cvdcms.entity.enums.TreatmentPlanStatus.DRAFT)
                .map(plan -> new PlanView(plan.getPlanCode(), plan.getPlanName(), plan.getStatus().name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public VisitDetails visit(HttpSession session, Long id, Long visitId) {
        access.requireProfile(access.requireUser(session), id);
        Visit visit = visits.oneForPatient(id, visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new VisitDetails(VisitView.from(visit),
                examinations.findByVisit_VisitId(visitId).map(ClinicalExamination::getSummaryAssessment).orElse(null),
                diagnoses.findByVisit_VisitId(visitId).stream().map(ExaminationDiagnosis::getDiagnosisText).toList(),
                performed.findByVisitIdWithDetails(visitId).stream().map(item -> item.getService().getServiceName()).toList(),
                prescriptions.findByVisit_VisitIdOrderByCreatedAtDesc(visitId).stream().map(Prescription::getPrescriptionCode).toList());
    }

    @Transactional(readOnly = true)
    public PortalRecordOverviewDTO overview(HttpSession session, Long id) {
        User user = access.requireUser(session);
        PatientProfile profile = access.requireProfile(user, id);

        PortalRecordOverviewDTO.ProfileSummary profileSummary = buildProfileSummary(profile);

        // 1. Lượt khám, chẩn đoán, thủ thuật & đơn thuốc theo hồ sơ
        List<Visit> rawVisits = visits.forPatient(id);
        Map<Long, String> assessmentByVisit = new HashMap<>();
        try {
            for (ClinicalExamination exam : examinations.findByProfileIdWithDetails(id)) {
                if (exam.getVisit() != null && exam.getSummaryAssessment() != null && !exam.getSummaryAssessment().isBlank()) {
                    assessmentByVisit.put(exam.getVisit().getVisitId(), exam.getSummaryAssessment().trim());
                }
            }
        } catch (Exception ignored) {
        }

        List<ExaminationDiagnosis> allDiagnoses = List.of();
        try {
            allDiagnoses = diagnoses.findByProfileIdWithDetails(id);
        } catch (Exception ignored) {
        }
        Map<Long, List<PortalRecordOverviewDTO.DiagnosisItem>> diagByVisit = new LinkedHashMap<>();
        for (ExaminationDiagnosis d : allDiagnoses) {
            if (d.getVisit() == null) continue;
            diagByVisit.computeIfAbsent(d.getVisit().getVisitId(), k -> new ArrayList<>())
                    .add(new PortalRecordOverviewDTO.DiagnosisItem(
                            d.getIcd10Disease() != null ? d.getIcd10Disease().getIcd10Code() : null,
                            d.getDiagnosisText(),
                            labelDiagnosisType(d.getDiagnosisType()),
                            d.getToothNumbers()
                    ));
        }

        List<PerformedService> allPerformed = List.of();
        try {
            allPerformed = performed.findByProfileIdWithDetails(id);
        } catch (Exception ignored) {
        }
        Map<Long, List<PortalRecordOverviewDTO.PerformedItem>> perfByVisit = new LinkedHashMap<>();
        for (PerformedService ps : allPerformed) {
            if (ps.getVisit() == null) continue;
            perfByVisit.computeIfAbsent(ps.getVisit().getVisitId(), k -> new ArrayList<>())
                    .add(new PortalRecordOverviewDTO.PerformedItem(
                            ps.getService() != null ? ps.getService().getServiceName() : "Thủ thuật nha khoa",
                            ps.getStepName(),
                            ps.getToothNumbers(),
                            ps.getQuantity() != null ? ps.getQuantity() : BigDecimal.ONE,
                            ps.getFinalPrice() != null ? ps.getFinalPrice() : BigDecimal.ZERO,
                            ps.getDoctor() != null ? ps.getDoctor().getFullName() : null,
                            ps.getCompletedAt(),
                            ps.getClinicalNotes()
                    ));
        }

        List<Prescription> rawPrescriptions = prescriptions.findByPatientProfile_ProfileIdOrderByCreatedAtDesc(id);
        Map<Long, List<String>> rxCodesByVisit = new LinkedHashMap<>();
        List<PortalRecordOverviewDTO.PrescriptionCard> prescriptionCards = new ArrayList<>();
        for (Prescription rx : rawPrescriptions) {
            if (rx.getVisit() != null) {
                rxCodesByVisit.computeIfAbsent(rx.getVisit().getVisitId(), k -> new ArrayList<>())
                        .add(rx.getPrescriptionCode());
            }
            List<PortalRecordOverviewDTO.PrescriptionLine> rxLines = rx.getItems() == null ? List.of() :
                    rx.getItems().stream().map(it -> new PortalRecordOverviewDTO.PrescriptionLine(
                            it.getDrugName(),
                            it.getDosage(),
                            it.getQuantity(),
                            it.getUnit(),
                            it.getDurationDays(),
                            it.getUsageInstruction()
                    )).toList();
            prescriptionCards.add(new PortalRecordOverviewDTO.PrescriptionCard(
                    rx.getPrescriptionId(),
                    rx.getPrescriptionCode(),
                    rx.getVisit() != null ? rx.getVisit().getVisitCode() : null,
                    rx.getBranch() != null ? rx.getBranch().getBranchName() : null,
                    rx.getDoctor() != null ? rx.getDoctor().getFullName() : null,
                    rx.getDiagnosisText(),
                    rx.getAdviceNotes(),
                    rx.getFollowupDate(),
                    rx.getStatus() != null ? rx.getStatus().name() : "PENDING",
                    labelPrescriptionStatus(rx.getStatus() != null ? rx.getStatus().name() : null),
                    rx.getCreatedAt(),
                    rxLines
            ));
        }

        List<PortalRecordOverviewDTO.VisitCard> visitCards = rawVisits.stream().map(v -> {
            Long vid = v.getVisitId();
            String stName = v.getStatus() != null ? v.getStatus().name() : "WAITING";
            return new PortalRecordOverviewDTO.VisitCard(
                    vid,
                    v.getVisitCode(),
                    v.getCheckInAt(),
                    v.getBranch() != null ? v.getBranch().getBranchName() : null,
                    v.getPrimaryDoctor() != null ? v.getPrimaryDoctor().getFullName() : null,
                    stName,
                    labelVisitStatus(stName),
                    "COMPLETED".equalsIgnoreCase(stName),
                    "IN_EXAM".equalsIgnoreCase(stName) || "IN_TREATMENT".equalsIgnoreCase(stName),
                    v.getInitialSymptoms(),
                    assessmentByVisit.get(vid),
                    diagByVisit.getOrDefault(vid, List.of()),
                    perfByVisit.getOrDefault(vid, List.of()),
                    rxCodesByVisit.getOrDefault(vid, List.of())
            );
        }).toList();

        // 2. Phác đồ điều trị (chỉ hiển thị phác đồ đã công bố, loại bỏ DRAFT nội bộ của bác sĩ)
        List<TreatmentPlan> visiblePlans = plans.findByProfileIdWithDetails(id).stream()
                .filter(p -> p.getStatus() != TreatmentPlanStatus.DRAFT)
                .toList();

        List<PortalRecordOverviewDTO.PlanCard> planCards = new ArrayList<>();
        for (TreatmentPlan plan : visiblePlans) {
            List<TreatmentPlanStage> sortedStages = plan.getStages() == null ? List.of() :
                    plan.getStages().stream()
                            .sorted(Comparator.comparing(TreatmentPlanStage::getStageOrder,
                                    Comparator.nullsLast(Comparator.naturalOrder())))
                            .toList();

            int totalItems = 0;
            int completedItems = 0;
            List<PortalRecordOverviewDTO.PlanStageItem> stageItems = new ArrayList<>();
            for (TreatmentPlanStage st : sortedStages) {
                List<PortalRecordOverviewDTO.PlanStepItem> stepItems = new ArrayList<>();
                if (st.getItems() != null) {
                    for (TreatmentPlanItem it : st.getItems()) {
                        if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED) continue;
                        totalItems++;
                        if (it.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                            completedItems++;
                        }
                        stepItems.add(new PortalRecordOverviewDTO.PlanStepItem(
                                it.getPlanItemId(),
                                it.getService() != null ? it.getService().getServiceName() : "Dịch vụ điều trị",
                                it.getStepName(),
                                it.getToothNumbers(),
                                it.getQuantity() != null ? it.getQuantity() : BigDecimal.ONE,
                                it.getEstimatedPrice() != null ? it.getEstimatedPrice() : BigDecimal.ZERO,
                                it.getStatus() != null ? it.getStatus().name() : "PLANNED",
                                labelPlanItemStatus(it.getStatus()),
                                it.getCompletedAt()
                        ));
                    }
                }
                stageItems.add(new PortalRecordOverviewDTO.PlanStageItem(
                        st.getStageId(),
                        st.getStageOrder(),
                        st.getStageName(),
                        st.getDescription(),
                        st.getStatus() != null ? st.getStatus().name() : "PENDING",
                        labelPlanStageStatus(st.getStatus()),
                        st.getExpectedEndDate(),
                        stepItems
                ));
            }
            int progress = totalItems > 0 ? Math.round((completedItems * 100.0f) / totalItems) : 0;
            planCards.add(new PortalRecordOverviewDTO.PlanCard(
                    plan.getPlanId(),
                    plan.getPlanCode(),
                    plan.getPlanName(),
                    plan.getDoctor() != null ? plan.getDoctor().getFullName() : null,
                    plan.getBranch() != null ? plan.getBranch().getBranchName() : null,
                    plan.getStatus() != null ? plan.getStatus().name() : "PROPOSED",
                    labelPlanStatus(plan.getStatus()),
                    plan.getStartDate(),
                    plan.getExpectedEndDate(),
                    plan.getCreatedAt(),
                    plan.getNotes(),
                    plan.getEstimatedCost(),
                    plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO,
                    plan.getRemainingCost(),
                    totalItems,
                    completedItems,
                    progress,
                    stageItems
            ));
        }

        // 3. Sơ đồ răng FDI tổng hợp cho khách hàng
        List<PortalRecordOverviewDTO.ToothSummary> toothSummaries = buildToothSummaries(allDiagnoses, allPerformed, visiblePlans);

        // 4. Lịch hẹn của hồ sơ
        List<Appointment> rawAppointments = appointmentRepository != null
                ? appointmentRepository.findByProfileIdWithDetails(id) : List.of();
        List<PortalRecordOverviewDTO.AppointmentCard> appointmentCards = rawAppointments.stream().map(a ->
                new PortalRecordOverviewDTO.AppointmentCard(
                        a.getAppointmentId(),
                        a.getAppointmentCode(),
                        a.getAppointmentDate(),
                        a.getExpectedTime(),
                        labelSession(a.getPreferredSession() != null ? a.getPreferredSession().name() : null),
                        a.getBranch() != null ? a.getBranch().getBranchName() : null,
                        a.getDoctor() != null ? a.getDoctor().getFullName() : null,
                        a.getService() != null ? a.getService().getServiceName() : null,
                        a.getInitialSymptoms(),
                        a.getStatus() != null ? a.getStatus().name() : "PENDING",
                        labelAppointmentStatus(a.getStatus())
                )).toList();

        // 5. Giấy tờ CCCD / BHYT đã lưu
        List<PatientDocumentView> rawDocs = documentStorageService != null ? documentStorageService.list(id) : List.of();
        List<PortalRecordOverviewDTO.DocumentItem> documentItems = rawDocs.stream()
                .map(d -> toDocumentItem(id, d))
                .toList();

        // 6. Ảnh lâm sàng & phim X-Quang
        List<PortalRecordOverviewDTO.PhotoItem> photoItems = photos.findByOwnerTypeAndPatientProfile_ProfileIdOrderByCreatedAtDesc(
                        com.cvdcms.entity.enums.AttachmentOwnerType.CLINICAL_PHOTO, id)
                .stream()
                .map(photo -> {
                    var meta = photo.getFileMeta();
                    String stageCode = meta != null && meta.getPhotoStage() != null ? meta.getPhotoStage() : "BEFORE";
                    String catCode = meta != null && meta.getPhotoCategory() != null ? meta.getPhotoCategory() : "INTRAORAL";
                    return new PortalRecordOverviewDTO.PhotoItem(
                            photo.getFileUrl(),
                            meta != null ? meta.getCaption() : null,
                            photo.getVisit() == null ? null : photo.getVisit().getVisitCode(),
                            stageCode,
                            labelPhotoStage(stageCode),
                            catCode,
                            labelPhotoCategory(catCode),
                            meta != null && meta.getCapturedAt() != null ? meta.getCapturedAt() : photo.getCreatedAt()
                    );
                }).toList();

        // 7. Hóa đơn & Tổng hợp tài chính cá nhân (chỉ dữ liệu biên lai của khách, ẩn log nội bộ)
        List<Invoice> rawInvoices = invoiceRepository != null
                ? invoiceRepository.findByPatientProfile_ProfileIdOrderByIssuedAtDesc(id) : List.of();
        BigDecimal totalIncurred = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;
        int unpaidCount = 0;
        List<PortalRecordOverviewDTO.InvoiceCard> invoiceCards = new ArrayList<>();

        for (Invoice inv : rawInvoices) {
            if (inv.getStatus() != InvoiceStatus.CANCELLED) {
                if (inv.getTotalAmount() != null) totalIncurred = totalIncurred.add(inv.getTotalAmount());
                if (inv.getPaidAmount() != null) totalPaid = totalPaid.add(inv.getPaidAmount());
                if (inv.getRemainingDebt() != null) {
                    totalDebt = totalDebt.add(inv.getRemainingDebt());
                    if (inv.getRemainingDebt().compareTo(BigDecimal.ZERO) > 0) unpaidCount++;
                }
            }
            List<PortalRecordOverviewDTO.InvoiceLine> lines = inv.getItems() == null ? List.of() :
                    inv.getItems().stream()
                            .sorted(Comparator.comparing(InvoiceItem::getLineOrder, Comparator.nullsLast(Comparator.naturalOrder())))
                            .map(it -> new PortalRecordOverviewDTO.InvoiceLine(
                                    it.getItemType() != null ? it.getItemType().name() : "SERVICE",
                                    it.getItemName(),
                                    it.getQuantity() != null ? it.getQuantity() : BigDecimal.ONE,
                                    it.getUnit(),
                                    it.getUnitPrice() != null ? it.getUnitPrice() : BigDecimal.ZERO,
                                    it.getDiscountAmount() != null ? it.getDiscountAmount() : BigDecimal.ZERO,
                                    it.getPayableAmount() != null ? it.getPayableAmount() : BigDecimal.ZERO,
                                    it.getUsageInstruction()
                            )).toList();

            String invType = inv.getInvoiceType() != null ? inv.getInvoiceType().name() : "SERVICE";
            String payStatus = inv.getPaymentStatus() != null ? inv.getPaymentStatus().name() : "UNPAID";
            invoiceCards.add(new PortalRecordOverviewDTO.InvoiceCard(
                    inv.getInvoiceId(),
                    inv.getInvoiceCode(),
                    invType,
                    labelInvoiceType(invType),
                    inv.getIssuedAt(),
                    inv.getBranch() != null ? inv.getBranch().getBranchName() : null,
                    inv.getVisit() != null ? inv.getVisit().getVisitCode() : null,
                    inv.getTotalServiceAmount() != null ? inv.getTotalServiceAmount() : BigDecimal.ZERO,
                    inv.getTotalMedicineAmount() != null ? inv.getTotalMedicineAmount() : BigDecimal.ZERO,
                    inv.getSurchargeAmount() != null ? inv.getSurchargeAmount() : BigDecimal.ZERO,
                    inv.getTotalDiscount(),
                    inv.getTotalAmount() != null ? inv.getTotalAmount() : BigDecimal.ZERO,
                    inv.getPaidAmount() != null ? inv.getPaidAmount() : BigDecimal.ZERO,
                    inv.getRemainingDebt() != null ? inv.getRemainingDebt() : BigDecimal.ZERO,
                    payStatus,
                    labelInvoicePaymentStatus(payStatus),
                    inv.getStatus() != null ? inv.getStatus().name() : "CONFIRMED",
                    lines
            ));
        }

        PortalRecordOverviewDTO.FinanceSummary financeSummary = new PortalRecordOverviewDTO.FinanceSummary(
                totalIncurred,
                totalPaid,
                totalDebt,
                profileSummary.depositBalance(),
                invoiceCards.size(),
                unpaidCount
        );

        return new PortalRecordOverviewDTO(
                profileSummary,
                financeSummary,
                visitCards,
                toothSummaries,
                planCards,
                prescriptionCards,
                appointmentCards,
                documentItems,
                photoItems,
                invoiceCards
        );
    }

    public PortalRecordOverviewDTO.ProfileSummary updateHealthNotes(
            HttpSession session, Long id, PortalRecordOverviewDTO.HealthNotesRequest req) {
        User user = access.requireUser(session);
        PatientProfile profile = access.requireProfile(user, id);

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("allergyDetails", profile.getAllergyDetails());
        before.put("underlyingDiseaseDetails", profile.getUnderlyingDiseaseDetails());
        before.put("cardiovascularDetails", profile.getCardiovascularDetails());

        String allergy = req == null ? null : blank(req.allergyDetails());
        String underlying = req == null ? null : blank(req.underlyingDiseaseDetails());
        String cardio = req == null ? null : blank(req.cardiovascularDetails());

        profile.setAllergyDetails(allergy);
        profile.setHasAllergies(allergy != null);
        profile.setUnderlyingDiseaseDetails(underlying);
        profile.setHasUnderlyingDisease(underlying != null);
        profile.setCardiovascularDetails(cardio);
        profile.setHasCardiovascularDisease(cardio != null);
        profile.setMedicalHistoryCompleted(true);
        profiles.save(profile);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("allergyDetails", allergy);
        after.put("underlyingDiseaseDetails", underlying);
        after.put("cardiovascularDetails", cardio);
        audit(user, profile, "PORTAL_UPDATE_HEALTH_NOTES", before, after);

        return buildProfileSummary(profile);
    }

    public PortalRecordOverviewDTO.DocumentItem uploadDocument(
            HttpSession session, Long id, DocumentType type, MultipartFile file) {
        if (documentStorageService == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chức năng tải giấy tờ hiện chưa sẵn sàng.");
        }
        User user = access.requireUser(session);
        PatientProfile profile = access.requireProfile(user, id);
        PatientDocumentView saved = documentStorageService.upload(profile.getProfileId(), user, type, file);
        audit(user, profile, "PORTAL_UPLOAD_DOCUMENT", null, Map.of(
                "documentId", saved.id(),
                "type", saved.type().name(),
                "name", saved.name()
        ));
        return toDocumentItem(profile.getProfileId(), saved);
    }

    @Transactional(readOnly = true)
    public PatientDocumentStorageService.PatientDocumentFile downloadDocument(HttpSession session, Long id, Long docId) {
        if (documentStorageService == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        access.requireProfile(access.requireUser(session), id);
        return documentStorageService.download(id, docId);
    }

    private PortalRecordOverviewDTO.ProfileSummary buildProfileSummary(PatientProfile profile) {
        boolean self = isSelf(profile);
        String rawGender = profile.getGender();
        String genderVi = switch (String.valueOf(rawGender).trim().toUpperCase(Locale.ROOT)) {
            case "MALE", "NAM", "M" -> "Nam";
            case "FEMALE", "NU", "NỮ", "F" -> "Nữ";
            default -> rawGender != null && !rawGender.isBlank() ? rawGender : "Chưa cập nhật";
        };
        String genderShort = "Nữ".equalsIgnoreCase(genderVi) ? "N" : "M";
        Integer age = profile.getDob() != null ? Period.between(profile.getDob(), LocalDate.now()).getYears() : null;

        Branch br = profile.getPreferredBranch();
        String tierName = profile.getMembershipTier() != null ? profile.getMembershipTier().getTierName() : "Thành viên tiêu chuẩn";
        BigDecimal deposit = profile.getDepositBalance() != null ? profile.getDepositBalance() : BigDecimal.ZERO;
        String email = self && profile.getUser() != null ? profile.getUser().getEmail() : null;

        return new PortalRecordOverviewDTO.ProfileSummary(
                profile.getProfileId(),
                profile.getPatientCode(),
                profile.getAvatarUrl(),
                profile.getFullName(),
                profile.getDob(),
                age,
                genderVi,
                genderShort,
                profile.getPhoneNumber(),
                email,
                profile.getAddress(),
                br != null ? br.getBranchId() : null,
                br != null ? br.getBranchName() : null,
                br != null ? br.getPhone() : null,
                br != null ? br.getAddress() : null,
                profile.getIdCardNumber(),
                profile.getHealthInsuranceNumber(),
                profile.getGuardianName(),
                profile.getGuardianPhone(),
                profile.getGuardianRelationship(),
                self,
                Boolean.TRUE.equals(profile.getIsDefault()),
                profile.getStatus(),
                tierName,
                deposit,
                profile.getAllergyDetails(),
                profile.getUnderlyingDiseaseDetails(),
                profile.getCardiovascularDetails(),
                Boolean.TRUE.equals(profile.getMedicalHistoryCompleted()),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }

    private PortalRecordOverviewDTO.DocumentItem toDocumentItem(Long profileId, PatientDocumentView d) {
        String typeName = d.type() != null ? d.type().name() : "ID_CARD";
        String typeLabel = "ID_CARD".equals(typeName) ? "CCCD / Định danh" : "Thẻ BHYT";
        return new PortalRecordOverviewDTO.DocumentItem(
                d.id(),
                typeName,
                typeLabel,
                d.name(),
                d.fileType(),
                d.uploadedAt(),
                "/portal/patients/" + profileId + "/documents/" + d.id()
        );
    }

    private List<PortalRecordOverviewDTO.ToothSummary> buildToothSummaries(
            List<ExaminationDiagnosis> diags,
            List<PerformedService> perfs,
            List<TreatmentPlan> visiblePlans) {
        Map<String, LinkedHashSet<String>> diagMap = new LinkedHashMap<>();
        Map<String, LinkedHashSet<String>> procMap = new LinkedHashMap<>();
        Map<String, LinkedHashSet<String>> planMap = new LinkedHashMap<>();

        if (diags != null) {
            for (ExaminationDiagnosis d : diags) {
                if (d.getToothNumbers() == null) continue;
                String label = (d.getIcd10Disease() != null ? "[" + d.getIcd10Disease().getIcd10Code() + "] " : "")
                        + (d.getDiagnosisText() != null ? d.getDiagnosisText() : "");
                for (String tooth : extractFdiTeeth(d.getToothNumbers())) {
                    if (!label.isBlank()) diagMap.computeIfAbsent(tooth, k -> new LinkedHashSet<>()).add(label.trim());
                }
            }
        }
        if (perfs != null) {
            for (PerformedService ps : perfs) {
                if (ps.getToothNumbers() == null) continue;
                String svcName = ps.getService() != null ? ps.getService().getServiceName() : "Thủ thuật";
                String label = ps.getStepName() != null && !ps.getStepName().isBlank()
                        ? svcName + " — " + ps.getStepName() : svcName;
                for (String tooth : extractFdiTeeth(ps.getToothNumbers())) {
                    procMap.computeIfAbsent(tooth, k -> new LinkedHashSet<>()).add(label);
                }
            }
        }
        if (visiblePlans != null) {
            for (TreatmentPlan plan : visiblePlans) {
                if (plan.getStages() == null) continue;
                for (TreatmentPlanStage st : plan.getStages()) {
                    if (st.getItems() == null) continue;
                    for (TreatmentPlanItem it : st.getItems()) {
                        if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED || it.getToothNumbers() == null) continue;
                        String svcName = it.getService() != null ? it.getService().getServiceName() : "Dịch vụ";
                        String label = it.getStepName() != null && !it.getStepName().isBlank()
                                ? svcName + " (" + it.getStepName() + ")" : svcName;
                        for (String tooth : extractFdiTeeth(it.getToothNumbers())) {
                            if (it.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                                procMap.computeIfAbsent(tooth, k -> new LinkedHashSet<>()).add(label);
                            } else {
                                planMap.computeIfAbsent(tooth, k -> new LinkedHashSet<>()).add(label);
                            }
                        }
                    }
                }
            }
        }

        Set<String> allTeeth = new TreeSet<>();
        allTeeth.addAll(diagMap.keySet());
        allTeeth.addAll(procMap.keySet());
        allTeeth.addAll(planMap.keySet());

        List<PortalRecordOverviewDTO.ToothSummary> result = new ArrayList<>();
        for (String tooth : allTeeth) {
            List<String> ds = new ArrayList<>(diagMap.getOrDefault(tooth, new LinkedHashSet<>()));
            List<String> ps = new ArrayList<>(procMap.getOrDefault(tooth, new LinkedHashSet<>()));
            List<String> pls = new ArrayList<>(planMap.getOrDefault(tooth, new LinkedHashSet<>()));
            String state = !pls.isEmpty() ? "PLANNED" : (!ps.isEmpty() ? "TREATED" : "DIAGNOSED");
            result.add(new PortalRecordOverviewDTO.ToothSummary(tooth, state, ds, ps, pls));
        }
        return result;
    }

    private List<String> extractFdiTeeth(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("toàn hàm") || lower.contains("toan ham")) return List.of();
        List<String> found = new ArrayList<>();
        Matcher m = FDI_TOOTH_PATTERN.matcher(raw);
        while (m.find()) {
            String code = m.group(1);
            if (VALID_FDI_TEETH.contains(code)) found.add(code);
        }
        return found;
    }

    private String labelDiagnosisType(DiagnosisType type) {
        if (type == null) return "Chẩn đoán";
        return switch (type) {
            case MAIN -> "Chẩn đoán chính";
            case SECONDARY -> "Chẩn đoán kèm theo";
            case DIFFERENTIAL -> "Phân biệt";
        };
    }

    private String labelVisitStatus(String status) {
        if (status == null) return "Đang xử lý";
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "WAITING" -> "Chờ khám";
            case "IN_EXAM" -> "Đang khám";
            case "WAITING_PARACLINICAL" -> "Chờ chụp phim / CLS";
            case "WAITING_RESULT" -> "Chờ kết quả";
            case "IN_TREATMENT" -> "Đang điều trị";
            case "WAITING_PAYMENT" -> "Chờ thanh toán";
            case "COMPLETED" -> "Đã hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    private String labelPlanStatus(TreatmentPlanStatus st) {
        if (st == null) return "Đang theo dõi";
        return switch (st) {
            case DRAFT -> "Bản nháp";
            case PROPOSED -> "Bác sĩ tư vấn";
            case ACCEPTED -> "Đã thống nhất";
            case IN_PROGRESS -> "Đang điều trị";
            case COMPLETED -> "Đã hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    private String labelPlanStageStatus(TreatmentPlanStageStatus st) {
        if (st == null) return "Chờ thực hiện";
        return switch (st) {
            case PENDING -> "Chờ thực hiện";
            case IN_PROGRESS -> "Đang thực hiện";
            case COMPLETED -> "Hoàn thành";
            case SKIPPED -> "Bỏ qua";
        };
    }

    private String labelPlanItemStatus(TreatmentPlanItemStatus st) {
        if (st == null) return "Dự kiến";
        return switch (st) {
            case PLANNED -> "Dự kiến";
            case IN_PROGRESS -> "Đang làm";
            case COMPLETED -> "Đã thực hiện";
            case CANCELLED -> "Đã hủy";
        };
    }

    private String labelPrescriptionStatus(String status) {
        if (status == null) return "Đã kê đơn";
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "PENDING" -> "Mới kê";
            case "DISPENSED", "COMPLETED" -> "Đã cấp thuốc";
            case "CANCELLED" -> "Đã hủy";
            default -> "Đã kê đơn";
        };
    }

    private String labelAppointmentStatus(AppointmentStatus st) {
        if (st == null) return "Chờ xác nhận";
        return switch (st) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case CHECKED_IN -> "Đã tiếp đón";
            case COMPLETED -> "Đã hoàn thành";
            case CANCELLED -> "Đã hủy";
            case NO_SHOW -> "Vắng mặt";
        };
    }

    private String labelSession(String s) {
        if (s == null) return "Chưa chọn";
        return switch (s.toUpperCase(Locale.ROOT)) {
            case "MORNING" -> "Buổi sáng";
            case "AFTERNOON" -> "Buổi chiều";
            case "EVENING" -> "Buổi tối";
            default -> "Linh hoạt";
        };
    }

    private String labelPhotoStage(String s) {
        return switch (String.valueOf(s).toUpperCase(Locale.ROOT)) {
            case "BEFORE" -> "Trước điều trị";
            case "DURING" -> "Trong quá trình";
            case "AFTER" -> "Sau điều trị";
            case "XRAY" -> "X-Quang / CT";
            default -> s;
        };
    }

    private String labelPhotoCategory(String c) {
        return switch (String.valueOf(c).toUpperCase(Locale.ROOT)) {
            case "INTRAORAL" -> "Trong miệng";
            case "EXTRAORAL" -> "Ngoài mặt";
            case "SMILE" -> "Nụ cười";
            case "OCCLUSAL" -> "Mặt nhai";
            case "OTHER", "XRAY" -> "Phim X-Quang / CT";
            default -> c;
        };
    }

    private String labelInvoiceType(String t) {
        return switch (String.valueOf(t).toUpperCase(Locale.ROOT)) {
            case "MIXED" -> "Dịch vụ & Thuốc";
            case "MEDICINE" -> "Đơn thuốc";
            default -> "Dịch vụ điều trị";
        };
    }

    private String labelInvoicePaymentStatus(String s) {
        return switch (String.valueOf(s).toUpperCase(Locale.ROOT)) {
            case "PAID" -> "Đã thanh toán";
            case "PARTIAL" -> "Thanh toán một phần";
            case "CANCELLED" -> "Đã hủy";
            default -> "Chưa thanh toán";
        };
    }

    private Branch activeBranch(Long id) {
        return branches.findById(id).filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chi nhánh không hợp lệ."));
    }

    private void requireDuplicateConfirmation(HttpSession session, PortalProfileForm form, Long excludeId) {
        if (!form.confirmDuplicate() && hasDuplicateCandidates(session, form.fullName(), form.dob(),
                form.phoneNumber(), excludeId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Có hồ sơ tương tự. Vui lòng đối chiếu và xác nhận trước khi lưu.");
    }

    private void apply(PatientProfile p, PortalProfileForm f, Branch branch) {
        p.setFullName(f.fullName().trim()); p.setDob(f.dob()); p.setGender(f.gender());
        p.setPhoneNumber(f.phoneNumber().trim()); p.setAddress(f.address().trim());
        p.setPreferredBranch(branch);
        p.setGuardianName(blank(f.guardianName())); p.setGuardianPhone(blank(f.guardianPhone()));
        p.setGuardianRelationship(blank(f.guardianRelationship()));
        p.setIdCardNumber(blank(f.idCardNumber()));
        p.setHealthInsuranceNumber(blank(f.healthInsuranceNumber()));
    }

    private PortalProfileView view(PatientProfile profile) {
        return PortalProfileView.from(profile, isSelf(profile));
    }

    private boolean isSelf(PatientProfile profile) {
        return links.findByProfile_ProfileId(profile.getProfileId())
                .map(link -> link.getAccessType() == AccountPatientProfile.AccessType.SELF)
                .orElse(Boolean.TRUE.equals(profile.getIsDefault()));
    }

    public PortalProfileView setDefault(HttpSession session, Long id) {
        User user = access.requireUser(session);
        PatientProfile selected = access.requireProfile(user, id);
        profiles.findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(user.getUserId())
                .forEach(profile -> {
                    if (!profile.getProfileId().equals(id) && Boolean.TRUE.equals(profile.getIsDefault())) {
                        profile.setIsDefault(false);
                        profiles.save(profile);
                    }
                });
        selected.setIsDefault(true);
        profiles.save(selected);
        audit(user, selected, "SET_DEFAULT_PROFILE", null, snapshot(selected));
        return view(selected);
    }

    public PortalProfileView uploadAvatar(HttpSession session, Long id, MultipartFile file) {
        User user = access.requireUser(session);
        PatientProfile profile = access.requireProfile(user, id);
        if (file == null || file.isEmpty() || file.getSize() > 5 * 1024 * 1024)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ảnh đại diện phải có dung lượng tối đa 5 MB.");
        String extension = switch (String.valueOf(file.getContentType())) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ chấp nhận ảnh JPG, PNG hoặc WebP.");
        };
        try {
            Path directory = Paths.get(uploadDir, "avatars").toAbsolutePath().normalize();
            Files.createDirectories(directory);
            String name = UUID.randomUUID() + extension;
            file.transferTo(directory.resolve(name));
            String previous = profile.getAvatarUrl();
            profile.setAvatarUrl("/uploads/avatars/" + name);
            profiles.save(profile);
            audit(user, profile, "UPDATE_PROFILE_AVATAR",
                    Map.of("avatarUrl", previous == null ? "" : previous),
                    Map.of("avatarUrl", profile.getAvatarUrl()));
            return view(profile);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không thể lưu ảnh đại diện.", ex);
        }
    }

    private String blank(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private Map<String, Object> snapshot(PatientProfile p) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("profileId", p.getProfileId()); values.put("fullName", p.getFullName());
        values.put("dob", p.getDob() == null ? null : p.getDob().toString());
        values.put("phoneNumber", p.getPhoneNumber()); values.put("branchId", p.getPreferredBranch().getBranchId());
        values.put("address", p.getAddress()); values.put("guardianName", p.getGuardianName());
        return values;
    }

    private void audit(User user, PatientProfile p, String action,
                       Map<String, Object> before, Map<String, Object> after) {
        SystemAuditLog log = new SystemAuditLog();
        log.setUser(user); log.setBranch(p.getPreferredBranch()); log.setAction(action);
        log.setEntityTable("patient_profiles"); log.setEntityId(p.getProfileId());
        try {
            if (before != null) log.setOldValuesJson(mapper.writeValueAsString(before));
            log.setNewValuesJson(mapper.writeValueAsString(after));
        } catch (JsonProcessingException ex) { throw new IllegalStateException("Không thể ghi audit.", ex); }
        audit.save(log);
    }

    public record VisitDetails(VisitView visit, String assessment, List<String> diagnoses,
                               List<String> services, List<String> prescriptions) {}
    public record PhotoView(String imageUrl, String caption, String visitCode,
                            String stage, String category, LocalDateTime capturedAt) {
        public PhotoView(String imageUrl, String caption, String visitCode) {
            this(imageUrl, caption, visitCode, "BEFORE", "INTRAORAL", null);
        }
    }
    public record PlanView(String code, String name, String status) {}
}
