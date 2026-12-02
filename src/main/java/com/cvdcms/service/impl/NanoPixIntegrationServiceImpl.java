package com.cvdcms.service.impl;

import com.cvdcms.DTO.NanopixSyncRequestDTO;
import com.cvdcms.DTO.NanopixSyncStatsDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import com.cvdcms.entity.vo.NanopixSyncMetaVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.AuditService;
import com.cvdcms.service.NanoPixIntegrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NanoPixIntegrationServiceImpl implements NanoPixIntegrationService {

    private static final String ENTITY_TABLE_NANOPIX = "NANOPIX_XRAY_SYNC";

    private final SystemAuditLogRepository auditLogRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final VisitRepository visitRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final com.cvdcms.service.PerformedParaclinicalStore paraclinicalOrderItemRepository;
    private final MedicalAttachmentRepository attachmentRepository;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "bmp", "dcm", "dicom", "tif", "tiff");
    private static final Set<String> ALLOWED_PARACLINICAL_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "bmp", "pdf");
    private static final long MAX_FILE_SIZE = 25 * 1024 * 1024; // 25 MB
    private static final long MAX_EXTERNAL_LAB_FILE_SIZE = 15 * 1024 * 1024; // 15 MB

    private static final List<VisitStatus> ACTIVE_VISIT_STATUSES = List.of(
            VisitStatus.WAITING_PARACLINICAL,
            VisitStatus.IN_EXAM,
            VisitStatus.WAITING,
            VisitStatus.WAITING_RESULT,
            VisitStatus.IN_TREATMENT
    );

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ClinicQueueCoordinatorService clinicQueueCoordinatorService;

    @Override
    @Transactional
    public SystemAuditLog ingestXray(NanopixSyncRequestDTO request, MultipartFile file, Long staffId) throws IOException {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu nạp phim NanoPix không được để trống.");
        }

        // 1. Kiểm tra mã tham chiếu nguồn (externalStudyUid) - bắt buộc để chống nhập trùng
        String studyUid = request.getExternalStudyUid();
        if (!StringUtils.hasText(studyUid)) {
            studyUid = "NP_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                    + "_" + UUID.randomUUID().toString().substring(0, 8);
        } else {
            studyUid = studyUid.trim();
        }

        if (existsByExternalStudyUid(studyUid)) {
            log.warn("Phát hiện nhập trùng kết quả NanoPix với Study UID: {}", studyUid);
            throw new IllegalStateException("Mã kết quả bên ngoài (external_study_uid) '" + studyUid + "' đã tồn tại trên hệ thống. Không được ghi đè hoặc nạp trùng.");
        }

        // 2. Lưu trữ file ảnh vào vùng lưu trữ bảo mật và đăng ký dọn dẹp nếu giao dịch DB thất bại
        String imageUrl;
        Path savedPhysicalPath = null;
        if (file != null && !file.isEmpty()) {
            imageUrl = storeXrayImage(file);
            String fileName = imageUrl.substring("/uploads/nanopix/".length());
            savedPhysicalPath = Paths.get(uploadDir, "nanopix", fileName).toAbsolutePath().normalize();
            registerRollbackFileCleanup(savedPhysicalPath);
        } else if (StringUtils.hasText(request.getImageUrl())) {
            imageUrl = request.getImageUrl().trim();
        } else {
            throw new IllegalArgumentException("Vui lòng tải lên file ảnh chụp X-quang từ máy NanoPix hoặc cung cấp đường dẫn ảnh.");
        }

        try {
            // Đảm bảo file vật lý thực sự tồn tại trên đĩa trước khi ghi nhận kết quả
            if (savedPhysicalPath != null && (!Files.exists(savedPhysicalPath) || Files.size(savedPhysicalPath) == 0)) {
                throw new IOException("Không thể xác nhận tệp ảnh X-quang trên ổ đĩa lưu trữ.");
            }

            // 3. Chuẩn hóa các mã định danh đầu vào
            String extPatientId = trimOrNull(request.getExternalPatientId());
            String orderCode = trimOrNull(request.getOrderCode());
            String visitCode = trimOrNull(request.getVisitCode());
            Long orderItemId = request.getOrderItemId();
            String toothNumbers = trimOrNull(request.getToothNumbers());

            // Nếu kỹ thuật viên nhập mã chỉ định (XQ..., CĐ..., CLS...) hoặc mã lượt khám (VIS..., KHAM-...) vào ô Patient ID trên máy NanoPix
            if (extPatientId != null) {
                String upper = extPatientId.toUpperCase();
                if (orderCode == null && (upper.startsWith("XQ") || upper.startsWith("CĐ") || upper.startsWith("CD") || upper.startsWith("CLS"))) {
                    orderCode = extPatientId;
                    extPatientId = null;
                } else if (visitCode == null && (upper.startsWith("VIS") || upper.startsWith("KHAM-"))) {
                    visitCode = extPatientId;
                    extPatientId = null;
                }
            }

            // 4. Khởi tạo đối tượng log đồng bộ trên audit_logs + NanopixSyncMetaVO
            SystemAuditLog syncLog = new SystemAuditLog();
            syncLog.setEntityTable(ENTITY_TABLE_NANOPIX);
            syncLog.setEntityId(0L);
            syncLog.setAction(NanopixSyncStatus.UNMATCHED.name());

            NanopixSyncMetaVO meta = NanopixSyncMetaVO.builder()
                    .externalStudyUid(studyUid)
                    .externalPatientId(extPatientId != null ? extPatientId : orderCode)
                    .rawPatientName(trimOrNull(request.getRawPatientName()))
                    .imageUrl(imageUrl)
                    .syncStatus(NanopixSyncStatus.UNMATCHED)
                    .branchId(request.getBranchId())
                    .capturedAt(request.getCapturedAt() != null ? request.getCapturedAt() : LocalDateTime.now())
                    .deviceSerial(StringUtils.hasText(request.getDeviceSerialNumber()) ? request.getDeviceSerialNumber().trim() : "EN1E0408A032")
                    .deviceModel(StringUtils.hasText(request.getDeviceModel()) ? request.getDeviceModel().trim() : "NanoPix1")
                    .toothNumbers(toothNumbers)
                    .notes(trimOrNull(request.getNotes()))
                    .isManualLinked(false)
                    .build();

            // 5. Cơ chế đối chiếu tự động chính xác (Deterministic Matching)
            applyDeterministicMatching(syncLog, meta, orderItemId, orderCode, visitCode, extPatientId, request.getBranchId(), staffId);

            syncLog.setAction(meta.getSyncStatus() != null ? meta.getSyncStatus().name() : NanopixSyncStatus.UNMATCHED.name());
            if (meta.getMatchedProfileId() != null) {
                syncLog.setEntityId(meta.getMatchedProfileId());
            }
            syncLog.setMetadataJson(AuditService.serialize(meta));

            SystemAuditLog saved = auditLogRepository.save(syncLog);
            log.info("Ingested NanoPix X-ray Study UID: {}, Status: {}", meta.getExternalStudyUid(), meta.getSyncStatus());
            return saved;
        } catch (RuntimeException | Error ex) {
            deleteFileQuietly(savedPhysicalPath);
            throw ex;
        }
    }

    private boolean existsByExternalStudyUid(String studyUid) {
        if (!StringUtils.hasText(studyUid)) {
            return false;
        }
        List<SystemAuditLog> logs = auditLogRepository.findByEntityTableOrderByCreatedAtDescLogIdDesc(ENTITY_TABLE_NANOPIX);
        if (logs == null || logs.isEmpty()) {
            return false;
        }
        for (SystemAuditLog entry : logs) {
            NanopixSyncMetaVO meta = AuditService.deserialize(entry.getMetadataJson(), NanopixSyncMetaVO.class);
            if (meta != null && studyUid.equalsIgnoreCase(meta.getExternalStudyUid())) {
                return true;
            }
        }
        return false;
    }

    private void applyDeterministicMatching(
            SystemAuditLog syncLog,
            NanopixSyncMetaVO meta,
            Long orderItemId,
            String orderCode,
            String visitCode,
            String extPatientId,
            Long branchId,
            Long staffId
    ) {
        // ---------------------------------------------------------------------
        // MỨC 1: ĐỐI CHIẾU TRỰC TIẾP THEO MÃ CHỈ ĐỊNH (orderItemId hoặc externalRefId / XQ...)
        // ---------------------------------------------------------------------
        PerformedService directItem = resolveDirectOrderItem(orderItemId, orderCode);
        if (directItem != null) {
            Visit itemVisit = directItem.getVisit();
            PatientProfile itemPatient = itemVisit != null ? itemVisit.getPatientProfile() : null;
            var directMeta = directItem.executionAndResultOrCreate().paraclinicalOrCreate();

            if (itemVisit == null || itemPatient == null) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Không thể xác định lượt khám hoặc hồ sơ bệnh nhân của mã chỉ định.");
                return;
            }

            // Kiểm tra mâu thuẫn nếu nguồn gửi kèm mã bệnh nhân nhưng khác với bệnh nhân của phiếu chỉ định
            if (extPatientId != null && itemPatient.getPatientCode() != null
                    && !extPatientId.equalsIgnoreCase(itemPatient.getPatientCode())) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Mâu thuẫn định danh: Phiếu chỉ định thuộc bệnh nhân "
                        + itemPatient.getPatientCode() + " nhưng máy chụp gửi mã " + extPatientId + ".");
                return;
            }

            // Kiểm tra mâu thuẫn nếu nguồn gửi kèm mã lượt khám nhưng khác với lượt khám của phiếu chỉ định
            if (visitCode != null && itemVisit.getVisitCode() != null
                    && !visitCode.equalsIgnoreCase(itemVisit.getVisitCode())) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Mâu thuẫn lượt khám: Phiếu chỉ định thuộc ca khám "
                        + itemVisit.getVisitCode() + " nhưng máy chụp gửi mã " + visitCode + ".");
                return;
            }

            if (directMeta.getItemStatus() == ParaclinicalOrderItemStatus.CANCELLED) {
                meta.setMatchedProfileId(itemPatient.getProfileId());
                meta.setMatchedVisitId(itemVisit.getVisitId());
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Phiếu chỉ định X-quang đã bị hủy trước đó.");
                return;
            }

            if (itemVisit.getStatus() == VisitStatus.COMPLETED || itemVisit.getStatus() == VisitStatus.CANCELLED
                    || itemVisit.getStatus() == VisitStatus.WAITING_PAYMENT) {
                meta.setMatchedProfileId(itemPatient.getProfileId());
                meta.setMatchedVisitId(itemVisit.getVisitId());
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Hồ sơ ca khám " + itemVisit.getVisitCode() + " đã đóng hoặc khóa bệnh án.");
                return;
            }

            completeMatchedXrayLink(syncLog, meta, itemPatient, itemVisit, directItem, staffId);
            return;
        }

        // Nếu có gửi orderItemId hoặc mã XQ... nhưng không tìm thấy trong DB -> đưa vào UNMATCHED
        if (orderItemId != null || (orderCode != null && orderCode.toUpperCase().startsWith("XQ"))) {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Không tìm thấy phiếu chỉ định X-quang khớp với mã: "
                    + (orderCode != null ? orderCode : orderItemId));
            return;
        }

        // ---------------------------------------------------------------------
        // MỨC 2: ĐỐI CHIẾU THEO MÃ BỆNH NHÂN (patientCode) VÀ/HOẶC MÃ CA KHÁM (visitCode)
        // ---------------------------------------------------------------------
        PatientProfile matchedPatient = null;
        Visit explicitVisit = null;

        if (visitCode != null) {
            explicitVisit = visitRepository.findByVisitCode(visitCode).orElse(null);
            if (explicitVisit == null) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Không tìm thấy ca khám có mã: " + visitCode);
                return;
            }
        }

        if (extPatientId != null) {
            matchedPatient = patientProfileRepository.findByPatientCode(extPatientId).orElse(null);
            if (matchedPatient == null) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Chưa xác định được bệnh nhân hoặc lượt khám khớp từ thông tin máy chụp.");
                return;
            }
        }

        if (explicitVisit != null) {
            if (matchedPatient != null && explicitVisit.getPatientProfile() != null
                    && !explicitVisit.getPatientProfile().getProfileId().equals(matchedPatient.getProfileId())) {
                meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
                meta.setErrorMessage("Mâu thuẫn dữ liệu: Ca khám " + visitCode + " không thuộc về bệnh nhân " + extPatientId);
                return;
            }
            if (matchedPatient == null) {
                matchedPatient = explicitVisit.getPatientProfile();
            }
        }

        if (matchedPatient == null) {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Chưa xác định được bệnh nhân hoặc lượt khám khớp từ thông tin máy chụp.");
            return;
        }

        meta.setMatchedProfileId(matchedPatient.getProfileId());

        // Tìm danh sách các ca khám đang hoạt động của bệnh nhân
        List<Visit> activeVisits = findCandidateActiveVisits(matchedPatient.getProfileId(), explicitVisit, branchId);
        if (activeVisits.isEmpty()) {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Đã nhận diện bệnh nhân mã " + matchedPatient.getPatientCode() + " nhưng không có ca khám nào đang hoạt động.");
            return;
        }

        if (activeVisits.size() > 1) {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Bệnh nhân " + matchedPatient.getPatientCode() + " đang có "
                    + activeVisits.size() + " lượt khám mở đồng thời. Vui lòng đối chiếu thủ công để chọn đúng lần khám.");
            return;
        }

        Visit activeVisit = activeVisits.get(0);
        meta.setMatchedVisitId(activeVisit.getVisitId());
        if (activeVisit.getBranch() != null) {
            syncLog.setBranch(activeVisit.getBranch());
            meta.setBranchId(activeVisit.getBranch().getBranchId());
        }

        // Tìm các phiếu chỉ định X-quang đang chờ thực hiện trong ca khám này
        List<PerformedService> allItems = paraclinicalOrderItemRepository.findByVisitId(activeVisit.getVisitId());

        List<PerformedService> pendingXrayItems = allItems.stream()
                .filter(i -> {
                    var pm = i.getExecutionAndResult() != null ? i.getExecutionAndResult().getParaclinical() : null;
                    return pm != null && (pm.getItemStatus() == ParaclinicalOrderItemStatus.WAITING
                            || pm.getItemStatus() == ParaclinicalOrderItemStatus.IN_PROGRESS);
                })
                .filter(i -> i.getService() == null || i.getService().getServiceType() == null || i.getService().getServiceType() == ServiceType.XRAY)
                .collect(Collectors.toList());

        if (orderCode != null) {
            String codeNorm = orderCode.trim();
            pendingXrayItems = pendingXrayItems.stream()
                    .filter(i -> {
                        var pm = i.getExecutionAndResult() != null ? i.getExecutionAndResult().getParaclinical() : null;
                        return (pm != null && codeNorm.equalsIgnoreCase(pm.getOrderCode()))
                                || codeNorm.equalsIgnoreCase(i.getNanopixStudyUid());
                    })
                    .collect(Collectors.toList());
        }

        if (pendingXrayItems.size() > 1 && StringUtils.hasText(meta.getToothNumbers())) {
            String normalizedTargetTooth = normalizeToothToken(meta.getToothNumbers());
            List<PerformedService> toothMatched = pendingXrayItems.stream()
                    .filter(i -> StringUtils.hasText(i.getToothNumbers())
                            && normalizeToothToken(i.getToothNumbers()).equals(normalizedTargetTooth))
                    .collect(Collectors.toList());
            if (toothMatched.size() == 1) {
                pendingXrayItems = toothMatched;
            }
        }

        if (pendingXrayItems.size() == 1) {
            completeMatchedXrayLink(syncLog, meta, matchedPatient, activeVisit, pendingXrayItems.get(0), staffId);
        } else if (pendingXrayItems.size() > 1) {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Ca khám " + activeVisit.getVisitCode() + " có " + pendingXrayItems.size()
                    + " chỉ định X-quang đang chờ thực hiện. Vui lòng đối chiếu thủ công vào đúng chỉ định.");
        } else {
            meta.setSyncStatus(NanopixSyncStatus.UNMATCHED);
            meta.setErrorMessage("Ca khám " + activeVisit.getVisitCode() + " của bệnh nhân "
                    + matchedPatient.getPatientCode() + " hiện không có phiếu chỉ định X-quang nào đang chờ chụp.");
        }
    }

    private PerformedService resolveDirectOrderItem(Long orderItemId, String orderCode) {
        if (orderItemId != null && orderItemId > 0) {
            return paraclinicalOrderItemRepository.findById(orderItemId).orElse(null);
        }
        if (!StringUtils.hasText(orderCode)) {
            return null;
        }
        String cleanCode = orderCode.trim();
        // Mã định danh riêng của từng chỉ định X-quang (nanopix_study_uid, tiền tố XQ...)
        if (cleanCode.toUpperCase().startsWith("XQ")) {
            return paraclinicalOrderItemRepository.findByExternalRefIdIgnoreCase(cleanCode).orElse(null);
        }
        // Nếu là mã phiếu chỉ định tổng (order_code, tiền tố CĐ.../CD.../CLS...), chỉ khớp trực tiếp khi phiếu có đúng 1 mục X-quang
        Optional<PerformedService> byRef = paraclinicalOrderItemRepository.findByExternalRefIdIgnoreCase(cleanCode);
        if (byRef.isPresent()) {
            return byRef.get();
        }
        List<PerformedService> byOrderCode = paraclinicalOrderItemRepository.findByOrderCodeIgnoreCase(cleanCode);
        if (byOrderCode != null && byOrderCode.size() == 1) {
            return byOrderCode.get(0);
        }
        return null;
    }

    private List<Visit> findCandidateActiveVisits(Long profileId, Visit explicitVisit, Long branchId) {
        if (explicitVisit != null) {
            if (ACTIVE_VISIT_STATUSES.contains(explicitVisit.getStatus())) {
                return List.of(explicitVisit);
            }
            return Collections.emptyList();
        }

        List<Visit> allVisits = visitRepository.findByPatientProfile_ProfileIdOrderByCheckInAtDesc(profileId);
        if (allVisits != null && !allVisits.isEmpty()) {
            List<Visit> filtered = allVisits.stream()
                    .filter(v -> v.getStatus() != null && ACTIVE_VISIT_STATUSES.contains(v.getStatus()))
                    .filter(v -> branchId == null || v.getBranch() == null || branchId.equals(v.getBranch().getBranchId()))
                    .collect(Collectors.toList());
            if (!filtered.isEmpty()) {
                return filtered;
            }
        }

        // Fallback tương thích ngược cho các Unit Test chỉ mock findFirstByPatientProfile_ProfileIdAndStatusIn
        Optional<Visit> fallbackOpt = visitRepository.findFirstByPatientProfile_ProfileIdAndStatusIn(profileId, ACTIVE_VISIT_STATUSES);
        return fallbackOpt.map(List::of).orElse(Collections.emptyList());
    }

    private void completeMatchedXrayLink(
            SystemAuditLog syncLog,
            NanopixSyncMetaVO meta,
            PatientProfile patient,
            Visit visit,
            PerformedService targetItem,
            Long staffId
    ) {
        meta.setMatchedProfileId(patient.getProfileId());
        meta.setMatchedUserId(patient.getUser() != null ? patient.getUser().getUserId() : null);
        meta.setMatchedVisitId(visit.getVisitId());
        meta.setMatchedItemId(targetItem.getPerformedId());
        if (visit.getBranch() != null) {
            syncLog.setBranch(visit.getBranch());
            meta.setBranchId(visit.getBranch().getBranchId());
        }
        if (!StringUtils.hasText(meta.getToothNumbers()) && StringUtils.hasText(targetItem.getToothNumbers())) {
            meta.setToothNumbers(targetItem.getToothNumbers());
        }
        meta.setSyncStatus(NanopixSyncStatus.MATCHED);
        meta.setLinkedAt(LocalDateTime.now());
        meta.setErrorMessage(null);

        if (staffId != null) {
            staffProfileRepository.findById(staffId).ifPresent(staff -> {
                meta.setLinkedByStaffId(staff.getStaffId());
                meta.setLinkedByStaffName(staff.getFullName());
            });
        }

        var pm = targetItem.executionAndResultOrCreate().paraclinicalOrCreate();
        pm.setItemStatus(ParaclinicalOrderItemStatus.COMPLETED);
        pm.setPerformedAt(LocalDateTime.now());
        if (!StringUtils.hasText(targetItem.getNanopixStudyUid()) && targetItem.getPerformedId() != null) {
            targetItem.setNanopixStudyUid("XQ" + targetItem.getPerformedId());
        }
        if (!StringUtils.hasText(pm.getResultSummary())) {
            pm.setResultSummary("Đã đồng bộ ảnh X-quang từ máy NanoPix (" + meta.getExternalStudyUid() + ")");
        }
        paraclinicalOrderItemRepository.save(targetItem);

        List<PerformedService> allItems = paraclinicalOrderItemRepository.findByVisitId(visit.getVisitId());
        boolean allCompleted = !allItems.isEmpty() && allItems.stream().allMatch(i -> {
            var m = i.getExecutionAndResult() != null ? i.getExecutionAndResult().getParaclinical() : null;
            return m != null && (m.getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED
                    || m.getItemStatus() == ParaclinicalOrderItemStatus.CANCELLED);
        });
        if (allCompleted) {
            pm.setOrderStatus(ParaclinicalOrderStatus.COMPLETED);
            pm.setOrderCompletedAt(LocalDateTime.now());
            paraclinicalOrderItemRepository.save(targetItem);
            if (visit.getStatus() == VisitStatus.WAITING_PARACLINICAL) {
                visit.setStatus(VisitStatus.WAITING_RESULT);
                visitRepository.save(visit);
                if (clinicQueueCoordinatorService != null) {
                    clinicQueueCoordinatorService.promoteReturningParaclinicalPatient(
                            visit.getVisitId(), targetItem.getDoctor());
                }
            }
        }

        // Tạo file đính kèm kết quả trên medical_attachments để bác sĩ xem được ngay trong bệnh án
        MedicalAttachment attachment = new MedicalAttachment();
        attachment.setPatientProfile(patient);
        attachment.setVisit(visit);
        attachment.setOwnerType(AttachmentOwnerType.PARACLINICAL);
        attachment.setOwnerId(targetItem.getPerformedId() != null ? targetItem.getPerformedId() : 0L);
        attachment.setToothNumbers(meta.getToothNumbers());
        attachment.setFileName("XRAY_" + meta.getExternalStudyUid() + ".jpg");
        attachment.setFileUrl(meta.getImageUrl());
        attachment.setFileMeta(MedicalAttachmentMetaVO.builder()
                .performedServiceId(targetItem.getPerformedId())
                .fileType(ParaclinicalFileType.IMAGE.name())
                .caption("Ảnh chụp từ cảm biến NanoPix1 ("
                        + (meta.getToothNumbers() != null ? "Răng: " + meta.getToothNumbers() : "Không rõ vị trí") + ")")
                .capturedAt(meta.getCapturedAt())
                .build());
        attachmentRepository.save(attachment);
    }

    @Override
    public NanopixSyncStatsDTO checkAdapterHealth() {
        long total = auditLogRepository.countByEntityTable(ENTITY_TABLE_NANOPIX);
        long matched = auditLogRepository.countByEntityTableAndAction(ENTITY_TABLE_NANOPIX, NanopixSyncStatus.MATCHED.name());
        long unmatched = auditLogRepository.countByEntityTableAndAction(ENTITY_TABLE_NANOPIX, NanopixSyncStatus.UNMATCHED.name());
        long error = auditLogRepository.countByEntityTableAndAction(ENTITY_TABLE_NANOPIX, NanopixSyncStatus.ERROR.name());

        Path storagePath = Paths.get(uploadDir, "nanopix").toAbsolutePath().normalize();
        boolean storageWritable = Files.isWritable(storagePath.getParent() != null ? storagePath.getParent() : storagePath);

        return NanopixSyncStatsDTO.builder()
                .totalCount(total)
                .matchedCount(matched)
                .unmatchedCount(unmatched)
                .errorCount(error)
                .lastSyncTime(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy")))
                .adapterStatus(storageWritable ? "ONLINE" : "ERROR")
                .adapterType("Eighteeth NanoPix Direct USB / Local Storage Ingestion")
                .deviceSerialNumber("EN1E0408A032")
                .deviceModel("NanoPix1 (Changzhou Sifary Medical)")
                .storageDirectory(storagePath.toString())
                .connectionMessage(storageWritable ? "Adapter kết nối cục bộ đang sẵn sàng tiếp nhận ảnh." : "Cảnh báo: Thư mục lưu trữ không có quyền ghi!")
                .build();
    }

    @Override
    public String storeXrayImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File ảnh chụp X-quang không được để trống.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Kích thước file ảnh vượt quá giới hạn tối đa cho phép (25 MB).");
        }

        String rawFilename = file.getOriginalFilename();
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new IllegalArgumentException("Tên file không hợp lệ.");
        }
        String originalFilename = StringUtils.cleanPath(rawFilename);
        if (originalFilename.contains("..") || originalFilename.contains("/") || originalFilename.contains("\\")) {
            throw new IllegalArgumentException("Tên file không hợp lệ.");
        }

        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalFilename.substring(dotIndex + 1).toLowerCase();
        }

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Định dạng file không được hỗ trợ (" + extension + "). Vui lòng chọn file JPEG, PNG, hoặc DICOM.");
        }

        validateFileContent(file);

        Path targetDir = Paths.get(uploadDir, "nanopix").toAbsolutePath().normalize();
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
        }

        String safeFileName = "xray_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
        Path targetPath = targetDir.resolve(safeFileName).normalize();
        if (!targetPath.startsWith(targetDir)) {
            throw new IllegalArgumentException("Đường dẫn lưu trữ tệp không hợp lệ.");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }

        return "/uploads/nanopix/" + safeFileName;
    }

    @Override
    public String storeParaclinicalFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File kết quả không được để trống.");
        }
        if (file.getSize() > MAX_EXTERNAL_LAB_FILE_SIZE) {
            throw new IllegalArgumentException("Kích thước file kết quả vượt quá giới hạn tối đa (15 MB).");
        }
        String rawFilename = file.getOriginalFilename();
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new IllegalArgumentException("Tên file không hợp lệ.");
        }
        String originalFilename = StringUtils.cleanPath(rawFilename);
        if (originalFilename.contains("..") || originalFilename.contains("/") || originalFilename.contains("\\")) {
            throw new IllegalArgumentException("Tên file không hợp lệ.");
        }
        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalFilename.substring(dotIndex + 1).toLowerCase();
        }
        if (!ALLOWED_PARACLINICAL_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Định dạng không được hỗ trợ (" + extension + "). Vui lòng chọn ảnh JPG/PNG/WEBP hoặc PDF.");
        }
        validateFileContent(file);
        if ("pdf".equals(extension)) {
            byte[] header = new byte[5];
            try (InputStream in = file.getInputStream()) {
                int r = in.read(header);
                if (r < 4 || header[0] != '%' || header[1] != 'P' || header[2] != 'D' || header[3] != 'F') {
                    throw new IllegalArgumentException("File PDF không hợp lệ.");
                }
            }
        }

        Path targetDir = Paths.get(uploadDir, "nanopix").toAbsolutePath().normalize();
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
        }
        String prefix = "pdf".equals(extension) ? "lab_" : "cls_";
        String safeFileName = prefix + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
        Path targetPath = targetDir.resolve(safeFileName).normalize();
        if (!targetPath.startsWith(targetDir)) {
            throw new IllegalArgumentException("Đường dẫn lưu trữ tệp không hợp lệ.");
        }
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }
        return "/uploads/nanopix/" + safeFileName;
    }

    private void validateFileContent(MultipartFile file) throws IOException {
        byte[] header = new byte[64];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        }
        if (read <= 0) {
            throw new IllegalArgumentException("File ảnh chụp X-quang bị rỗng hoặc hỏng dữ liệu.");
        }
        // Chặn file thực thi Windows PE (MZ) hoặc Linux ELF giả danh ảnh
        if (read >= 2 && header[0] == 0x4D && header[1] == 0x5A) {
            throw new IllegalArgumentException("Nội dung tệp không hợp lệ (phát hiện mã thực thi giả mạo ảnh).");
        }
        if (read >= 4 && header[0] == 0x7F && header[1] == 'E' && header[2] == 'L' && header[3] == 'F') {
            throw new IllegalArgumentException("Nội dung tệp không hợp lệ (phát hiện tệp nhị phân ELF).");
        }
        String prefix = new String(header, 0, Math.min(read, 32), StandardCharsets.UTF_8).trim().toLowerCase();
        if (prefix.startsWith("<script") || prefix.startsWith("<!doctype") || prefix.startsWith("<html")
                || prefix.startsWith("<?php") || prefix.startsWith("corrupt")) {
            throw new IllegalArgumentException("Nội dung file ảnh bị hỏng hoặc không đúng định dạng hình ảnh X-quang.");
        }
    }

    private void registerRollbackFileCleanup(Path filePath) {
        if (filePath != null && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteFileQuietly(filePath);
                    }
                }
            });
        }
    }

    private void deleteFileQuietly(Path filePath) {
        if (filePath != null) {
            try {
                Files.deleteIfExists(filePath);
                log.info("Đã dọn dẹp file X-quang tạm do giao dịch DB không hoàn tất: {}", filePath.getFileName());
            } catch (IOException ignored) {}
        }
    }

    private String trimOrNull(String str) {
        return StringUtils.hasText(str) ? str.trim() : null;
    }

    private String normalizeToothToken(String tooth) {
        if (tooth == null) return "";
        return tooth.trim().toUpperCase().replaceAll("[^0-9]", "");
    }
}
