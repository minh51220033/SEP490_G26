package com.cvdcms.service;

import com.cvdcms.entity.enums.EmrRecordStatus;
import com.cvdcms.entity.enums.EmrSignatureStatus;
import com.cvdcms.entity.enums.EmrSignerType;
import com.cvdcms.entity.enums.EmrVersionStatus;
import com.cvdcms.security.EmrAccess;
import com.cvdcms.util.EmrHashing;
import com.cvdcms.util.EmrStatePolicy;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.AttachmentOwnerType;
import com.cvdcms.entity.enums.DiagnosisType;
import com.cvdcms.entity.vo.EmrRecordVO;
import com.cvdcms.entity.vo.EmrRecordVO.EmrDocumentVO;
import com.cvdcms.entity.vo.EmrRecordVO.EmrSignatureVO;
import com.cvdcms.entity.vo.EmrRecordVO.EmrVersionVO;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import com.cvdcms.entity.vo.NanopixSyncMetaVO;
import com.cvdcms.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class EmrModuleService {
    private static final DateTimeFormatter RECORD_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Map<String, Set<String>> EDITABLE_DOCUMENT_FIELDS = Map.of(
            "COVER", Set.of(
                    "archiveNo", "recordCode", "healthFacility", "branchName", "branchCode",
                    "department", "transferredDepartment", "roomBed", "bed",
                    "fullName", "gender", "patientCode", "dob", "age", "phoneNumber",
                    "idCardNumber", "healthInsuranceNumber", "address",
                    "occupation", "workplace", "ethnicity", "nationality",
                    "guardianName", "guardianPhone", "guardianRelationship",
                    "referralSource", "referralDiagnosis", "admissionDiagnosis",
                    "dischargeDiagnosis", "treatmentOutcome",
                    "admissionAt", "dischargeAt",
                    "doctorName", "facilityDirector",
                    "doctorSignatureUrl", "facilityDirectorSignatureUrl"),
            "OUTPATIENT_DENTAL", Set.of(
                    "fullName", "dob", "age", "gender", "phoneNumber", "occupation",
                    "ethnicity", "ethnicityCode", "nationality", "nationalityCode",
                    "workplace", "address", "ward", "district", "provinceCode",
                    "patientType", "healthInsuranceNumber", "idCardNumber",
                    "guardianName", "guardianPhone", "guardianRelationship",
                    "admissionHour", "admissionMinute", "admissionDay", "admissionMonth", "admissionYear",
                    "admissionAt",
                    "referralDiagnosis", "referralSource",
                    "chiefComplaint", "diseaseProgress", "allergyDetails", "personalHistory", "familyHistory",
                    "extraoralRight", "extraoralStraight", "extraoralLeft",
                    "upperJawPharynx", "lowerJaw",
                    "lowerLevelTreatment", "cleftPalateClassification", "toothInterventionSummary",
                    "paraclinicalRequired", "paraclinicalNotes",
                    "icdDiagnosisSummary", "performedServicesSummary",
                    "treatmentPlan", "treatmentNotes",
                    "doctorName", "facilityDirector",
                    "doctorSignatureUrl", "facilityDirectorSignatureUrl"),
            "TREATMENT_SUMMARY", Set.of("clinicalProgressSummary", "paraclinicalSummary",
                    "mainClinicalSigns", "dischargeDiagnosis", "treatmentMethod",
                    "dischargeCondition", "followupInstructions"),
            "ATTACHMENT_INDEX", Set.of(),
            "VERIFICATION", Set.of());

    private final EmrAccess access;
    private final SystemAuditLogRepository audits;
    private final VisitRepository visits;
    private final ClinicalExaminationRepository examinations;
    private final ExaminationDiagnosisRepository diagnoses;
    private final PerformedServiceRepository performedServices;
    private final PrescriptionRepository prescriptions;
    private final LaboOrderRepository laboOrders;
    private final MedicalAttachmentRepository attachments;
    private final EmrAttachmentStorage attachmentStorage;
    private final TreatmentPlanRepository treatmentPlans;
    private final StaffProfileRepository staffProfiles;
    private final PatientProfileRepository patientProfiles;
    private final ObjectMapper mapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DoctorCoverGrantRepository coverGrants;

    public EmrModuleService(EmrAccess access, SystemAuditLogRepository audits,
            VisitRepository visits, ClinicalExaminationRepository examinations,
            ExaminationDiagnosisRepository diagnoses, PerformedServiceRepository performedServices,
            PrescriptionRepository prescriptions, LaboOrderRepository laboOrders,
            TreatmentPlanRepository treatmentPlans,
            MedicalAttachmentRepository attachments, EmrAttachmentStorage attachmentStorage,
            StaffProfileRepository staffProfiles, PatientProfileRepository patientProfiles,
            ObjectMapper mapper) {
        this.access = access;
        this.audits = audits;
        this.visits = visits;
        this.examinations = examinations;
        this.diagnoses = diagnoses;
        this.performedServices = performedServices;
        this.prescriptions = prescriptions;
        this.laboOrders = laboOrders;
        this.attachments = attachments;
        this.attachmentStorage = attachmentStorage;
        this.treatmentPlans = treatmentPlans;
        this.staffProfiles = staffProfiles;
        this.patientProfiles = patientProfiles;
        this.mapper = mapper;
    }

    public Dashboard dashboard(HttpSession session, String query, EmrRecordStatus status) {
        return dashboard(session, query, status, null, null, null, null);
    }

    public Dashboard dashboard(HttpSession session, String query, EmrRecordStatus status,
            java.time.LocalDate fromDate, java.time.LocalDate toDate, String doctor, String branch) {
        EmrAccess.Scope scope = access.require(session);
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Visit> allVisits = visits.findFilteredVisits(null, null, null, null);
        List<RecordRow> recordRows = allVisits.stream()
                .filter(v -> v.getEmrRecord() != null)
                .filter(v -> scope.permits(v.getBranch().getBranchId()))
                .filter(v -> !isSoftDeleted(v))
                .filter(v -> status == null || v.getEmrRecord().getStatus() == status)
                .filter(v -> fromDate == null || !v.getCheckInAt().toLocalDate().isBefore(fromDate))
                .filter(v -> toDate == null || !v.getCheckInAt().toLocalDate().isAfter(toDate))
                .filter(v -> doctor == null || doctor.isBlank() || v.getPrimaryDoctor() != null
                        && v.getPrimaryDoctor().getFullName().toLowerCase(Locale.ROOT)
                                .contains(doctor.trim().toLowerCase(Locale.ROOT)))
                .filter(v -> branch == null || branch.isBlank() || v.getBranch().getBranchName()
                        .toLowerCase(Locale.ROOT).contains(branch.trim().toLowerCase(Locale.ROOT)))
                .filter(v -> normalized.isBlank() || matches(v, normalized))
                .sorted(Comparator
                        .comparing((Visit v) -> v.getEmrRecord().getUpdatedAt(), Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Visit::getVisitId, Comparator.reverseOrder()))
                .map(this::row)
                .toList();

        List<EligibleVisitRow> eligible = visits.findFilteredVisits(null, null, null, query).stream()
                .filter(v -> scope.permits(v.getBranch().getBranchId()))
                .filter(v -> !hasActiveRecord(v))
                .limit(20)
                .map(v -> {
                    List<String> missing = validateSource(v);
                    return new EligibleVisitRow(v.getVisitId(), v.getVisitCode(),
                            v.getPatientProfile().getPatientCode(), v.getPatientProfile().getFullName(),
                            v.getCheckInAt(), v.getBranch().getBranchName(),
                            v.getPrimaryDoctor() == null ? null : v.getPrimaryDoctor().getFullName(),
                            missing.isEmpty(), missing);
                }).toList();

        long signed = recordRows.stream().filter(r -> r.status() == EmrRecordStatus.SIGNED).count();
        long waiting = recordRows.stream().filter(r -> r.status() == EmrRecordStatus.PATIENT_SIGNATURE_PENDING
                || r.status() == EmrRecordStatus.DOCTOR_SIGNATURE_PENDING).count();
        return new Dashboard(recordRows, eligible, recordRows.size(), signed, waiting);
    }

    public RecordDetail detail(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        EmrVersionVO current = currentVersion(record);
        List<String> missing = validateRecord(visit, current);
        List<String> warnings = warningsFor(visit);
        String currentSourceHash = EmrHashing.sha256(toJson(buildSource(visit)));
        boolean stale = current.getSourceHash() == null
                || !currentSourceHash.equals(current.getSourceHash());
        if (stale && EmrStatePolicy.canRefresh(record.getStatus())) {
            missing = new ArrayList<>(missing);
            missing.add(0, "Dữ liệu khám nguồn đã thay đổi. Cần làm mới snapshot trước khi khóa.");
        }
        List<VersionRow> versionRows = record.getVersions().stream()
                .sorted(Comparator.comparing(EmrVersionVO::getVersionNumber, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(v -> new VersionRow(v.getVersionNumber(), v.getStatus(), v.getCreatedAt(),
                        v.getLockedAt(), v.getSignedAt(), v.getAmendmentReason(), v.getContentHash()))
                .toList();
        List<SignatureRow> signatureRows = current.getSignatures().stream()
                .map(s -> new SignatureRow(s.getSignatureId(), s.getSignerType(), s.getSignerName(), s.getProvider(),
                        s.getStatus(), s.getSignedAt(), s.getExternalTransactionId()))
                .toList();
        List<AttachmentRow> attachmentRows = current.getVersionId() == null ? List.of() : attachments
                .findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(AttachmentOwnerType.EMR, current.getVersionId())
                .stream().map(a -> {
                    MedicalAttachmentMetaVO m = a.getFileMeta();
                    return new AttachmentRow(
                            a.getAttachmentId(),
                            m != null ? m.getCaption() : null,
                            a.getFileName(),
                            m != null ? m.getMimeType() : null,
                            m != null && m.getByteSize() != null ? m.getByteSize() : 0L,
                            m != null ? m.getSha256() : null,
                            m != null && m.getCapturedAt() != null ? m.getCapturedAt() : a.getCreatedAt());
                })
                .toList();
        List<DocumentRow> documentRows = current.getDocuments().stream()
                .sorted(Comparator.comparing(EmrDocumentVO::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(d -> new DocumentRow(d.getDocumentCode(), d.getTitle(), d.getDocumentType(),
                        d.getSortOrder(), d.getDocumentHash(), documentManualFields(d)))
                .toList();
        Map<String, Map<String, String>> documentFields = new LinkedHashMap<>();
        documentRows.forEach(document -> documentFields.put(document.code(), document.fields()));
        List<AuditRow> auditRows = audits.findByEntityTableAndEntityIdOrderByCreatedAtDescLogIdDesc("EMR_RECORD", recordId).stream()
                .map(a -> {
                    String details = null;
                    if (a.getMetadataJson() != null && !a.getMetadataJson().isBlank()) {
                        try {
                            Map<String, Object> meta = parseJson(a.getMetadataJson());
                            Object det = meta.get("details");
                            details = det != null ? det.toString() : null;
                        } catch (Exception ignored) {}
                    }
                    return new AuditRow(a.getAction(), details,
                            a.getUser() == null ? "Hệ thống" : a.getUser().getUsername(), a.getCreatedAt());
                })
                .toList();
        return new RecordDetail(row(visit), current.getVersionNumber(), current.getStatus(), current.getContentHash(),
                current.getSourceJson() == null ? Map.of() : parseJson(current.getSourceJson()),
                stale, missing, warnings,
                documentRows, documentFields, attachmentRows, signatureRows, versionRows, auditRows,
                EmrStatePolicy.canRefresh(record.getStatus()), EmrStatePolicy.canValidate(record.getStatus()),
                EmrStatePolicy.canLock(record.getStatus()),
                EmrStatePolicy.canDoctorSign(record.getStatus()),
                EmrStatePolicy.canAmend(record.getStatus()));
    }

    @Transactional
    public Long create(HttpSession session, Long visitId) {
        return getOrCreate(session, visitId);
    }

    @Transactional
    public Long getOrCreate(HttpSession session, Long visitId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = visits.findWithDetailsById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));
        access.requireBranch(scope, visit.getBranch().getBranchId());
        requireWriteAccess(scope, visit);

        EmrRecordVO existing = visit.getEmrRecord();
        if (existing != null) {
            EmrVersionVO current = currentVersion(existing);
            if (Boolean.TRUE.equals(current.getIsDeleted())) {
                current.setIsDeleted(false);
                current.setDeletedAt(null);
                current.setDeletedBy(null);
                capture(current, visit);
                if (existing.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT) {
                    existing.setStatus(EmrRecordStatus.DRAFT);
                }
                existing.setUpdatedAt(LocalDateTime.now());
                visit.syncEmrStatus();
                visits.save(visit);
                audit(visit, current, scope.user(), "RESTORE_DRAFT",
                        "Khôi phục và đồng bộ lại bệnh án từ ca khám " + visit.getVisitCode() + ".");
                return visit.getVisitId();
            }
            if (EmrStatePolicy.canRefresh(existing.getStatus())) {
                current.setContentHash(null);
                current.setStatus(EmrVersionStatus.DRAFT);
                capture(current, visit);
                if (existing.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT) {
                    existing.setStatus(EmrRecordStatus.DRAFT);
                }
                existing.setUpdatedAt(LocalDateTime.now());
                visit.syncEmrStatus();
                visits.save(visit);
                audit(visit, current, scope.user(), "SYNC_EXISTING",
                        "Đồng bộ dữ liệu khám mới nhất vào bệnh án " + existing.getRecordCode() + ".");
            }
            return visit.getVisitId();
        }

        LocalDateTime now = LocalDateTime.now();
        EmrRecordVO record = EmrRecordVO.builder()
                .recordCode("EMR-" + RECORD_DATE.format(visit.getCheckInAt()) + "-" + visit.getVisitId())
                .status(EmrRecordStatus.DRAFT)
                .currentVersionNumber(1)
                .updatedAt(now)
                .versions(new ArrayList<>())
                .build();

        EmrVersionVO version = EmrVersionVO.builder()
                .versionId(computeVersionId(visit.getVisitId(), 1))
                .versionNumber(1)
                .status(EmrVersionStatus.DRAFT)
                .createdAt(now)
                .documents(new ArrayList<>())
                .signatures(new ArrayList<>())
                .build();
        record.getVersions().add(version);
        visit.setEmrRecord(record);
        capture(version, visit);
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "CREATE_DRAFT",
                "Tạo bệnh án từ lượt khám " + visit.getVisitCode() + ".");
        return visit.getVisitId();
    }

    @Transactional
    public void softDeleteDraft(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (record.getStatus() != EmrRecordStatus.DRAFT && record.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ bản nháp bệnh án chưa khóa hoặc chưa ký mới được phép xóa theo đúng quy định y tế.");
        }
        EmrVersionVO version = currentVersion(record);
        version.setIsDeleted(true);
        version.setDeletedAt(LocalDateTime.now());
        version.setDeletedBy(scope.user().getUsername());
        record.setUpdatedAt(LocalDateTime.now());
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "SOFT_DELETE_DRAFT",
                "Xóa mềm bản nháp bệnh án theo đúng quy định y tế.");
    }

    @Transactional
    public void deleteDraft(HttpSession session, Long recordId) {
        softDeleteDraft(session, recordId);
    }

    @Transactional
    public void updatePatientDemographics(HttpSession session, Long recordId, Map<String, String> fields) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canRefresh(record.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ có thể cập nhật thông tin khi bệnh án còn ở trạng thái nháp/chờ khóa.");
        }
        PatientProfile patient = visit.getPatientProfile();
        if (fields.containsKey("fullName") && !blank(fields.get("fullName"))) {
            patient.setFullName(fields.get("fullName").trim());
        }
        if (fields.containsKey("dob") && !blank(fields.get("dob"))) {
            try {
                patient.setDob(java.time.LocalDate.parse(fields.get("dob").trim().substring(0, 10)));
            } catch (Exception ignored) {
            }
        }
        if (fields.containsKey("gender") && !blank(fields.get("gender"))) {
            patient.setGender(fields.get("gender").trim());
        }
        if (fields.containsKey("phoneNumber") && !blank(fields.get("phoneNumber"))) {
            patient.setPhoneNumber(fields.get("phoneNumber").trim());
        }
        if (fields.containsKey("address") && !blank(fields.get("address"))) {
            patient.setAddress(fields.get("address").trim());
        }
        if (fields.containsKey("idCardNumber")) {
            patient.setIdCardNumber(fields.get("idCardNumber") != null ? fields.get("idCardNumber").trim() : null);
        }
        if (fields.containsKey("healthInsuranceNumber")) {
            patient.setHealthInsuranceNumber(
                    fields.get("healthInsuranceNumber") != null ? fields.get("healthInsuranceNumber").trim() : null);
        }
        if (fields.containsKey("guardianName")) {
            patient.setGuardianName(fields.get("guardianName") != null ? fields.get("guardianName").trim() : null);
        }
        if (fields.containsKey("guardianPhone")) {
            patient.setGuardianPhone(fields.get("guardianPhone") != null ? fields.get("guardianPhone").trim() : null);
        }
        if (fields.containsKey("guardianRelationship")) {
            patient.setGuardianRelationship(
                    fields.get("guardianRelationship") != null ? fields.get("guardianRelationship").trim() : null);
        }
        if (fields.containsKey("allergyDetails")) {
            String allergy = fields.get("allergyDetails");
            patient.setAllergyDetails(allergy != null ? allergy.trim() : null);
            patient.setHasAllergies(!blank(allergy));
        }
        if (fields.containsKey("underlyingDiseaseDetails")) {
            String disease = fields.get("underlyingDiseaseDetails");
            patient.setUnderlyingDiseaseDetails(disease != null ? disease.trim() : null);
            patient.setHasUnderlyingDisease(!blank(disease));
        }
        patientProfiles.save(patient);

        EmrVersionVO version = currentVersion(record);
        version.setContentHash(null);
        version.setStatus(EmrVersionStatus.DRAFT);
        capture(version, visit);
        if (record.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT) {
            record.setStatus(EmrRecordStatus.DRAFT);
        }
        record.setUpdatedAt(LocalDateTime.now());
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "UPDATE_PATIENT_DEMOGRAPHICS",
                "Cập nhật nhanh thông tin hành chính bệnh nhân " + patient.getPatientCode() + " từ BAĐT.");
    }

    @Transactional
    public void refresh(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canRefresh(record.getStatus())) {
            conflict("Chỉ có thể làm mới bệnh án đang ở trạng thái nháp/chờ khóa.");
        }
        EmrVersionVO version = currentVersion(record);
        version.setContentHash(null);
        version.setStatus(EmrVersionStatus.DRAFT);
        capture(version, visit);
        if (record.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT)
            record.setStatus(EmrRecordStatus.DRAFT);
        record.setUpdatedAt(LocalDateTime.now());
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "REFRESH_SNAPSHOT", "Làm mới snapshot từ dữ liệu khám nguồn.");
    }

    @Transactional
    public ValidationResult validate(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canValidate(record.getStatus()))
            conflict("Trạng thái hiện tại không cho phép kiểm tra.");
        EmrVersionVO version = currentVersion(record);
        List<String> missing = validateRecord(visit, version);
        String currentHash = EmrHashing.sha256(toJson(buildSource(visit)));
        if (!currentHash.equals(version.getSourceHash())) {
            missing = new ArrayList<>(missing);
            missing.add("Snapshot chưa đồng bộ với dữ liệu khám nguồn.");
        }
        if (missing.isEmpty()) {
            record.setStatus(EmrRecordStatus.READY_TO_LOCK);
            version.setStatus(EmrVersionStatus.READY_TO_LOCK);
            audit(visit, version, scope.user(), "VALIDATE_READY", "Bệnh án đủ điều kiện khóa.");
        } else {
            if (record.getStatus() == EmrRecordStatus.READY_TO_LOCK) {
                record.setStatus(version.getVersionNumber() > 1
                        ? EmrRecordStatus.AMENDMENT_DRAFT
                        : EmrRecordStatus.DRAFT);
                version.setStatus(EmrVersionStatus.DRAFT);
            }
            audit(visit, version, scope.user(), "VALIDATE_FAILED", String.join("; ", missing));
        }
        record.setUpdatedAt(LocalDateTime.now());
        visit.syncEmrStatus();
        visits.save(visit);
        return new ValidationResult(missing.isEmpty(), missing);
    }

    @Transactional
    public void lock(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canLock(record.getStatus()))
            conflict("Bệnh án phải được kiểm tra hợp lệ trước khi khóa.");
        EmrVersionVO version = currentVersion(record);
        List<String> missing = validateRecord(visit, version);
        String currentHash = EmrHashing.sha256(toJson(buildSource(visit)));
        if (!currentHash.equals(version.getSourceHash()))
            missing.add("Snapshot đã cũ.");
        if (!missing.isEmpty())
            conflict(String.join("; ", missing));
        List<MedicalAttachment> sourcePhotos = attachments
                .findByOwnerTypeAndVisit_VisitIdOrderByCreatedAtDesc(
                        AttachmentOwnerType.CLINICAL_PHOTO, visit.getVisitId());
        List<MedicalAttachment> archived = new ArrayList<>();
        Long versionId = version.getVersionId() != null
                ? version.getVersionId()
                : computeVersionId(visit.getVisitId(), version.getVersionNumber());
        for (MedicalAttachment photo : sourcePhotos)
            archived.add(attachmentStorage.archive(visit, versionId, photo));
        for (SystemAuditLog xrayEntry : audits.findByEntityTableOrderByCreatedAtDescLogIdDesc("NANOPIX_XRAY_SYNC")) {
            NanopixSyncMetaVO meta = AuditService.deserialize(xrayEntry.getMetadataJson(), NanopixSyncMetaVO.class);
            if (meta != null && Objects.equals(meta.getMatchedVisitId(), visit.getVisitId())
                    && meta.getImageUrl() != null && !meta.getImageUrl().isBlank()) {
                archived.add(attachmentStorage.archive(visit, versionId, meta.getImageUrl(),
                        "X-quang · " + (meta.getExternalStudyUid() != null ? meta.getExternalStudyUid() : "")));
            }
        }
        for (LaboOrder labo : laboOrders.findByVisit_VisitIdOrderBySentDateDesc(visit.getVisitId()))
            if (labo.getImageUrl() != null && !labo.getImageUrl().isBlank())
                archived.add(attachmentStorage.archive(visit, versionId, labo.getImageUrl(), "Labo · " + labo.getLaboCode()));
        attachments.saveAll(archived);
        String documentMaterial = version.getDocuments().stream()
                .sorted(Comparator.comparing(EmrDocumentVO::getSortOrder))
                .map(EmrDocumentVO::getDocumentHash).reduce("", (a, b) -> a + b);
        String attachmentMaterial = archived.stream()
                .map(a -> a.getFileName() + ":" + (a.getFileMeta() != null ? a.getFileMeta().getSha256() : ""))
                .sorted().reduce("", String::concat);
        LocalDateTime lockedAt = LocalDateTime.now();
        version.setContentHash(EmrHashing.sha256(version.getSourceHash()
                + documentMaterial + attachmentMaterial));
        record.getVersions().stream()
                .filter(previous -> previous.getVersionNumber() < version.getVersionNumber())
                .filter(previous -> previous.getStatus() == EmrVersionStatus.SIGNED)
                .forEach(previous -> previous.setStatus(EmrVersionStatus.SUPERSEDED));
        version.setStatus(EmrVersionStatus.SIGNED);
        version.setLockedAt(lockedAt);
        version.setSignedAt(lockedAt);
        record.setStatus(EmrRecordStatus.SIGNED);
        record.setUpdatedAt(lockedAt);
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "LOCK", "Chốt và khóa phiên bản bệnh án (bản giấy ký tay), đóng băng content hash.");
    }

    @Transactional
    public void doctorSign(HttpSession session, Long recordId, boolean confirmed) {
        doctorSignForTest(session, recordId, confirmed);
    }

    @Transactional
    public void doctorSignForTest(HttpSession session, Long recordId, boolean confirmed) {
        if (!confirmed)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Bác sĩ cần tích xác nhận đã kiểm tra hồ sơ trước khi ký số xác thực.");
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        if (!EmrStatePolicy.canDoctorSign(record.getStatus()))
            conflict("Bệnh án chưa ở bước bác sĩ ký.");
        if (!isAuthorizedDoctorOrCover(visit, scope.user()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ bác sĩ phụ trách ca khám hoặc bác sĩ được ủy quyền khám thay mới được ký hồ sơ này.");
        StaffProfile signingDoctor = staffProfiles.findByUser_UserId(scope.user().getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Chưa có hồ sơ bác sĩ."));
        if (signingDoctor.getPracticeLicenseNo() == null || signingDoctor.getPracticeLicenseNo().isBlank())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Bác sĩ chưa có số giấy phép hành nghề; không thể xác nhận ký hồ sơ.");
        EmrVersionVO version = currentVersion(record);
        String doctorName = signingDoctor.getFullName();
        createTestSignature(version, EmrSignerType.DOCTOR, doctorName, scope.user());
        record.getVersions().stream()
                .filter(previous -> previous.getVersionNumber() < version.getVersionNumber())
                .filter(previous -> previous.getStatus() == EmrVersionStatus.SIGNED)
                .forEach(previous -> previous.setStatus(EmrVersionStatus.SUPERSEDED));
        LocalDateTime now = LocalDateTime.now();
        version.setStatus(EmrVersionStatus.SIGNED);
        version.setSignedAt(now);
        record.setStatus(EmrRecordStatus.SIGNED);
        record.setUpdatedAt(now);
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "DOCTOR_DIGITAL_SIGN",
                "Bác sĩ hoàn tất ký số hồ sơ bệnh án điện tử, mã băm SHA-256 đã đóng băng nguyên vẹn.");
    }

    @Transactional
    public void createAmendment(HttpSession session, Long recordId, String reason) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canAmend(record.getStatus()))
            conflict("Chỉ bệnh án đã ký mới được tạo bản sửa đổi.");
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phải nhập lý do sửa đổi.");
        }
        EmrVersionVO previousVersion = currentVersion(record);
        Map<String, Map<String, String>> inheritedManualFields = new LinkedHashMap<>();
        for (EmrDocumentVO prevDoc : previousVersion.getDocuments()) {
            Map<String, String> prevManual = documentManualFields(prevDoc);
            if (!prevManual.isEmpty()) {
                inheritedManualFields.put(prevDoc.getDocumentCode(), new LinkedHashMap<>(prevManual));
            }
        }
        int next = record.getCurrentVersionNumber() + 1;
        LocalDateTime now = LocalDateTime.now();
        EmrVersionVO version = EmrVersionVO.builder()
                .versionId(computeVersionId(visit.getVisitId(), next))
                .versionNumber(next)
                .status(EmrVersionStatus.DRAFT)
                .amendmentReason(reason.trim())
                .createdAt(now)
                .documents(new ArrayList<>())
                .signatures(new ArrayList<>())
                .build();
        record.getVersions().add(version);
        capture(version, visit);
        if (!inheritedManualFields.isEmpty()) {
            for (EmrDocumentVO doc : version.getDocuments()) {
                Map<String, String> prevManual = inheritedManualFields.get(doc.getDocumentCode());
                if (prevManual != null && !prevManual.isEmpty()) {
                    Map<String, Object> payload = documentPayload(doc);
                    payload.put("manual", prevManual);
                    doc.setContentJson(toJson(payload));
                    doc.setDocumentHash(EmrHashing.sha256(doc.getDocumentCode() + "|" + doc.getContentJson()));
                }
            }
        }
        record.setCurrentVersionNumber(next);
        record.setStatus(EmrRecordStatus.AMENDMENT_DRAFT);
        record.setUpdatedAt(now);
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "CREATE_AMENDMENT", reason.trim());
    }

    @Transactional
    public void updateDocument(HttpSession session, Long recordId, String documentCode,
            Map<String, String> submittedFields) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        requireWriteAccess(scope, visit);
        if (!EmrStatePolicy.canRefresh(record.getStatus())) {
            conflict("Chỉ có thể chỉnh sửa biểu mẫu khi bệnh án còn ở trạng thái nháp/chờ khóa.");
        }
        String normalizedCode = documentCode == null ? "" : documentCode.trim().toUpperCase(Locale.ROOT);
        Set<String> allowedFields = EDITABLE_DOCUMENT_FIELDS.get(normalizedCode);
        if (allowedFields == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thành phần hồ sơ.");
        }
        if (allowedFields.isEmpty()) {
            conflict("Thành phần này được hệ thống sinh tự động và không có trường chỉnh sửa.");
        }

        EmrVersionVO version = currentVersion(record);
        EmrDocumentVO document = version.getDocuments().stream()
                .filter(item -> normalizedCode.equals(item.getDocumentCode()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Không tìm thấy biểu mẫu trong phiên bản hiện tại."));

        Map<String, Object> payload = documentPayload(document);
        Map<String, String> manual = new LinkedHashMap<>(documentManualFields(document));
        if (submittedFields != null) {
            for (Map.Entry<String, String> entry : submittedFields.entrySet()) {
                String field = entry.getKey();
                if (field == null || field.isBlank() || field.startsWith("_") || !allowedFields.contains(field))
                    continue;
                String value = entry.getValue();
                String normalized = value == null ? "" : value.trim();
                if (normalized.length() > 4000) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Nội dung trường " + field + " vượt quá 4.000 ký tự.");
                }
                manual.put(field, normalized);
            }
        }
        payload.put("manual", manual);
        document.setContentJson(toJson(payload));
        document.setDocumentHash(EmrHashing.sha256(normalizedCode + "|" + document.getContentJson()));
        version.setContentHash(null);
        version.setStatus(EmrVersionStatus.DRAFT);
        if (record.getStatus() != EmrRecordStatus.AMENDMENT_DRAFT) {
            record.setStatus(EmrRecordStatus.DRAFT);
        }
        record.setUpdatedAt(LocalDateTime.now());
        visit.syncEmrStatus();
        visits.save(visit);
        audit(visit, version, scope.user(), "UPDATE_DOCUMENT",
                "Cập nhật biểu mẫu " + normalizedCode + ".");
    }

    public String exportJson(HttpSession session, Long recordId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        EmrVersionVO version = currentVersion(record);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordCode", record.getRecordCode());
        result.put("status", record.getStatus());
        result.put("version", version.getVersionNumber());
        result.put("versionStatus", version.getStatus());
        result.put("contentHash", version.getContentHash());
        result.put("source", version.getSourceJson() == null ? Map.of() : parseJson(version.getSourceJson()));
        result.put("documents", version.getDocuments().stream().map(document -> mapOf(
                "code", document.getDocumentCode(), "title", document.getTitle(),
                "type", document.getDocumentType(), "hash", document.getDocumentHash(),
                "manualFields", documentManualFields(document))).toList());
        result.put("attachments", version.getVersionId() == null ? List.of() : attachments
                .findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(AttachmentOwnerType.EMR, version.getVersionId())
                .stream().map(a -> {
                    MedicalAttachmentMetaVO m = a.getFileMeta();
                    return mapOf("id", a.getAttachmentId(), "name", a.getFileName(),
                            "mimeType", m != null ? m.getMimeType() : null,
                            "byteSize", m != null && m.getByteSize() != null ? m.getByteSize() : 0L,
                            "sha256", m != null ? m.getSha256() : null);
                })
                .toList());
        result.put("signatures", version.getSignatures().stream().map(signature -> mapOf(
                "signerType", signature.getSignerType(), "signerName", signature.getSignerName(),
                "provider", signature.getProvider(), "status", signature.getStatus(),
                "signedAt", text(signature.getSignedAt()), "signatureHash", signature.getSignatureHash())).toList());
        return prettyJson(result);
    }

    public AttachmentDownload downloadAttachment(HttpSession session, Long recordId, Long attachmentId) {
        EmrAccess.Scope scope = access.require(session);
        Visit visit = requireRecordVisit(recordId, scope);
        EmrRecordVO record = visit.getEmrRecord();
        MedicalAttachment attachment = attachments.findById(attachmentId)
                .filter(a -> a.getOwnerType() == AttachmentOwnerType.EMR)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tệp EMR."));
        boolean ownsByVisit = attachment.getVisit() != null
                && Objects.equals(attachment.getVisit().getVisitId(), visit.getVisitId());
        boolean ownsByVersion = record.getVersions().stream()
                .anyMatch(v -> Objects.equals(v.getVersionId(), attachment.getOwnerId()));
        if (!ownsByVisit && !ownsByVersion)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tệp EMR.");
        MedicalAttachmentMetaVO meta = attachment.getFileMeta();
        return new AttachmentDownload(
                attachmentStorage.read(attachment),
                meta != null ? meta.getMimeType() : null,
                attachment.getFileName());
    }

    private void capture(EmrVersionVO version, Visit visit) {
        String json = toJson(buildSource(visit));
        version.setSourceJson(json);
        version.setSourceHash(EmrHashing.sha256(json));
        upsertDocument(version, "COVER", "Bìa hồ sơ bệnh án", "COVER", 10, json);
        upsertDocument(version, "OUTPATIENT_DENTAL",
                "Bệnh án ngoại trú Răng Hàm Mặt", "MEDICAL_RECORD", 20, json);
        upsertDocument(version, "TREATMENT_SUMMARY",
                "Tổng kết bệnh án ngoại trú", "SUMMARY", 30, json);
        upsertDocument(version, "ATTACHMENT_INDEX",
                "Danh mục tài liệu đính kèm", "ATTACHMENT_INDEX", 40, json);
        upsertDocument(version, "VERIFICATION",
                "Thông tin xác thực hồ sơ", "VERIFICATION", 50, json);
    }

    private void upsertDocument(EmrVersionVO version, String code, String title,
            String type, int sortOrder, String content) {
        EmrDocumentVO document = version.getDocuments().stream()
                .filter(existing -> code.equals(existing.getDocumentCode()))
                .findFirst().orElseGet(() -> {
                    EmrDocumentVO created = new EmrDocumentVO();
                    version.getDocuments().add(created);
                    return created;
                });
        document.setDocumentCode(code);
        document.setTitle(title);
        document.setDocumentType(type);
        document.setSortOrder(sortOrder);
        Map<String, Object> payload = documentPayload(document);
        payload.put("source", parseJson(content));
        payload.putIfAbsent("manual", new LinkedHashMap<String, String>());
        document.setContentJson(toJson(payload));
        document.setDocumentHash(EmrHashing.sha256(code + "|" + document.getContentJson()));
    }

    private Map<String, Object> documentPayload(EmrDocumentVO document) {
        if (document.getContentJson() == null || document.getContentJson().isBlank()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> parsed = parseJson(document.getContentJson());
        if (parsed.containsKey("source") || parsed.containsKey("manual")) {
            return new LinkedHashMap<>(parsed);
        }
        Map<String, Object> legacy = new LinkedHashMap<>();
        legacy.put("source", parsed);
        legacy.put("manual", new LinkedHashMap<String, String>());
        return legacy;
    }

    private Map<String, String> documentManualFields(EmrDocumentVO document) {
        Object value = documentPayload(document).get("manual");
        if (!(value instanceof Map<?, ?> values))
            return Map.of();
        Map<String, String> result = new LinkedHashMap<>();
        values.forEach((key, item) -> {
            if (key != null && item != null)
                result.put(key.toString(), item.toString());
        });
        return Collections.unmodifiableMap(result);
    }

    private void createTestSignature(EmrVersionVO version, EmrSignerType type,
            String signerName, User user) {
        LocalDateTime signedAt = LocalDateTime.now();
        EmrSignatureVO signature = EmrSignatureVO.builder()
                .signatureId((long) (version.getSignatures().size() + 1))
                .signerType(type)
                .signerName(signerName)
                .signerUserId(user != null ? user.getUserId() : null)
                .provider("CVDCMS_INTERNAL_CA")
                .externalTransactionId(UUID.randomUUID().toString())
                .status(EmrSignatureStatus.SIGNED)
                .signedAt(signedAt)
                .signatureHash(EmrHashing.sha256(version.getContentHash() + "|" + type + "|"
                        + signerName + "|" + signedAt))
                .build();
        version.getSignatures().add(signature);
    }

    private Map<String, Object> buildSource(Visit visit) {
        ClinicalExamination exam = examinations.findByVisit_VisitId(visit.getVisitId()).orElse(null);
        List<ExaminationDiagnosis> diagnosisRows = diagnoses.findByVisitIdWithDetails(visit.getVisitId());
        List<PerformedService> serviceRows = performedServices.findByVisitIdWithDetails(visit.getVisitId());
        List<Prescription> prescriptionRows = prescriptions.findByVisit_VisitIdOrderByCreatedAtDesc(visit.getVisitId());
        List<MedicalAttachment> photoRows = attachments
                .findByOwnerTypeAndVisit_VisitIdOrderByCreatedAtDesc(
                        AttachmentOwnerType.CLINICAL_PHOTO, visit.getVisitId());

        Map<String, Object> root = new LinkedHashMap<>();
        PatientProfile patient = visit.getPatientProfile();
        int age = patient.getDob() != null
                ? java.time.Period.between(patient.getDob(), java.time.LocalDate.now()).getYears()
                : 0;
        boolean hasAllergies = Boolean.TRUE.equals(patient.getHasAllergies())
                || (patient.getAllergyDetails() != null && !patient.getAllergyDetails().isBlank());
        boolean hasUnderlying = Boolean.TRUE.equals(patient.getHasUnderlyingDisease())
                || (patient.getUnderlyingDiseaseDetails() != null && !patient.getUnderlyingDiseaseDetails().isBlank());
        boolean hasCardio = Boolean.TRUE.equals(patient.getHasCardiovascularDisease())
                || (patient.getCardiovascularDetails() != null && !patient.getCardiovascularDetails().isBlank());

        root.put("patient", mapOf(
                "profileId", patient.getProfileId(), "patientCode", patient.getPatientCode(),
                "fullName", patient.getFullName(), "dob", text(patient.getDob()), "age", age,
                "gender", patient.getGender(), "phoneNumber", patient.getPhoneNumber(),
                "address", patient.getAddress(), "idCardNumber", patient.getIdCardNumber(),
                "healthInsuranceNumber", patient.getHealthInsuranceNumber(),
                "hasAllergies", hasAllergies, "allergyDetails", patient.getAllergyDetails(),
                "hasUnderlyingDisease", hasUnderlying, "underlyingDiseaseDetails",
                patient.getUnderlyingDiseaseDetails(),
                "hasCardiovascularDisease", hasCardio, "cardiovascularDetails", patient.getCardiovascularDetails(),
                "guardianName", patient.getGuardianName(), "guardianPhone", patient.getGuardianPhone(),
                "guardianRelationship", patient.getGuardianRelationship()));

        root.put("visit", mapOf(
                "visitId", visit.getVisitId(), "visitCode", visit.getVisitCode(),
                "checkInAt", text(visit.getCheckInAt()), "visitType", text(visit.getVisitType()),
                "initialSymptoms", visit.getInitialSymptoms(), "status", text(visit.getStatus()),
                "branchCode", visit.getBranch().getBranchCode(), "branchName", visit.getBranch().getBranchName(),
                "doctorName", visit.getPrimaryDoctor() == null ? null : visit.getPrimaryDoctor().getFullName(),
                "doctorLicense",
                visit.getPrimaryDoctor() == null ? null : visit.getPrimaryDoctor().getPracticeLicenseNo(),
                "completedAt", text(visit.getCompletedAt()), "notes", visit.getNotes()));

        // Parse Vital Signs JSON thành Map dễ dùng
        Map<String, Object> vitalSignsMap = new LinkedHashMap<>();
        vitalSignsMap.put("pulse", "");
        vitalSignsMap.put("bloodPressure", "");
        vitalSignsMap.put("temperature", "");
        vitalSignsMap.put("respiratoryRate", "");
        vitalSignsMap.put("weight", "");
        if (exam != null && exam.getVitalSignsJson() != null && !exam.getVitalSignsJson().isBlank()) {
            try {
                Map<String, Object> parsed = mapper.readValue(exam.getVitalSignsJson(), new TypeReference<>() {
                });
                parsed.forEach((k, v) -> {
                    if (v != null)
                        vitalSignsMap.put(k, v);
                });
            } catch (Exception ignored) {
            }
        }
        root.put("vitalSigns", vitalSignsMap);

        root.put("clinical", exam == null ? Map.of()
                : mapOf(
                        "chiefComplaint", exam.getChiefComplaint(), "historyIllness", exam.getHistoryIllness(),
                        "vitalSigns", exam.getVitalSignsJson(), "extraoralExam", exam.getExtraoralExam(),
                        "intraoralExam", exam.getIntraoralExam(), "periodontalStatus", exam.getPeriodontalStatus(),
                        "odontogram", exam.getOdontogramChartJson(), "summaryAssessment", exam.getSummaryAssessment(),
                        "examTime", text(exam.getExamTime())));

        root.put("diagnoses", diagnosisRows.stream().map(d -> mapOf(
                "diagnosisId", d.getDiagnosisId(),
                "type", text(d.getDiagnosisType()),
                "icd10Code", d.getIcd10Disease() == null ? null : d.getIcd10Disease().getIcd10Code(),
                "diseaseNameVi", d.getIcd10Disease() == null ? null : d.getIcd10Disease().getDiseaseNameVi(),
                "diseaseNameEn", d.getIcd10Disease() == null ? null : d.getIcd10Disease().getDiseaseNameEn(),
                "diagnosisText", d.getDiagnosisText(),
                "toothNumbers", d.getToothNumbers(),
                "notes", d.getNotes())).toList());

        root.put("performedServices", serviceRows.stream().map(s -> mapOf(
                "performedId", s.getPerformedId(),
                "serviceCode", s.getService().getServiceCode(),
                "serviceName", s.getService().getServiceName(),
                "toothNumbers", s.getToothNumbers(),
                "quantity", s.getQuantity(),
                "unitPrice", s.getUnitPrice(),
                "discountAmount", s.getDiscountAmount(),
                "finalPrice", s.getFinalPrice(),
                "doctorName", s.getDoctor() != null ? s.getDoctor().getFullName() : null,
                "completedAt", text(s.getCompletedAt()),
                "status", text(s.getStatus()),
                "clinicalNotes", s.getClinicalNotes())).toList());

        root.put("prescriptions", prescriptionRows.stream().map(p -> mapOf(
                "prescriptionCode", p.getPrescriptionCode(),
                "diagnosisText", p.getDiagnosisText(),
                "adviceNotes", p.getAdviceNotes(),
                "followupDate", text(p.getFollowupDate()),
                "status", text(p.getStatus()),
                "doctorName", p.getDoctor() != null ? p.getDoctor().getFullName() : null,
                "items", p.getItems().stream().map(i -> mapOf(
                        "drugName", i.getDrugName(),
                        "activeIngredient", i.getMedication() != null ? i.getMedication().getActiveIngredient() : "",
                        "dosage", i.getDosage(),
                        "durationDays", i.getDurationDays(),
                        "quantity", i.getQuantity(),
                        "unit", i.getUnit(),
                        "usageInstruction", i.getUsageInstruction(),
                        "unitPrice", i.getUnitPrice())).toList()))
                .toList());

        // Bóc tách răng can thiệp phục vụ sơ đồ MS: BA-18 và visit detail
        List<String> allIntervenedTeeth = new ArrayList<>();
        List<Map<String, Object>> toothProcedures = new ArrayList<>();
        List<String> toothProcedureSummary = new ArrayList<>();
        Map<String, Map<String, Object>> toothInterventions = new LinkedHashMap<>();

        for (PerformedService s : serviceRows) {
            List<String> teeth = extractTeeth(s.getToothNumbers());
            String procName = s.getService().getServiceName();
            String docName = s.getDoctor() != null ? s.getDoctor().getFullName() : "";
            for (String t : teeth) {
                if (!allIntervenedTeeth.contains(t))
                    allIntervenedTeeth.add(t);
                toothProcedures.add(mapOf(
                        "tooth", t,
                        "procedureName", procName,
                        "doctorName", docName,
                        "status", text(s.getStatus()),
                        "price", s.getFinalPrice(),
                        "completedAt", text(s.getCompletedAt())));
                toothInterventions.computeIfAbsent(t, k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("tooth", k);
                    m.put("procedures", new ArrayList<String>());
                    m.put("diagnoses", new ArrayList<String>());
                    m.put("notes", new ArrayList<String>());
                    return m;
                });
                @SuppressWarnings("unchecked")
                List<String> procs = (List<String>) toothInterventions.get(t).get("procedures");
                if (!procs.contains(procName))
                    procs.add(procName);
            }
            if (!teeth.isEmpty()) {
                toothProcedureSummary.add("Răng " + String.join(", ", teeth) + ": " + procName
                        + (docName.isBlank() ? "" : " (" + docName + ")"));
            } else {
                toothProcedureSummary.add(procName + (docName.isBlank() ? "" : " (" + docName + ")"));
            }
        }

        for (ExaminationDiagnosis d : diagnosisRows) {
            List<String> teeth = extractTeeth(d.getToothNumbers());
            String diag = d.getDiagnosisText()
                    + (d.getIcd10Disease() != null ? " (" + d.getIcd10Disease().getIcd10Code() + ")" : "");
            for (String t : teeth) {
                if (!allIntervenedTeeth.contains(t))
                    allIntervenedTeeth.add(t);
                toothInterventions.computeIfAbsent(t, k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("tooth", k);
                    m.put("procedures", new ArrayList<String>());
                    m.put("diagnoses", new ArrayList<String>());
                    m.put("notes", new ArrayList<String>());
                    return m;
                });
                @SuppressWarnings("unchecked")
                List<String> diags = (List<String>) toothInterventions.get(t).get("diagnoses");
                if (!diags.contains(diag))
                    diags.add(diag);
            }
        }

        root.put("intervenedTeeth", allIntervenedTeeth);
        root.put("toothProcedures", toothProcedures);
        root.put("toothProcedureSummary", toothProcedureSummary);
        root.put("toothInterventions", toothInterventions);

        // Tóm tắt điều trị tổng hợp
        StringBuilder summaryBuilder = new StringBuilder();
        if (exam != null && exam.getSummaryAssessment() != null && !exam.getSummaryAssessment().isBlank()) {
            summaryBuilder.append(exam.getSummaryAssessment()).append(". ");
        }
        if (!serviceRows.isEmpty()) {
            summaryBuilder.append("Đã thực hiện: ");
            List<String> sNames = serviceRows.stream().map(s -> s.getService().getServiceName()
                    + (s.getToothNumbers() != null && !s.getToothNumbers().isBlank()
                            ? " (R: " + s.getToothNumbers() + ")"
                            : ""))
                    .toList();
            summaryBuilder.append(String.join(", ", sNames)).append(". ");
        }
        if (!prescriptionRows.isEmpty() && prescriptionRows.get(0).getFollowupDate() != null) {
            summaryBuilder.append("Hẹn tái khám ngày: ")
                    .append(prescriptionRows.get(0).getFollowupDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    .append(".");
        }
        root.put("treatmentSummary", summaryBuilder.toString().trim());

        root.put("photos", photoRows.stream().map(p -> {
            MedicalAttachmentMetaVO m = p.getFileMeta();
            return mapOf(
                    "photoId", p.getAttachmentId(),
                    "stage", m != null ? m.getPhotoStage() : null,
                    "category", m != null ? m.getPhotoCategory() : p.getCategoryTag(),
                    "imageUrl", p.getFileUrl(),
                    "caption", m != null ? m.getCaption() : null,
                    "capturedAt", text(m != null && m.getCapturedAt() != null ? m.getCapturedAt() : p.getCreatedAt()),
                    "sourceId", p.getAttachmentId());
        }).toList());

        root.put("xrays", audits.findByEntityTableOrderByCreatedAtDescLogIdDesc("NANOPIX_XRAY_SYNC").stream()
                .map(entry -> AuditService.deserialize(entry.getMetadataJson(), NanopixSyncMetaVO.class))
                .filter(x -> x != null && Objects.equals(x.getMatchedVisitId(), visit.getVisitId()))
                .map(x -> mapOf("studyUid", x.getExternalStudyUid(), "imageUrl", x.getImageUrl(),
                        "toothNumbers", x.getToothNumbers(), "capturedAt", text(x.getCapturedAt())))
                .toList());

        root.put("laboOrders", laboOrders.findByVisit_VisitIdOrderBySentDateDesc(visit.getVisitId()).stream()
                .map(l -> mapOf("code", l.getLaboCode(), "material", l.getMaterialType(),
                        "toothPositions", l.getToothPositions(), "status", text(l.getStatus()),
                        "imageUrl", l.getImageUrl(), "notes", l.getNotes()))
                .toList());

        root.put("visitHistory", visits.findByPatientProfile_ProfileIdOrderByCheckInAtDesc(patient.getProfileId())
                .stream().filter(previous -> !Objects.equals(previous.getVisitId(), visit.getVisitId())
                        && !previous.getCheckInAt().isAfter(visit.getCheckInAt()))
                .limit(30).map(previous -> mapOf("visitCode", previous.getVisitCode(),
                        "checkInAt", text(previous.getCheckInAt()),
                        "symptoms", previous.getInitialSymptoms(),
                        "doctorName",
                        previous.getPrimaryDoctor() == null ? null : previous.getPrimaryDoctor().getFullName(),
                        "diagnoses", diagnoses.findByVisitIdWithDetails(previous.getVisitId()).stream()
                                .map(ExaminationDiagnosis::getDiagnosisText).toList(),
                        "services", performedServices.findByVisitIdWithDetails(previous.getVisitId()).stream()
                                .map(service -> service.getService().getServiceName()).toList()))
                .toList());

        root.put("treatmentPlans", treatmentPlans.findByProfileIdWithDetails(patient.getProfileId()).stream()
                .map(plan -> mapOf("code", plan.getPlanCode(), "name", plan.getPlanName(),
                        "status", text(plan.getStatus()), "notes", plan.getNotes(),
                        "stages", plan.getStages().stream().map(stage -> mapOf(
                                "name", stage.getStageName(), "status", text(stage.getStatus()),
                                "expectedEndDate", text(stage.getExpectedEndDate()))).toList()))
                .toList());
        return root;
    }

    public List<String> extractTeeth(String text) {
        if (text == null || text.isBlank())
            return List.of();
        List<String> result = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b([1-4][1-8]|[5-8][1-5])\\b").matcher(text);
        while (m.find()) {
            String t = m.group(1);
            if (!result.contains(t))
                result.add(t);
        }
        return result;
    }

    public boolean isSoftDeleted(Visit visit) {
        if (visit == null || visit.getEmrRecord() == null)
            return false;
        try {
            EmrVersionVO cur = currentVersion(visit.getEmrRecord());
            return Boolean.TRUE.equals(cur.getIsDeleted());
        } catch (Exception ex) {
            return false;
        }
    }

    public boolean hasActiveRecord(Long visitId) {
        if (visitId == null)
            return false;
        return visits.findById(visitId)
                .map(this::hasActiveRecord)
                .orElse(false);
    }

    private boolean hasActiveRecord(Visit visit) {
        return visit != null && visit.getEmrRecord() != null && !isSoftDeleted(visit);
    }

    public Map<String, Object> getVisitSnapshot(Long visitId) {
        Visit visit = visits.findWithDetailsById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));
        return buildSource(visit);
    }

    public Optional<Visit> findRecordByVisitId(Long visitId) {
        return visits.findWithDetailsById(visitId)
                .filter(this::hasActiveRecord);
    }

    public record EmrRecordView(Long recordId, String recordCode, EmrRecordStatus status,
            Integer currentVersionNumber, LocalDateTime updatedAt,
            String doctorName, boolean signed) {
    }

    public EmrRecordView getEmrRecordViewForVisit(Long visitId) {
        return findRecordByVisitId(visitId).map(v -> {
            EmrRecordVO r = v.getEmrRecord();
            return new EmrRecordView(
                    v.getVisitId(), r.getRecordCode(), r.getStatus(),
                    r.getCurrentVersionNumber(), r.getUpdatedAt(),
                    v.getPrimaryDoctor() == null ? null : v.getPrimaryDoctor().getFullName(),
                    r.getStatus() == EmrRecordStatus.SIGNED);
        }).orElse(null);
    }

    private List<String> validateRecord(Visit visit, EmrVersionVO version) {
        List<String> missing = validateSource(visit);
        if (version == null)
            return missing;
        Map<String, String> summary = version.getDocuments().stream()
                .filter(document -> "TREATMENT_SUMMARY".equals(document.getDocumentCode()))
                .findFirst().map(this::documentManualFields).orElse(Map.of());
        if (blank(summary.get("dischargeCondition")))
            missing.add("Thiếu tình trạng người bệnh khi kết thúc lượt khám (Tổng kết bệnh án ngoại trú).");
        if (blank(summary.get("followupInstructions")))
            missing.add("Thiếu hướng theo dõi hoặc kế hoạch điều trị tiếp theo (Tổng kết bệnh án ngoại trú).");
        return missing;
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private List<String> warningsFor(Visit visit) {
        ClinicalExamination exam = examinations.findByVisit_VisitId(visit.getVisitId()).orElse(null);
        List<String> warnings = new ArrayList<>();
        if (exam == null)
            return warnings;
        if (blank(exam.getHistoryIllness()))
            warnings.add("Chưa ghi diễn biến bệnh sử; khai thác thêm ở lần khám tiếp theo.");
        if (blank(exam.getVitalSignsJson()))
            warnings.add("Chưa ghi dấu hiệu sinh tồn.");
        if (blank(exam.getExtraoralExam()))
            warnings.add("Chưa ghi khám ngoài miệng / khớp thái dương hàm.");
        if (blank(exam.getIntraoralExam()))
            warnings.add("Chưa ghi khám trong miệng.");
        if (blank(exam.getOdontogramChartJson()))
            warnings.add("Chưa có sơ đồ răng trong phiếu khám.");
        return warnings;
    }

    private List<String> validateSource(Visit visit) {
        List<String> missing = new ArrayList<>();
        ClinicalExamination exam = examinations.findByVisit_VisitId(visit.getVisitId()).orElse(null);
        if (exam == null)
            missing.add("Chưa có phiếu khám lâm sàng.");
        String complaint = exam == null ? visit.getInitialSymptoms() : exam.getChiefComplaint();
        if (complaint == null || complaint.isBlank())
            missing.add("Thiếu lý do vào khám/triệu chứng chính.");
        if (visit.getPrimaryDoctor() == null)
            missing.add("Chưa gán bác sĩ khám bệnh.");
        List<ExaminationDiagnosis> rows = diagnoses.findByVisitIdWithDetails(visit.getVisitId());
        Optional<ExaminationDiagnosis> main = rows.stream()
                .filter(d -> d.getDiagnosisType() == DiagnosisType.MAIN).findFirst();
        if (main.isEmpty())
            missing.add("Thiếu chẩn đoán chính.");
        else if (main.get().getIcd10Disease() == null)
            missing.add("Chẩn đoán chính chưa có mã ICD-10.");
        if (exam != null && blank(exam.getSummaryAssessment())
                && blank(visit.getNotes())
                && main.isEmpty()
                && performedServices.findByVisitIdWithDetails(visit.getVisitId()).isEmpty())
            missing.add("Thiếu kết luận khám lâm sàng.");
        if (visit.getPrimaryDoctor() != null && blank(visit.getPrimaryDoctor().getPracticeLicenseNo()))
            missing.add("Bác sĩ khám chưa có số giấy phép hành nghề.");
        return missing;
    }

    private Visit requireRecordVisit(Long visitId, EmrAccess.Scope scope) {
        Visit visit = visits.findWithDetailsById(visitId)
                .filter(v -> v.getEmrRecord() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bệnh án."));
        access.requireBranch(scope, visit.getBranch().getBranchId());
        if (isSoftDeleted(visit)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Hồ sơ bệnh án đã bị xóa nháp.");
        }
        return visit;
    }

    private void requireWriteAccess(EmrAccess.Scope scope, Visit visit) {
        if (visit == null) {
            if (scope.admin()) {
                return;
            }
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ bác sĩ phụ trách ca khám hoặc bác sĩ được ủy quyền khám thay mới có quyền chỉnh sửa bệnh án này.");
        }
        if (isAuthorizedDoctorOrCover(visit, scope.user())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Chỉ bác sĩ phụ trách ca khám hoặc bác sĩ được ủy quyền khám thay mới có quyền chỉnh sửa bệnh án này.");
    }

    private boolean isAuthorizedDoctorOrCover(Visit visit, User actor) {
        if (visit == null || actor == null || actor.getUserId() == null) {
            return false;
        }
        if (visit.getPrimaryDoctor() != null && visit.getPrimaryDoctor().getUser() != null
                && Objects.equals(visit.getPrimaryDoctor().getUser().getUserId(), actor.getUserId())) {
            return true;
        }
        if (coverGrants != null && staffProfiles != null && visit.getVisitId() != null) {
            Optional<StaffProfile> staffOpt = staffProfiles.findByUser_UserId(actor.getUserId());
            if (staffOpt.isPresent()) {
                return coverGrants.existsByVisitVisitIdAndCoveringDoctorStaffIdAndRevokedAtIsNullAndExpiresAtAfter(
                        visit.getVisitId(), staffOpt.get().getStaffId(), LocalDateTime.now());
            }
        }
        return false;
    }

    private EmrVersionVO currentVersion(EmrRecordVO record) {
        Integer targetNo = record.getCurrentVersionNumber();
        return record.getVersions().stream()
                .filter(v -> Objects.equals(v.getVersionNumber(), targetNo))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Bệnh án thiếu phiên bản hiện hành."));
    }

    private long computeVersionId(Long visitId, Integer versionNumber) {
        long base = visitId != null ? visitId : 0L;
        int ver = versionNumber != null ? versionNumber : 1;
        return base * 1000L + ver;
    }

    private void audit(Visit visit, EmrVersionVO version, User actor, String action, String details) {
        SystemAuditLog event = new SystemAuditLog();
        event.setEntityTable("EMR_RECORD");
        event.setEntityId(visit != null && visit.getVisitId() != null ? visit.getVisitId() : 0L);
        event.setAction(action);
        event.setUser(actor);
        if (visit != null) {
            event.setBranch(visit.getBranch());
        }
        event.setMetadataJson(AuditService.serialize(mapOf(
                "versionId", version != null ? version.getVersionId() : null,
                "details", details)));
        audits.save(event);
    }

    private RecordRow row(Visit v) {
        EmrRecordVO r = v.getEmrRecord();
        return new RecordRow(v.getVisitId(), r.getRecordCode(), v.getVisitId(),
                v.getVisitCode(), v.getPatientProfile().getProfileId(),
                v.getPatientProfile().getPatientCode(),
                v.getPatientProfile().getFullName(), v.getBranch().getBranchName(),
                v.getPrimaryDoctor() == null ? null : v.getPrimaryDoctor().getFullName(),
                v.getCheckInAt(), r.getStatus(), r.getCurrentVersionNumber(), r.getUpdatedAt());
    }

    private boolean matches(Visit v, String query) {
        EmrRecordVO r = v.getEmrRecord();
        return contains(r != null ? r.getRecordCode() : null, query)
                || contains(v.getVisitCode(), query)
                || contains(v.getPatientProfile().getPatientCode(), query)
                || contains(v.getPatientProfile().getFullName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Không thể tạo snapshot bệnh án.", ex);
        }
    }

    private String prettyJson(Object value) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Không thể xuất bệnh án.", ex);
        }
    }

    private Map<String, Object> parseJson(String json) {
        try {
            return mapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Snapshot bệnh án không hợp lệ.", ex);
        }
    }

    private Map<String, Object> mapOf(Object... values) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2)
            map.put((String) values[i], values[i + 1]);
        return map;
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private void conflict(String message) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    public record Dashboard(List<RecordRow> records, List<EligibleVisitRow> eligibleVisits,
            long total, long signed, long waitingSignature) {
    }

    public record RecordRow(Long id, String code, Long visitId, String visitCode, Long patientId,
            String patientCode,
            String patientName, String branchName, String doctorName, LocalDateTime checkInAt,
            EmrRecordStatus status, Integer versionNumber, LocalDateTime updatedAt) {
    }

    public record EligibleVisitRow(Long visitId, String visitCode, String patientCode, String patientName,
            LocalDateTime checkInAt, String branchName, String doctorName,
            boolean ready, List<String> missing) {
    }

    public record RecordDetail(RecordRow record, Integer currentVersion, EmrVersionStatus versionStatus,
            String contentHash,
            Map<String, Object> snapshot, boolean stale, List<String> missing, List<String> warnings,
            List<DocumentRow> documents, Map<String, Map<String, String>> documentFields,
            List<AttachmentRow> attachments,
            List<SignatureRow> signatures,
            List<VersionRow> versions, List<AuditRow> audits,
            boolean canRefresh, boolean canValidate, boolean canLock,
            boolean canDoctorSign, boolean canAmend) {
    }

    public record DocumentRow(String code, String title, String type, Integer sortOrder, String hash,
            Map<String, String> fields) {
    }

    public record AttachmentRow(Long id, String caption, String name, String mimeType,
            Long byteSize, String sha256, LocalDateTime capturedAt) {
    }

    public record AttachmentDownload(byte[] bytes, String mimeType, String name) {
    }

    public record SignatureRow(Long id, EmrSignerType type, String signerName, String provider,
            EmrSignatureStatus status, LocalDateTime signedAt, String transactionId) {
    }

    public record VersionRow(Integer number, EmrVersionStatus status, LocalDateTime createdAt,
            LocalDateTime lockedAt, LocalDateTime signedAt, String reason, String hash) {
    }

    public record AuditRow(String action, String details, String actor, LocalDateTime createdAt) {
    }

    public record ValidationResult(boolean ready, List<String> missing) {
    }
}
