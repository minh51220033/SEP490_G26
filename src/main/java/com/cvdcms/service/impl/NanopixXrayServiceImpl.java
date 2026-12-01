package com.cvdcms.service.impl;

import com.cvdcms.DTO.BranchOptionDTO;
import com.cvdcms.DTO.NanopixReconciliationRequestDTO;
import com.cvdcms.DTO.NanopixSyncRequestDTO;
import com.cvdcms.DTO.NanopixSyncStatsDTO;
import com.cvdcms.DTO.NanopixXrayResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.AttachmentOwnerType;
import com.cvdcms.entity.enums.NanopixSyncStatus;
import com.cvdcms.entity.enums.ParaclinicalFileType;
import com.cvdcms.entity.enums.ParaclinicalOrderItemStatus;
import com.cvdcms.entity.enums.ParaclinicalOrderStatus;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import com.cvdcms.entity.vo.NanopixSyncMetaVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.AuditService;
import com.cvdcms.service.NanoPixIntegrationService;
import com.cvdcms.service.NanopixXrayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NanopixXrayServiceImpl implements NanopixXrayService {

    private static final String ENTITY_TABLE_NANOPIX = "NANOPIX_XRAY_SYNC";

    private final SystemAuditLogRepository auditLogRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final VisitRepository visitRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ParaclinicalOrderItemRepository paraclinicalOrderItemRepository;
    private final MedicalAttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final NanoPixIntegrationService nanoPixIntegrationService;
    private final BranchRepository branchRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.DoctorNotificationService doctorNotificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ClinicQueueCoordinatorService clinicQueueCoordinatorService;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    @Transactional(readOnly = true)
    public Page<NanopixXrayResponseDTO> getXrays(String statusStr, String keyword, LocalDate fromDate, LocalDate toDate, Long branchId, Pageable pageable, Long userId) {
        String role = requireAuthorizedRole(userId);
        NanopixSyncStatus status = null;
        if (StringUtils.hasText(statusStr) && !"ALL".equalsIgnoreCase(statusStr)) {
            try {
                status = NanopixSyncStatus.valueOf(statusStr.toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        LocalDateTime fromTime = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toTime = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;

        Set<Long> allowedBranchSet = null;
        if (!"ADMIN".equals(role)) {
            List<Long> allowedIds = resolveUserAccessibleBranchIds(userId);
            if (branchId != null) {
                if (!allowedIds.contains(branchId)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Bạn không có quyền xem dữ liệu X-quang của cơ sở khác.");
                }
                allowedBranchSet = Set.of(branchId);
            } else if (allowedIds.isEmpty()) {
                return Page.empty(pageable != null ? pageable : Pageable.unpaged());
            } else {
                allowedBranchSet = new LinkedHashSet<>(allowedIds);
            }
        } else if (branchId != null) {
            allowedBranchSet = Set.of(branchId);
        }

        List<SystemAuditLog> allEntries = status != null
                ? auditLogRepository.findByEntityTableAndActionOrderByCreatedAtDescLogIdDesc(ENTITY_TABLE_NANOPIX, status.name())
                : auditLogRepository.findByEntityTableOrderByCreatedAtDescLogIdDesc(ENTITY_TABLE_NANOPIX);

        final Set<Long> finalBranchSet = allowedBranchSet;
        final NanopixSyncStatus finalStatus = status;
        List<NanopixXrayResponseDTO> filtered = (allEntries != null ? allEntries : List.<SystemAuditLog>of()).stream()
                .map(this::toResponseDTO)
                .filter(Objects::nonNull)
                .filter(dto -> finalStatus == null || finalStatus.name().equalsIgnoreCase(dto.getSyncStatus()))
                .filter(dto -> {
                    LocalDateTime captured = dto.getCapturedAt();
                    if (fromTime != null && (captured == null || captured.isBefore(fromTime))) return false;
                    if (toTime != null && (captured == null || captured.isAfter(toTime))) return false;
                    return true;
                })
                .filter(dto -> finalBranchSet == null || (dto.getBranchId() != null && finalBranchSet.contains(dto.getBranchId())))
                .filter(dto -> {
                    if (kw == null) return true;
                    return containsIgnoreCase(dto.getExternalStudyUid(), kw)
                            || containsIgnoreCase(dto.getExternalPatientId(), kw)
                            || containsIgnoreCase(dto.getRawPatientName(), kw)
                            || containsIgnoreCase(dto.getPatientName(), kw)
                            || containsIgnoreCase(dto.getPatientCode(), kw)
                            || containsIgnoreCase(dto.getToothNumbers(), kw);
                })
                .toList();

        Pageable effectivePageable = pageable != null ? pageable : Pageable.unpaged();
        int total = filtered.size();
        int start = effectivePageable.isPaged() ? (int) Math.min(effectivePageable.getOffset(), total) : 0;
        int end = effectivePageable.isPaged() ? Math.min(start + effectivePageable.getPageSize(), total) : total;
        return new PageImpl<>(filtered.subList(start, end), effectivePageable, total);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NanopixXrayResponseDTO> getUnmatchedXrays(String keyword, Long userId) {
        String role = requireAuthorizedRole(userId);
        String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;
        Set<Long> allowedBranchSet = null;
        if (!"ADMIN".equals(role)) {
            List<Long> allowedIds = resolveUserAccessibleBranchIds(userId);
            if (allowedIds.isEmpty()) {
                return List.of();
            }
            allowedBranchSet = new LinkedHashSet<>(allowedIds);
        }
        final Set<Long> finalBranchSet = allowedBranchSet;
        List<SystemAuditLog> list = auditLogRepository
                .findByEntityTableAndActionOrderByCreatedAtDescLogIdDesc(ENTITY_TABLE_NANOPIX, NanopixSyncStatus.UNMATCHED.name());
        return (list != null ? list : List.<SystemAuditLog>of()).stream()
                .map(this::toResponseDTO)
                .filter(Objects::nonNull)
                .filter(dto -> finalBranchSet == null || (dto.getBranchId() != null && finalBranchSet.contains(dto.getBranchId())))
                .filter(dto -> kw == null
                        || containsIgnoreCase(dto.getExternalStudyUid(), kw)
                        || containsIgnoreCase(dto.getExternalPatientId(), kw)
                        || containsIgnoreCase(dto.getRawPatientName(), kw)
                        || containsIgnoreCase(dto.getToothNumbers(), kw))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public NanopixXrayResponseDTO getXrayDetail(Long syncLogId, Long userId) {
        String role = requireAuthorizedRole(userId);
        SystemAuditLog syncLog = auditLogRepository.findById(syncLogId)
                .filter(e -> ENTITY_TABLE_NANOPIX.equals(e.getEntityTable()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy kết quả X-quang mã: " + syncLogId));
        NanopixSyncMetaVO meta = parseMeta(syncLog);
        if (!"ADMIN".equals(role)) {
            List<Long> allowedIds = resolveUserAccessibleBranchIds(userId);
            Long logBranchId = resolveSyncLogBranchId(syncLog, meta);
            if (allowedIds.isEmpty() || (logBranchId != null && !allowedIds.contains(logBranchId))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bạn không có quyền xem phim X-quang thuộc cơ sở khác.");
            }
        }
        return toResponseDTO(syncLog);
    }

    @Override
    @Transactional
    public NanopixXrayResponseDTO reconcileXray(Long syncLogId, NanopixReconciliationRequestDTO dto, Long userId) {
        String role = requireAuthorizedRole(userId);
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu đối chiếu không được để trống.");
        }
        if (dto.getProfileId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn hồ sơ bệnh nhân cần liên kết.");
        }
        if (dto.getVisitId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn ca khám tương ứng của bệnh nhân.");
        }

        SystemAuditLog syncLog = auditLogRepository.findById(syncLogId)
                .filter(e -> ENTITY_TABLE_NANOPIX.equals(e.getEntityTable()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi phim X-quang ID: " + syncLogId));
        NanopixSyncMetaVO meta = parseMeta(syncLog);

        PatientProfile patient = patientProfileRepository.findById(dto.getProfileId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân ID: " + dto.getProfileId()));

        Visit visit = visitRepository.findById(dto.getVisitId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy ca khám ID: " + dto.getVisitId()));

        // Kiểm tra tính toàn vẹn nghiệp vụ: Lượt khám phải thuộc đúng bệnh nhân được chọn và chưa bị khóa/hủy
        if (visit.getPatientProfile() == null || !visit.getPatientProfile().getProfileId().equals(patient.getProfileId())) {
            throw new IllegalArgumentException("Lượt khám mã " + visit.getVisitCode() + " không thuộc về bệnh nhân " + patient.getFullName());
        }
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Lượt khám đã hoàn tất/chờ thanh toán/hủy hoặc EMR đã khóa. Không thể đối chiếu phim X-quang");

        // Kiểm tra giới hạn cơ sở: Bác sĩ / Lễ tân chỉ được liên kết phim & ca khám thuộc cơ sở mình đang làm việc
        if (!"ADMIN".equals(role)) {
            List<Long> allowedIds = resolveUserAccessibleBranchIds(userId);
            if (allowedIds.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Tài khoản của bạn chưa được phân công cơ sở làm việc.");
            }
            Long existingLogBranchId = resolveSyncLogBranchId(syncLog, meta);
            if (existingLogBranchId != null && !allowedIds.contains(existingLogBranchId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bạn không có quyền đối chiếu phim X-quang thuộc cơ sở khác.");
            }
            if (visit.getBranch() != null && visit.getBranch().getBranchId() != null
                    && !allowedIds.contains(visit.getBranch().getBranchId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bạn không có quyền thao tác trên ca khám thuộc cơ sở khác (" + visit.getBranch().getBranchName() + ").");
            }
        }

        ParaclinicalOrderItem previousItem = meta.getMatchedItemId() != null
                ? paraclinicalOrderItemRepository.findById(meta.getMatchedItemId()).orElse(null)
                : null;

        StaffProfile staff = null;
        if (userId != null) {
            staff = staffProfileRepository.findByUser_UserId(userId).orElse(null);
        }

        // Cập nhật thông tin liên kết
        meta.setMatchedProfileId(patient.getProfileId());
        meta.setMatchedUserId(patient.getUser() != null ? patient.getUser().getUserId() : null);
        meta.setMatchedVisitId(visit.getVisitId());
        syncLog.setEntityId(patient.getProfileId());
        if (visit.getBranch() != null) {
            syncLog.setBranch(visit.getBranch());
            meta.setBranchId(visit.getBranch().getBranchId());
        }
        meta.setToothNumbers(StringUtils.hasText(dto.getToothNumbers()) ? dto.getToothNumbers().trim() : meta.getToothNumbers());
        if (StringUtils.hasText(dto.getNotes())) {
            meta.setNotes(dto.getNotes().trim());
        }
        meta.setIsManualLinked(true);
        meta.setLinkedByStaffId(staff != null ? staff.getStaffId() : null);
        meta.setLinkedByStaffName(staff != null ? staff.getFullName() : null);
        meta.setLinkedAt(LocalDateTime.now());
        meta.setSyncStatus(NanopixSyncStatus.MATCHED);
        meta.setErrorMessage(null);
        syncLog.setAction(NanopixSyncStatus.MATCHED.name());

        // Xác định chỉ định cận lâm sàng X-quang cần gắn
        ParaclinicalOrderItem orderItem = null;
        if (dto.getOrderItemId() != null && dto.getOrderItemId() > 0) {
            orderItem = paraclinicalOrderItemRepository.findById(dto.getOrderItemId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chỉ định CLS ID: " + dto.getOrderItemId()));

            if (orderItem.getOrder() == null || orderItem.getOrder().getVisit() == null
                    || !orderItem.getOrder().getVisit().getVisitId().equals(visit.getVisitId())) {
                throw new IllegalArgumentException("Chỉ định cận lâm sàng không thuộc lượt khám đã chọn.");
            }
        } else {
            List<ParaclinicalOrderItem> visitItems = paraclinicalOrderItemRepository
                    .findByOrder_Visit_VisitIdOrderByOrder_OrderIdDescOrderItemIdDesc(visit.getVisitId());
            if (visitItems != null) {
                List<ParaclinicalOrderItem> waitingItems = visitItems.stream()
                        .filter(i -> i.getStatus() == ParaclinicalOrderItemStatus.WAITING || i.getStatus() == ParaclinicalOrderItemStatus.IN_PROGRESS)
                        .toList();
                if (waitingItems.size() == 1) {
                    orderItem = waitingItems.get(0);
                }
            }
        }

        if (previousItem != null && (orderItem == null || !Objects.equals(previousItem.getOrderItemId(), orderItem.getOrderItemId()))) {
            unlinkPreviousOrderItem(previousItem, meta);
        }

        if (orderItem != null) {
            meta.setMatchedItemId(orderItem.getOrderItemId());
            orderItem.setStatus(ParaclinicalOrderItemStatus.COMPLETED);
            orderItem.setPerformedAt(LocalDateTime.now());
            if (!StringUtils.hasText(orderItem.getExternalRefId()) && orderItem.getOrderItemId() != null) {
                orderItem.setExternalRefId("XQ" + orderItem.getOrderItemId());
            }
            if (!StringUtils.hasText(orderItem.getResultSummary())) {
                orderItem.setResultSummary("Đã đối chiếu ảnh X-quang NanoPix (" + meta.getExternalStudyUid() + ")");
            }
            paraclinicalOrderItemRepository.save(orderItem);

            ParaclinicalOrder parentOrder = orderItem.getOrder();
            if (parentOrder != null) {
                List<ParaclinicalOrderItem> allItems = paraclinicalOrderItemRepository.findByOrder_OrderId(parentOrder.getOrderId());
                if (allItems != null && !allItems.isEmpty()) {
                    List<ParaclinicalOrderItem> activeItems = allItems.stream()
                            .filter(i -> i.getStatus() != ParaclinicalOrderItemStatus.CANCELLED)
                            .toList();
                    boolean allCompleted = !activeItems.isEmpty()
                            && activeItems.stream().allMatch(i -> i.getStatus() == ParaclinicalOrderItemStatus.COMPLETED);
                    if (allCompleted) {
                        parentOrder.setStatus(ParaclinicalOrderStatus.COMPLETED);
                        parentOrder.setCompletedAt(LocalDateTime.now());
                        if (visit.getStatus() == VisitStatus.WAITING_PARACLINICAL) {
                            visit.setStatus(VisitStatus.WAITING_RESULT);
                            visitRepository.save(visit);
                            if (clinicQueueCoordinatorService != null) {
                                clinicQueueCoordinatorService.promoteReturningParaclinicalPatient(
                                        visit.getVisitId(), parentOrder.getDoctor());
                            }
                        }
                        if (doctorNotificationService != null) {
                            StaffProfile targetDoc = visit.getPrimaryDoctor() != null
                                    ? visit.getPrimaryDoctor()
                                    : parentOrder.getDoctor();
                            if (targetDoc != null && targetDoc.getUser() != null && targetDoc.getUser().getUserId() != null) {
                                String patientNm = visit.getPatientProfile() != null ? visit.getPatientProfile().getFullName() : "Bệnh nhân";
                                String svcNm = orderItem.getService() != null ? orderItem.getService().getServiceName() : "Chụp X-Quang";
                                doctorNotificationService.notifyDoctor(
                                        targetDoc.getUser().getUserId(),
                                        visit.getBranch() != null ? visit.getBranch().getBranchId() : null,
                                        com.cvdcms.entity.enums.NotificationType.LAB_RESULT,
                                        "Đã có phim X-Quang: " + patientNm,
                                        svcNm + " (" + parentOrder.getOrderCode() + ") đã có kết quả, sẵn sàng đọc phim.",
                                        "HIGH",
                                        "/doctor/daily-visits"
                                );
                            }
                        }
                    } else if (parentOrder.getStatus() == ParaclinicalOrderStatus.ORDERED) {
                        parentOrder.setStatus(ParaclinicalOrderStatus.IN_PROGRESS);
                    }
                }
            }

            String expectedFileName = "XRAY_" + meta.getExternalStudyUid() + ".jpg";
            String captionText = "Ảnh X-quang NanoPix1 đối chiếu thủ công (Răng: " +
                    (meta.getToothNumbers() != null ? meta.getToothNumbers() : "Không rõ") + ")";
            List<MedicalAttachment> existingAttachments = orderItem.getOrderItemId() != null
                    ? attachmentRepository.findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(
                            AttachmentOwnerType.PARACLINICAL, orderItem.getOrderItemId())
                    : List.of();
            MedicalAttachment matchingAttachment = existingAttachments == null ? null : existingAttachments.stream()
                    .filter(att -> (meta.getImageUrl() != null && meta.getImageUrl().equals(att.getFileUrl()))
                            || expectedFileName.equals(att.getFileName()))
                    .findFirst()
                    .orElse(null);

            if (matchingAttachment != null) {
                matchingAttachment.getOrCreateMeta().setCaption(captionText);
                attachmentRepository.save(matchingAttachment);
            } else {
                MedicalAttachment attachment = new MedicalAttachment();
                attachment.setPatientProfile(patient);
                attachment.setVisit(visit);
                attachment.setOwnerType(AttachmentOwnerType.PARACLINICAL);
                attachment.setOwnerId(orderItem.getOrderItemId() != null ? orderItem.getOrderItemId() : 0L);
                attachment.setToothNumbers(meta.getToothNumbers());
                attachment.setFileName(expectedFileName);
                attachment.setFileUrl(meta.getImageUrl());
                attachment.setFileMeta(MedicalAttachmentMetaVO.builder()
                        .performedServiceId(orderItem.getOrderItemId())
                        .fileType(ParaclinicalFileType.IMAGE.name())
                        .caption(captionText)
                        .capturedAt(meta.getCapturedAt())
                        .build());
                attachmentRepository.save(attachment);
            }
        } else {
            meta.setMatchedItemId(null);
        }

        syncLog.setMetadataJson(AuditService.serialize(meta));
        SystemAuditLog saved = auditLogRepository.save(syncLog);
        log.info("X-ray manual reconciliation completed for UID: {}, Profile: {}, Visit: {}, by User: {}",
                meta.getExternalStudyUid(), patient.getProfileId(), visit.getVisitId(), userId);

        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public NanopixSyncStatsDTO getSyncStatistics(Long userId) {
        requireAuthorizedRole(userId);
        return nanoPixIntegrationService.checkAdapterHealth();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getReconciliationLookups(Long profileId) {
        if (profileId == null) {
            return Map.of("visits", Collections.emptyList(), "orderItems", Collections.emptyList());
        }

        List<Visit> visits = visitRepository.findByPatientProfile_ProfileIdOrderByCheckInAtDesc(profileId);
        List<Map<String, Object>> visitList = visits.stream().map(v -> {
            Map<String, Object> m = new HashMap<>();
            m.put("visitId", v.getVisitId());
            m.put("visitCode", v.getVisitCode());
            m.put("checkInAt", v.getCheckInAt() != null ? v.getCheckInAt().format(DATE_TIME_FORMATTER) : "Chưa có ngày");
            m.put("status", v.getStatus() != null ? v.getStatus().name() : "");
            m.put("branchId", v.getBranch() != null ? v.getBranch().getBranchId() : null);
            m.put("branchName", v.getBranch() != null ? v.getBranch().getBranchName() : "");
            return m;
        }).collect(Collectors.toList());

        List<ParaclinicalOrderItem> items = new ArrayList<>();
        for (Visit v : visits) {
            List<ParaclinicalOrderItem> visitItems = paraclinicalOrderItemRepository
                    .findByOrder_Visit_VisitIdOrderByOrder_OrderIdDescOrderItemIdDesc(v.getVisitId());
            if (visitItems != null) {
                items.addAll(visitItems);
            }
        }

        List<Map<String, Object>> itemList = items.stream().map(item -> {
            Map<String, Object> m = new HashMap<>();
            Visit itemVisit = item.getOrder() != null ? item.getOrder().getVisit() : null;
            m.put("orderItemId", item.getOrderItemId());
            m.put("visitId", itemVisit != null ? itemVisit.getVisitId() : null);
            m.put("branchId", itemVisit != null && itemVisit.getBranch() != null ? itemVisit.getBranch().getBranchId() : null);
            m.put("externalRefId", item.getExternalRefId() != null ? item.getExternalRefId() : ("XQ" + item.getOrderItemId()));
            m.put("toothNumbers", item.getToothNumbers());
            m.put("serviceName", item.getService() != null ? item.getService().getServiceName() : "Chụp X-quang");
            m.put("status", item.getStatus() != null ? item.getStatus().name() : "");
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("visits", visitList);
        result.put("orderItems", itemList);
        return result;
    }

    @Override
    @Transactional
    public NanopixXrayResponseDTO ingestXray(NanopixSyncRequestDTO request, MultipartFile file, Long userId) throws IOException {
        if (userId != null) {
            requireAuthorizedRole(userId);
        }
        StaffProfile staff = null;
        if (userId != null) {
            staff = staffProfileRepository.findByUser_UserId(userId).orElse(null);
        }
        Long staffId = staff != null ? staff.getStaffId() : null;

        SystemAuditLog saved = nanoPixIntegrationService.ingestXray(request, file, staffId);
        return toResponseDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAccessibleBranches(Long userId) {
        String role = requireAuthorizedRole(userId);
        List<Branch> allBranches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();

        List<BranchOptionDTO> options;
        if ("ADMIN".equals(role)) {
            options = allBranches.stream()
                    .map(b -> new BranchOptionDTO(b.getBranchId(), b.getBranchCode(), b.getBranchName()))
                    .toList();
        } else {
            List<Long> allowedIds = resolveUserAccessibleBranchIds(userId);
            options = allBranches.stream()
                    .filter(b -> allowedIds.contains(b.getBranchId()))
                    .map(b -> new BranchOptionDTO(b.getBranchId(), b.getBranchCode(), b.getBranchName()))
                    .toList();
        }

        Map<String, Object> res = new HashMap<>();
        res.put("role", role);
        res.put("isAdmin", "ADMIN".equals(role));
        res.put("branches", options);
        return res;
    }

    private NanopixSyncMetaVO parseMeta(SystemAuditLog entry) {
        if (entry == null) return new NanopixSyncMetaVO();
        NanopixSyncMetaVO meta = AuditService.deserialize(entry.getMetadataJson(), NanopixSyncMetaVO.class);
        return meta != null ? meta : new NanopixSyncMetaVO();
    }

    private boolean containsIgnoreCase(String value, String kwLower) {
        return value != null && value.toLowerCase().contains(kwLower);
    }

    private Long resolveSyncLogBranchId(SystemAuditLog syncLog, NanopixSyncMetaVO meta) {
        if (syncLog != null && syncLog.getBranch() != null && syncLog.getBranch().getBranchId() != null) {
            return syncLog.getBranch().getBranchId();
        }
        if (meta != null && meta.getBranchId() != null) {
            return meta.getBranchId();
        }
        if (meta != null && meta.getMatchedVisitId() != null) {
            return visitRepository.findById(meta.getMatchedVisitId())
                    .map(v -> v.getBranch() != null ? v.getBranch().getBranchId() : null)
                    .orElse(null);
        }
        return null;
    }

    private void unlinkPreviousOrderItem(ParaclinicalOrderItem previousItem, NanopixSyncMetaVO meta) {
        if (previousItem == null || meta == null) {
            return;
        }
        String expectedFileName = "XRAY_" + meta.getExternalStudyUid() + ".jpg";
        List<MedicalAttachment> currentAttachments = previousItem.getOrderItemId() != null
                ? attachmentRepository.findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(
                        AttachmentOwnerType.PARACLINICAL, previousItem.getOrderItemId())
                : List.of();
        List<MedicalAttachment> toRemove = new ArrayList<>();
        if (currentAttachments != null) {
            for (MedicalAttachment att : currentAttachments) {
                boolean matchesUrl = meta.getImageUrl() != null && meta.getImageUrl().equals(att.getFileUrl());
                boolean matchesName = expectedFileName.equals(att.getFileName());
                if (matchesUrl || matchesName) {
                    toRemove.add(att);
                }
            }
        }
        if (!toRemove.isEmpty()) {
            attachmentRepository.deleteAll(toRemove);
        }

        int remainingCount = currentAttachments != null ? currentAttachments.size() - toRemove.size() : 0;
        if (remainingCount <= 0 && previousItem.getStatus() == ParaclinicalOrderItemStatus.COMPLETED) {
            previousItem.setStatus(ParaclinicalOrderItemStatus.WAITING);
            previousItem.setPerformedAt(null);
            if (previousItem.getResultSummary() != null
                    && meta.getExternalStudyUid() != null
                    && previousItem.getResultSummary().contains(meta.getExternalStudyUid())) {
                previousItem.setResultSummary(null);
            }
            paraclinicalOrderItemRepository.save(previousItem);

            ParaclinicalOrder prevOrder = previousItem.getOrder();
            if (prevOrder != null) {
                List<ParaclinicalOrderItem> prevOrderItems = paraclinicalOrderItemRepository.findByOrder_OrderId(prevOrder.getOrderId());
                if (prevOrderItems != null && !prevOrderItems.isEmpty()) {
                    boolean anyCompletedOrInProgress = prevOrderItems.stream()
                            .anyMatch(i -> i.getStatus() == ParaclinicalOrderItemStatus.COMPLETED
                                    || i.getStatus() == ParaclinicalOrderItemStatus.IN_PROGRESS);
                    if (prevOrder.getStatus() == ParaclinicalOrderStatus.COMPLETED) {
                        prevOrder.setStatus(anyCompletedOrInProgress ? ParaclinicalOrderStatus.IN_PROGRESS : ParaclinicalOrderStatus.ORDERED);
                        prevOrder.setCompletedAt(null);
                    }
                }
                Visit prevVisit = prevOrder.getVisit();
                if (prevVisit != null && prevVisit.getStatus() == VisitStatus.WAITING_RESULT) {
                    prevVisit.setStatus(VisitStatus.WAITING_PARACLINICAL);
                    visitRepository.save(prevVisit);
                }
            }
        }
    }

    private List<Long> resolveUserAccessibleBranchIds(Long userId) {
        if (userId == null) return List.of();
        Set<Long> ids = new LinkedHashSet<>();
        staffProfileRepository.findByUserUserId(userId).ifPresent(sp -> ids.addAll(sp.getActiveBranchIds()));
        User user = userRepository.findById(userId).orElse(null);
        if (user != null && user.getBranch() != null && user.getBranch().getBranchId() != null) {
            ids.add(user.getBranch().getBranchId());
        }
        return new ArrayList<>(ids);
    }

    private Long resolveUserPrimaryBranchId(Long userId) {
        if (userId == null) return null;
        Optional<StaffProfile> spOpt = staffProfileRepository.findByUserUserId(userId);
        if (spOpt.isPresent()) {
            Set<Long> activeIds = spOpt.get().getActiveBranchIds();
            if (!activeIds.isEmpty()) {
                return activeIds.iterator().next();
            }
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user != null && user.getBranch() != null) {
            return user.getBranch().getBranchId();
        }
        return null;
    }

    private String requireAuthorizedRole(Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để thực hiện chức năng này.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tài khoản không tồn tại."));

        Set<String> roleNames = user.getRoles().stream()
                .map(r -> r.getRoleName() != null ? r.getRoleName().toUpperCase() : "")
                .collect(Collectors.toSet());

        if (roleNames.contains("ADMIN") || roleNames.contains("ROLE_ADMIN")) {
            return "ADMIN";
        }
        if (roleNames.contains("BAC_SI") || roleNames.contains("ROLE_BAC_SI")) {
            return "BAC_SI";
        }
        if (roleNames.contains("LE_TAN") || roleNames.contains("ROLE_LE_TAN")) {
            return "LE_TAN";
        }
        if (userRepository.hasActivePermission(userId, "CLINICAL_XRAY")) {
            return "STAFF";
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập chức năng Quản lý kết quả phim X-quang NanoPix (FT12).");
    }

    private NanopixXrayResponseDTO toResponseDTO(SystemAuditLog entity) {
        if (entity == null) return null;
        NanopixSyncMetaVO meta = parseMeta(entity);

        NanopixSyncStatus status = meta.getSyncStatus();
        if (status == null && entity.getAction() != null) {
            try {
                status = NanopixSyncStatus.valueOf(entity.getAction().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }
        if (status == null) {
            status = NanopixSyncStatus.UNMATCHED;
        }
        String statusLabel = switch (status) {
            case MATCHED -> "Đã khớp hồ sơ";
            case UNMATCHED -> "Chưa khớp hồ sơ";
            case ERROR -> "Lỗi kết nối / đồng bộ";
        };

        Long profileId = meta.getMatchedProfileId() != null ? meta.getMatchedProfileId()
                : (entity.getEntityId() != null && entity.getEntityId() > 0 ? entity.getEntityId() : null);
        PatientProfile p = profileId != null ? patientProfileRepository.findById(profileId).orElse(null) : null;
        Visit v = meta.getMatchedVisitId() != null ? visitRepository.findById(meta.getMatchedVisitId()).orElse(null) : null;
        ParaclinicalOrderItem item = meta.getMatchedItemId() != null
                ? paraclinicalOrderItemRepository.findById(meta.getMatchedItemId()).orElse(null) : null;

        Branch b = entity.getBranch();
        if (b == null && meta.getBranchId() != null) {
            b = branchRepository.findById(meta.getBranchId()).orElse(null);
        }
        if (b == null && v != null) {
            b = v.getBranch();
        }

        String linkedByName = meta.getLinkedByStaffName();
        if (linkedByName == null && meta.getLinkedByStaffId() != null) {
            linkedByName = staffProfileRepository.findById(meta.getLinkedByStaffId())
                    .map(StaffProfile::getFullName)
                    .orElse(null);
        }

        return NanopixXrayResponseDTO.builder()
                .syncLogId(entity.getLogId())
                .externalStudyUid(meta.getExternalStudyUid())
                .externalPatientId(meta.getExternalPatientId())
                .rawPatientName(meta.getRawPatientName())
                .imageUrl(meta.getImageUrl())
                .syncStatus(status.name())
                .syncStatusLabel(statusLabel)
                .profileId(p != null ? p.getProfileId() : profileId)
                .patientCode(p != null ? p.getPatientCode() : null)
                .patientName(p != null ? p.getFullName() : (meta.getRawPatientName() != null ? meta.getRawPatientName() : "Chưa xác định"))
                .patientPhone(p != null ? p.getPhoneNumber() : null)
                .patientDob(p != null && p.getDob() != null ? p.getDob().format(DATE_FORMATTER) : null)
                .visitId(v != null ? v.getVisitId() : meta.getMatchedVisitId())
                .visitCode(v != null ? v.getVisitCode() : null)
                .visitDate(v != null && v.getCheckInAt() != null ? v.getCheckInAt().format(DATE_TIME_FORMATTER) : null)
                .branchId(b != null ? b.getBranchId() : meta.getBranchId())
                .branchName(b != null ? b.getBranchName() : null)
                .orderItemId(item != null ? item.getOrderItemId() : meta.getMatchedItemId())
                .serviceName(item != null && item.getService() != null ? item.getService().getServiceName() : null)
                .toothNumbers(meta.getToothNumbers())
                .isManualLinked(Boolean.TRUE.equals(meta.getIsManualLinked()))
                .linkedByName(linkedByName)
                .linkedAt(meta.getLinkedAt() != null ? meta.getLinkedAt().format(DATE_TIME_FORMATTER) : null)
                .capturedAt(meta.getCapturedAt())
                .capturedAtFormatted(meta.getCapturedAt() != null ? meta.getCapturedAt().format(DATE_TIME_FORMATTER) : "")
                .syncTime(entity.getCreatedAt())
                .syncTimeFormatted(entity.getCreatedAt() != null ? entity.getCreatedAt().format(DATE_TIME_FORMATTER) : "")
                .deviceSerialNumber(meta.getDeviceSerial())
                .deviceModel(meta.getDeviceModel())
                .errorMessage(meta.getErrorMessage())
                .notes(meta.getNotes())
                .build();
    }
}
