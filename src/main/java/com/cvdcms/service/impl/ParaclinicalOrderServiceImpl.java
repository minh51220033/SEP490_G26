package com.cvdcms.service.impl;

import com.cvdcms.DTO.ParaclinicalBackfillReportDTO;
import com.cvdcms.DTO.ParaclinicalOrderCreateDTO;
import com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO;
import com.cvdcms.DTO.ServiceDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.PerformedExecutionResultVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.LabExternalMetaVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.ParaclinicalMetaVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowMetaVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.ParaclinicalOrderService;
import com.cvdcms.service.PerformedParaclinicalStore;
import com.cvdcms.service.PerformedWorkflowStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ParaclinicalOrderServiceImpl implements ParaclinicalOrderService {

    private final PerformedParaclinicalStore paraclinicalStore;
    private final VisitRepository visitRepository;
    private final ServiceRepository serviceRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final PerformedServiceRepository performedServiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ServiceCommissionService serviceCommissionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.ClinicalQueueTicketRepository clinicalQueueTicketRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PerformedWorkflowStore workflowStore;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.TreatmentPlanStore treatmentPlanStore;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private MedicalAttachmentRepository medicalAttachmentRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.DoctorNotificationService doctorNotificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.cvdcms.service.ClinicQueueCoordinatorService clinicQueueCoordinatorService;

    public void setServiceCommissionService(com.cvdcms.service.ServiceCommissionService serviceCommissionService) {
        this.serviceCommissionService = serviceCommissionService;
    }

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final java.util.concurrent.atomic.AtomicLong XRAY_REF_COUNTER =
            new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis() % 100000);

    @org.springframework.beans.factory.annotation.Autowired
    public ParaclinicalOrderServiceImpl(
            PerformedParaclinicalStore paraclinicalStore,
            VisitRepository visitRepository,
            ServiceRepository serviceRepository,
            StaffProfileRepository staffProfileRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false) PerformedServiceRepository performedServiceRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false) InvoiceItemRepository invoiceItemRepository
    ) {
        this.paraclinicalStore = paraclinicalStore;
        this.visitRepository = visitRepository;
        this.serviceRepository = serviceRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.performedServiceRepository = performedServiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
    }

    private String generateUniqueExternalRefId() {
        for (int attempt = 0; attempt < 10; attempt++) {
            long seq = Math.abs(XRAY_REF_COUNTER.incrementAndGet() % 900000) + 100000;
            String candidate = "XQ" + seq;
            if (paraclinicalStore.findByExternalRefIdIgnoreCase(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "XQ" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParaclinicalOrderItemResponseDTO> getOrdersByVisit(Long visitId) {
        if (visitId == null) {
            return Collections.emptyList();
        }
        List<PerformedService> currentItems = paraclinicalStore.findByVisitId(visitId);
        List<ParaclinicalOrderItemResponseDTO> result = new ArrayList<>();
        Set<Long> seenIds = new HashSet<>();
        for (PerformedService item : currentItems) {
            result.add(mapToDTO(item, visitId));
            if (item.getPerformedId() != null) {
                seenIds.add(item.getPerformedId());
            }
        }

        Visit visit = visitRepository.findById(visitId).orElse(null);
        Long profileId = visit != null && visit.getPatientProfile() != null ? visit.getPatientProfile().getProfileId() : null;
        if (profileId != null) {
            List<PerformedService> patientItems = paraclinicalStore.findByPatientId(profileId);
            for (PerformedService item : patientItems) {
                if (item.getPerformedId() != null && seenIds.contains(item.getPerformedId())) {
                    continue;
                }
                ParaclinicalMetaVO meta = metaOf(item);
                if (meta.getItemStatus() == ParaclinicalOrderItemStatus.CANCELLED) {
                    continue;
                }
                if (!isExternalLabItem(item)) {
                    continue;
                }
                seenIds.add(item.getPerformedId());
                result.add(mapToDTO(item, visitId));
            }
        }
        return result;
    }

    private ParaclinicalMetaVO metaOf(PerformedService item) {
        return item.executionAndResultOrCreate().paraclinicalOrCreate();
    }

    private boolean isExternalLabItem(PerformedService item) {
        if (item == null) {
            return false;
        }
        if (metaOf(item).getLabExternal() != null) {
            return true;
        }
        return item.getService() != null && item.getService().getServiceType() == ServiceType.LAB;
    }

    @Override
    @Transactional
    public ParaclinicalOrderItemResponseDTO createOrder(Long visitId, ParaclinicalOrderCreateDTO dto, Long currentDoctorId) {
        Visit visit = visitRepository.lockById(visitId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt khám ID: " + visitId));

        if (visit.getBranch() == null || visit.getPatientProfile() == null) {
            throw new IllegalStateException("Lượt khám ID " + visitId + " thiếu thông tin chi nhánh hoặc bệnh nhân.");
        }

        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Hồ sơ bệnh án đã hoàn tất và bị khóa bất biến. Không thể tạo thêm chỉ định cận lâm sàng");

        initDefaultParaclinicalServicesIfMissing();

        com.cvdcms.entity.Service service = null;
        if (dto.getServiceId() != null) {
            service = serviceRepository.findById(dto.getServiceId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ cận lâm sàng ID: " + dto.getServiceId()));
        }

        if (service == null && dto.getCustomServiceName() != null && !dto.getCustomServiceName().isBlank()) {
            String nameLower = dto.getCustomServiceName().toLowerCase().trim();
            List<com.cvdcms.entity.Service> matches = serviceRepository.findAll();
            for (com.cvdcms.entity.Service s : matches) {
                if (s.getServiceName() == null) continue;
                if (s.getServiceName().toLowerCase().contains(nameLower)
                        || nameLower.contains(s.getServiceName().toLowerCase())) {
                    service = s;
                    break;
                }
            }
        }

        if (service == null) {
            service = serviceRepository.findByServiceCode("CLS-XQ-CHOP")
                    .orElseGet(() -> serviceRepository.findAll().stream()
                            .filter(s -> Boolean.TRUE.equals(s.getIsParaclinical()))
                            .findFirst()
                            .orElseGet(() -> serviceRepository.findAll().stream().findFirst().orElseThrow(
                                    () -> new IllegalStateException("Không có dịch vụ nào trong hệ thống")
                            )));
        }

        StaffProfile doctor = visit.getPrimaryDoctor();
        if (doctor == null && currentDoctorId != null) {
            doctor = staffProfileRepository.findById(currentDoctorId).orElse(null);
        }
        if (doctor == null) {
            throw new IllegalStateException("Không xác định được bác sĩ chỉ định cho lượt khám ID: " + visitId);
        }

        // Tái sử dụng mã phiếu chỉ định của ca khám nếu đã có phiếu mở
        List<PerformedService> existingItems = paraclinicalStore.findByVisitId(visitId);
        String orderCode = existingItems.stream()
                .map(this::metaOf)
                .filter(m -> m.getOrderStatus() != ParaclinicalOrderStatus.CANCELLED && m.getOrderCode() != null && !m.getOrderCode().isBlank())
                .map(ParaclinicalMetaVO::getOrderCode)
                .findFirst()
                .orElse("CĐ" + (1000 + (System.currentTimeMillis() % 9000)));
        Long sharedOrderId = existingItems.stream()
                .map(this::metaOf)
                .filter(m -> m.getOrderStatus() != ParaclinicalOrderStatus.CANCELLED && m.getOrderId() != null)
                .map(ParaclinicalMetaVO::getOrderId)
                .findFirst()
                .orElse(null);

        boolean externalLab = Boolean.TRUE.equals(dto.getIsExternalLab())
                || (service.getServiceType() == ServiceType.LAB);

        PerformedService item = new PerformedService();
        item.setVisit(visit);
        item.setService(service);
        item.setDoctor(doctor);
        item.setToothNumbers((dto.getToothNumbers() != null && !dto.getToothNumbers().isBlank())
                ? dto.getToothNumbers().trim() : (externalLab ? "Mẫu máu" : "Toàn hàm"));
        item.setQuantity(BigDecimal.ONE);
        BigDecimal basePrice = service.getBasePrice() != null ? service.getBasePrice() : BigDecimal.ZERO;
        item.setUnitPrice(externalLab ? BigDecimal.ZERO : basePrice);
        item.setDiscountAmount(BigDecimal.ZERO);
        item.setFinalPrice(externalLab ? BigDecimal.ZERO : basePrice);
        item.setStatus(PerformedServiceStatus.IN_PROGRESS);
        item.setNanopixStudyUid(generateUniqueExternalRefId());

        PerformedExecutionResultVO vo = item.executionAndResultOrCreate();
        vo.setRecordType(PerformedExecutionResultVO.TYPE_PARACLINICAL);
        ParaclinicalMetaVO meta = vo.paraclinicalOrCreate();
        meta.setOrderId(sharedOrderId);
        meta.setOrderCode(orderCode);
        meta.setOrderStatus(ParaclinicalOrderStatus.ORDERED);
        meta.setOrderTime(LocalDateTime.now());
        meta.setItemStatus(ParaclinicalOrderItemStatus.WAITING);
        meta.setSyncedToBilling(false);

        if (dto.getNotes() != null && !dto.getNotes().isBlank()) {
            meta.setResultSummary(dto.getNotes().trim());
        }

        if (externalLab) {
            LabExternalMetaVO extOrder = new LabExternalMetaVO();
            extOrder.setLabOrderId(Math.abs(XRAY_REF_COUNTER.incrementAndGet()));
            extOrder.setLabPartnerName(dto.getLabPartnerName() != null && !dto.getLabPartnerName().isBlank()
                    ? dto.getLabPartnerName().trim()
                    : "Bệnh viện / Cơ sở xét nghiệm ngoài viện");
            String sampleCode = dto.getSampleCode() != null && !dto.getSampleCode().isBlank()
                    ? dto.getSampleCode().trim()
                    : "LAB-" + (10000 + Math.abs(XRAY_REF_COUNTER.incrementAndGet() % 89999));
            extOrder.setSampleCode(sampleCode);
            extOrder.setSampleType(dto.getSampleType() != null && !dto.getSampleType().isBlank()
                    ? dto.getSampleType().trim()
                    : "Mẫu máu xét nghiệm");
            extOrder.setSentAt(LocalDateTime.now());
            extOrder.setExpectedResultDate(parseExpectedDateSafe(dto.getExpectedResultDate()));
            extOrder.setLabStatus(LabExternalStatus.SENT);
            extOrder.setNotes(dto.getNotes() != null && !dto.getNotes().isBlank() ? dto.getNotes().trim() : null);
            meta.setLabExternal(extOrder);
        }

        PerformedService savedItem = paraclinicalStore.save(item);
        if (dto.getImageUrl() != null && !dto.getImageUrl().isBlank()) {
            String trimmedUrl = dto.getImageUrl().trim();
            boolean isPdf = trimmedUrl.toLowerCase(Locale.ROOT).endsWith(".pdf");
            saveParaclinicalAttachment(savedItem,
                    externalLab ? "Phiếu kết quả xét nghiệm ngoài" : "Phim chụp / Kết quả CLS",
                    trimmedUrl,
                    isPdf ? ParaclinicalFileType.PDF : ParaclinicalFileType.IMAGE,
                    service.getServiceName());
            ParaclinicalMetaVO savedMeta = metaOf(savedItem);
            savedMeta.setItemStatus(ParaclinicalOrderItemStatus.COMPLETED);
            savedMeta.setPerformedAt(LocalDateTime.now());
            if (savedMeta.getLabExternal() != null) {
                savedMeta.getLabExternal().setLabStatus(LabExternalStatus.RESULT_RECEIVED);
                savedMeta.getLabExternal().setReceivedResultAt(LocalDateTime.now());
                savedMeta.getLabExternal().setResultFileUrl(trimmedUrl);
            }
            savedItem = paraclinicalStore.save(savedItem);
        }

        if (!externalLab) {
            syncOrderItemToPerformedService(savedItem, false);
        }

        if (!externalLab) {
            if (metaOf(savedItem).getItemStatus() != ParaclinicalOrderItemStatus.COMPLETED) {
                if (visit.getStatus() == VisitStatus.IN_EXAM || visit.getStatus() == VisitStatus.WAITING) {
                    visit.setStatus(VisitStatus.WAITING_PARACLINICAL);
                    visitRepository.save(visit);
                }
            } else {
                checkAndUpdateVisitParaclinicalStatus(savedItem);
            }
        }

        log.info("Bác sĩ đã tạo chỉ định cận lâm sàng thành công: ItemId={}, ExternalRefId={}, Service={}, ExternalLab={}",
                savedItem.getPerformedId(), savedItem.getNanopixStudyUid(), service.getServiceName(), externalLab);

        return mapToDTO(savedItem, visitId);
    }

    @Override
    @Transactional
    public ParaclinicalOrderItemResponseDTO updateOrder(Long orderItemId, ParaclinicalOrderCreateDTO dto) {
        PerformedService item = paraclinicalStore.findByIdForUpdate(orderItemId)
                .or(() -> paraclinicalStore.findById(orderItemId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chỉ định ID: " + orderItemId));

        Visit visit = item.getVisit();
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Hồ sơ bệnh án đã hoàn tất và bị khóa bất biến");

        boolean hasActiveInvoice = item.getPerformedId() != null && invoiceItemRepository != null
                && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(item.getPerformedId());

        boolean serviceChanged = dto.getServiceId() != null
                && (item.getService() == null || !dto.getServiceId().equals(item.getService().getServiceId()));

        ParaclinicalOrderItemStatus requestedStatus = null;
        if (dto.getStatus() != null && !dto.getStatus().isBlank()) {
            requestedStatus = ParaclinicalOrderItemStatus.valueOf(dto.getStatus().trim().toUpperCase(Locale.ROOT));
        }

        if (hasActiveInvoice) {
            if (serviceChanged) {
                throw new IllegalStateException("Chỉ định cận lâm sàng đã được lập hóa đơn còn hiệu lực. Không thể thay đổi dịch vụ; vui lòng điều chỉnh hóa đơn theo nghiệp vụ.");
            }
            if (requestedStatus != null && requestedStatus != ParaclinicalOrderItemStatus.COMPLETED) {
                throw new IllegalStateException("Chỉ định cận lâm sàng đã được lập hóa đơn còn hiệu lực. Không thể hủy hoặc hoàn tác trạng thái hoàn thành.");
            }
        }

        if (dto.getServiceId() != null && serviceChanged) {
            com.cvdcms.entity.Service newService = serviceRepository.findById(dto.getServiceId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ ID: " + dto.getServiceId()));
            item.setService(newService);
        }

        if (dto.getToothNumbers() != null) {
            item.setToothNumbers(dto.getToothNumbers().isBlank() ? "Toàn hàm" : dto.getToothNumbers().trim());
        }

        ParaclinicalMetaVO meta = metaOf(item);
        String summary = dto.getResultSummary() != null ? dto.getResultSummary() : dto.getNotes();
        if (summary != null) {
            meta.setResultSummary(summary.trim());
        }

        if (requestedStatus != null) {
            meta.setItemStatus(requestedStatus);
            if (requestedStatus == ParaclinicalOrderItemStatus.COMPLETED && meta.getPerformedAt() == null) {
                meta.setPerformedAt(LocalDateTime.now());
            }
        }

        if (dto.getImageUrl() != null) {
            String trimmedUrl = dto.getImageUrl().trim();
            if (trimmedUrl.isEmpty()) {
                if (medicalAttachmentRepository != null && item.getPerformedId() != null) {
                    medicalAttachmentRepository.deleteByOwnerTypeAndOwnerId(AttachmentOwnerType.PARACLINICAL, item.getPerformedId());
                }
            } else {
                ParaclinicalFileType fileType = trimmedUrl.toLowerCase(Locale.ROOT).endsWith(".pdf")
                        ? ParaclinicalFileType.PDF
                        : ParaclinicalFileType.IMAGE;
                if (medicalAttachmentRepository != null && item.getPerformedId() != null) {
                    List<MedicalAttachment> existingAtts = medicalAttachmentRepository
                            .findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(AttachmentOwnerType.PARACLINICAL, item.getPerformedId());
                    if (existingAtts.isEmpty()) {
                        saveParaclinicalAttachment(item, "Phim chụp / Kết quả CLS", trimmedUrl, fileType,
                                item.getService() != null ? item.getService().getServiceName() : "Ảnh CLS");
                    } else {
                        MedicalAttachment first = existingAtts.get(0);
                        first.setFileUrl(trimmedUrl);
                        first.getOrCreateMeta().setFileType(fileType.name());
                        medicalAttachmentRepository.save(first);
                    }
                }
                if (requestedStatus == null) {
                    meta.setItemStatus(ParaclinicalOrderItemStatus.COMPLETED);
                    if (meta.getPerformedAt() == null) {
                        meta.setPerformedAt(LocalDateTime.now());
                    }
                }
            }
        }

        if (!isExternalLabItem(item)) {
            syncOrderItemToPerformedService(item, serviceChanged);
        }

        PerformedService savedItem = paraclinicalStore.save(item);
        if (!isExternalLabItem(savedItem)) {
            checkAndUpdateVisitParaclinicalStatus(savedItem);
        }
        return mapToDTO(savedItem);
    }

    @Override
    @Transactional
    public ParaclinicalOrderItemResponseDTO updateStatus(Long orderItemId, ParaclinicalOrderItemStatus newStatus, String resultSummary) {
        PerformedService item = paraclinicalStore.findByIdForUpdate(orderItemId)
                .or(() -> paraclinicalStore.findById(orderItemId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chỉ định ID: " + orderItemId));

        Visit visit = item.getVisit();
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Hồ sơ bệnh án đã hoàn tất và bị khóa bất biến");

        if (item.getPerformedId() != null
                && newStatus != ParaclinicalOrderItemStatus.COMPLETED
                && invoiceItemRepository != null
                && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(item.getPerformedId())) {
            throw new IllegalStateException("Chỉ định cận lâm sàng đã được lập hóa đơn còn hiệu lực. Không thể hủy hoặc chuyển trạng thái chưa hoàn thành.");
        }

        ParaclinicalMetaVO meta = metaOf(item);
        meta.setItemStatus(newStatus);
        if (newStatus == ParaclinicalOrderItemStatus.COMPLETED) {
            if (meta.getPerformedAt() == null) {
                meta.setPerformedAt(LocalDateTime.now());
            }
            if (resultSummary != null && !resultSummary.isBlank()) {
                meta.setResultSummary(resultSummary);
            }
        }

        if (!isExternalLabItem(item)) {
            syncOrderItemToPerformedService(item, false);
        }

        PerformedService savedItem = paraclinicalStore.save(item);
        if (!isExternalLabItem(savedItem)) {
            checkAndUpdateVisitParaclinicalStatus(savedItem);
        }

        return mapToDTO(savedItem);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isExternalOrCrossVisitUpload(Long orderItemId, Long activeVisitId) {
        if (orderItemId == null) return false;
        PerformedService item = paraclinicalStore.findById(orderItemId).orElse(null);
        if (item == null) return false;
        if (isExternalLabItem(item)) return true;
        Visit originVisit = item.getVisit();
        return activeVisitId != null && originVisit != null && !Objects.equals(activeVisitId, originVisit.getVisitId());
    }

    @Override
    @Transactional
    public ParaclinicalOrderItemResponseDTO recordExternalLabResult(
            Long orderItemId,
            Long activeVisitId,
            String labPartnerName,
            String resultSummary,
            String fileUrl,
            String fileName,
            boolean isPdf) {
        PerformedService item = paraclinicalStore.findByIdForUpdate(orderItemId)
                .or(() -> paraclinicalStore.findById(orderItemId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chỉ định ID: " + orderItemId));

        ParaclinicalMetaVO meta = metaOf(item);
        if (meta.getItemStatus() == ParaclinicalOrderItemStatus.CANCELLED) {
            throw new IllegalStateException("Chỉ định cận lâm sàng đã bị hủy, không thể ghi nhận kết quả.");
        }

        Visit originVisit = item.getVisit();
        Visit checkVisit = activeVisitId != null
                ? visitRepository.findById(activeVisitId).orElse(originVisit)
                : originVisit;
        if (checkVisit == null) {
            throw new IllegalArgumentException("Không xác định được lượt khám đang mở để ghi nhận kết quả.");
        }
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                checkVisit,
                "Ca khám hiện tại đã khóa bệnh án. Không thể ghi nhận thêm kết quả.");

        if (originVisit != null && originVisit.getPatientProfile() != null
                && checkVisit.getPatientProfile() != null
                && !Objects.equals(originVisit.getPatientProfile().getProfileId(), checkVisit.getPatientProfile().getProfileId())) {
            throw new IllegalStateException("Phiếu chỉ định không thuộc về cùng bệnh nhân của ca khám hiện tại.");
        }

        LocalDateTime now = LocalDateTime.now();
        LabExternalMetaVO extOrder = meta.getLabExternal();
        if (extOrder == null) {
            extOrder = new LabExternalMetaVO();
            extOrder.setLabOrderId(item.getPerformedId());
            extOrder.setSampleCode("LAB-" + (item.getPerformedId() != null ? item.getPerformedId() : System.currentTimeMillis() % 10000));
            extOrder.setSampleType("Mẫu máu xét nghiệm");
            extOrder.setSentAt(meta.getOrderTime() != null ? meta.getOrderTime() : now);
            extOrder.setLabPartnerName("Bệnh viện / Cơ sở xét nghiệm ngoài viện");
        }
        if (labPartnerName != null && !labPartnerName.isBlank()) {
            extOrder.setLabPartnerName(labPartnerName.trim());
        }
        if (fileUrl != null && !fileUrl.isBlank()) {
            extOrder.setResultFileUrl(fileUrl.trim());
            saveParaclinicalAttachment(item,
                    fileName != null && !fileName.isBlank() ? fileName.trim() : "Kết quả xét nghiệm ngoài viện",
                    fileUrl.trim(),
                    isPdf ? ParaclinicalFileType.PDF : ParaclinicalFileType.IMAGE,
                    extOrder.getLabPartnerName());
        }
        if (resultSummary != null && !resultSummary.isBlank()) {
            meta.setResultSummary(resultSummary.trim());
            extOrder.setNotes(resultSummary.trim().length() > 250 ? resultSummary.trim().substring(0, 250) : resultSummary.trim());
        } else if (meta.getResultSummary() == null || meta.getResultSummary().isBlank()) {
            meta.setResultSummary("Đã nhận kết quả xét nghiệm máu ngoài viện");
        }
        extOrder.setLabStatus(LabExternalStatus.RESULT_RECEIVED);
        extOrder.setReceivedResultAt(now);
        meta.setLabExternal(extOrder);

        meta.setItemStatus(ParaclinicalOrderItemStatus.COMPLETED);
        meta.setPerformedAt(now);
        syncOrderItemToPerformedService(item, false);
        PerformedService saved = paraclinicalStore.save(item);
        if (doctorNotificationService != null) {
            StaffProfile targetDoc = checkVisit.getPrimaryDoctor() != null
                    ? checkVisit.getPrimaryDoctor()
                    : saved.getDoctor();
            if (targetDoc != null && targetDoc.getUser() != null && targetDoc.getUser().getUserId() != null) {
                String patientNm = checkVisit.getPatientProfile() != null ? checkVisit.getPatientProfile().getFullName() : "Bệnh nhân";
                String svcNm = saved.getService() != null ? saved.getService().getServiceName() : "Xét nghiệm ngoài viện";
                doctorNotificationService.notifyDoctor(
                        targetDoc.getUser().getUserId(),
                        checkVisit.getBranch() != null ? checkVisit.getBranch().getBranchId() : null,
                        com.cvdcms.entity.enums.NotificationType.LAB_RESULT,
                        "Có KQ xét nghiệm ngoài viện: " + patientNm,
                        svcNm + " (" + extOrder.getLabPartnerName() + ") đã cập nhật kết quả.",
                        "HIGH",
                        "/records"
                );
            }
        }
        return mapToDTO(saved, checkVisit.getVisitId());
    }

    private LocalDateTime parseExpectedDateSafe(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String t = raw.trim();
        try {
            if (t.length() == 10) return java.time.LocalDate.parse(t).atTime(17, 0);
            return LocalDateTime.parse(t);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void checkAndUpdateVisitParaclinicalStatus(PerformedService changedItem) {
        if (changedItem == null || changedItem.getVisit() == null) return;
        Visit v = changedItem.getVisit();
        List<PerformedService> allItems = paraclinicalStore.findByVisitId(v.getVisitId()).stream()
                .filter(i -> !isExternalLabItem(i))
                .toList();
        if (allItems.isEmpty()) return;

        List<PerformedService> activeItems = allItems.stream()
                .filter(i -> metaOf(i).getItemStatus() != ParaclinicalOrderItemStatus.CANCELLED)
                .toList();
        boolean allCompleted = !activeItems.isEmpty()
                && activeItems.stream().allMatch(i -> metaOf(i).getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED);
        boolean allCancelled = activeItems.isEmpty();

        if (allCompleted) {
            ParaclinicalMetaVO m = metaOf(changedItem);
            m.setOrderStatus(ParaclinicalOrderStatus.COMPLETED);
            m.setOrderCompletedAt(LocalDateTime.now());
            paraclinicalStore.save(changedItem);
        } else if (allCancelled) {
            ParaclinicalMetaVO m = metaOf(changedItem);
            m.setOrderStatus(ParaclinicalOrderStatus.CANCELLED);
            m.setOrderCompletedAt(null);
            paraclinicalStore.save(changedItem);
        }

        if ((allCompleted || allCancelled) && v.getStatus() == VisitStatus.WAITING_PARACLINICAL) {
            boolean hasInServiceTicket = clinicalQueueTicketRepository != null
                    && clinicalQueueTicketRepository.findByVisitIdAndTypeOrderByDesc(
                                    v.getVisitId(), com.cvdcms.entity.enums.QueueType.EXAM)
                            .stream()
                            .anyMatch(t -> t.getStatus() == com.cvdcms.entity.enums.QueueStatus.IN_SERVICE);
            if (allCompleted) {
                v.setStatus(hasInServiceTicket ? VisitStatus.IN_EXAM : VisitStatus.WAITING_RESULT);
            } else {
                v.setStatus(hasInServiceTicket ? VisitStatus.IN_EXAM : VisitStatus.WAITING);
            }
            visitRepository.save(v);
            if (allCompleted && !hasInServiceTicket && clinicQueueCoordinatorService != null) {
                clinicQueueCoordinatorService.promoteReturningParaclinicalPatient(
                        v.getVisitId(), changedItem.getDoctor());
            }
        }
    }

    @Override
    @Transactional
    public void deleteOrder(Long orderItemId) {
        PerformedService item = paraclinicalStore.findByIdForUpdate(orderItemId)
                .or(() -> paraclinicalStore.findById(orderItemId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chỉ định ID: " + orderItemId));

        Visit visit = item.getVisit();
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Hồ sơ bệnh án đã hoàn tất và bị khóa bất biến. Không thể xóa chỉ định");

        ParaclinicalMetaVO meta = metaOf(item);
        boolean hasAnyInvoiceHistory = item.getPerformedId() != null && invoiceItemRepository != null
                && invoiceItemRepository.existsByPerformedService_PerformedId(item.getPerformedId());
        boolean hasCommissionHistory = item.getPerformedId() != null && serviceCommissionService != null
                && serviceCommissionService.hasCommissionsForPerformedService(item.getPerformedId());
        boolean hasExternalRef = item.getNanopixStudyUid() != null && !item.getNanopixStudyUid().isBlank();
        boolean hasResultOrMedia = (meta.getResultSummary() != null && !meta.getResultSummary().isBlank())
                || (meta.getResultsJson() != null && !meta.getResultsJson().isBlank())
                || meta.getPerformedAt() != null
                || (medicalAttachmentRepository != null && item.getPerformedId() != null
                        && !medicalAttachmentRepository.findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(
                                AttachmentOwnerType.PARACLINICAL, item.getPerformedId()).isEmpty())
                || meta.getLabExternal() != null
                || meta.getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED
                || meta.getItemStatus() == ParaclinicalOrderItemStatus.IN_PROGRESS;

        if (item.getPerformedId() != null) {
            boolean isBilled = invoiceItemRepository != null
                    && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(item.getPerformedId());
            if (isBilled) {
                throw new IllegalStateException("Không thể xóa chỉ định cận lâm sàng đã được Kế toán xuất hóa đơn còn hiệu lực.");
            }
            if (serviceCommissionService != null) {
                serviceCommissionService.cancelPendingCommissionsForPerformedService(item.getPerformedId());
            }
        }

        if (hasAnyInvoiceHistory || hasCommissionHistory || hasExternalRef || hasResultOrMedia) {
            item.setStatus(PerformedServiceStatus.CANCELLED);
            meta.setItemStatus(ParaclinicalOrderItemStatus.CANCELLED);
            meta.setSyncedToBilling(false);
            paraclinicalStore.save(item);
            checkAndUpdateVisitParaclinicalStatus(item);
            log.info("Đã hủy mềm chỉ định cận lâm sàng có lịch sử liên kết ID: {}, ExternalRefId={}", orderItemId, item.getNanopixStudyUid());
            return;
        }

        paraclinicalStore.delete(item);
        checkAndUpdateVisitParaclinicalStatus(item);
        log.info("Đã xóa chỉ định cận lâm sàng nháp ID: {}", orderItemId);
    }

    private void syncOrderItemToPerformedService(PerformedService item, boolean serviceChanged) {
        if (performedServiceRepository == null || item == null || item.getService() == null || item.getVisit() == null) {
            return;
        }
        Visit visit = item.getVisit();
        ParaclinicalMetaVO meta = metaOf(item);

        if (meta.getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED) {
            String notes = "Chỉ định cận lâm sàng [" + (meta.getOrderCode() != null ? meta.getOrderCode() : "") + "]: "
                    + item.getService().getServiceName()
                    + (meta.getResultSummary() != null && !meta.getResultSummary().isBlank() ? " - " + meta.getResultSummary() : "");
            String teeth = item.getToothNumbers() != null && !item.getToothNumbers().isBlank() ? item.getToothNumbers() : "Toàn hàm";

            boolean wasSynced = Boolean.TRUE.equals(meta.getSyncedToBilling());
            boolean wasCancelled = item.getStatus() == PerformedServiceStatus.CANCELLED;

            if (!wasSynced) {
                PatientProfile patient = visit.getPatientProfile();
                Branch branch = visit.getBranch();
                StaffProfile doctor = item.getDoctor() != null ? item.getDoctor() : visit.getPrimaryDoctor();
                if (patient == null || branch == null || doctor == null) {
                    throw new IllegalStateException("Không thể đồng bộ dịch vụ thực hiện cho chỉ định CLS ID "
                            + item.getPerformedId() + " do thiếu thông tin bệnh nhân, chi nhánh hoặc bác sĩ.");
                }

                TreatmentPlanItem matchedPlanItem = resolveActivePlanItemForOrder(visit, item.getService().getServiceId());
                BigDecimal price = item.getService().getBasePrice() != null ? item.getService().getBasePrice() : BigDecimal.ZERO;
                if (matchedPlanItem != null) {
                    TreatmentPlan parentPlan = matchedPlanItem.getPlan() != null
                            ? matchedPlanItem.getPlan()
                            : (matchedPlanItem.getStage() != null ? matchedPlanItem.getStage().getPlan() : null);
                    boolean isInstallment = parentPlan != null && Boolean.TRUE.equals(parentPlan.getIsInstallment());
                    if (isInstallment) {
                        price = BigDecimal.ZERO;
                    } else if (matchedPlanItem.getEstimatedPrice() != null) {
                        price = matchedPlanItem.getEstimatedPrice();
                    }
                }

                item.setPlanItem(matchedPlanItem);
                item.setDoctor(doctor);
                item.setToothNumbers(teeth);
                item.setQuantity(BigDecimal.ONE);
                item.setUnitPrice(price);
                item.setDiscountAmount(BigDecimal.ZERO);
                item.setFinalPrice(price);
                item.setCompletedAt(meta.getPerformedAt() != null ? meta.getPerformedAt() : LocalDateTime.now());
                item.setStatus(PerformedServiceStatus.COMPLETED);
                item.setClinicalNotes(notes);
                meta.setSyncedToBilling(true);

                PerformedService savedPs = paraclinicalStore.save(item);
                if (serviceCommissionService != null) {
                    serviceCommissionService.calculateCommissionsForPerformedService(savedPs);
                }
            } else {
                item.setToothNumbers(teeth);
                item.setClinicalNotes(notes);
                if (wasCancelled || item.getStatus() != PerformedServiceStatus.COMPLETED) {
                    item.setStatus(PerformedServiceStatus.COMPLETED);
                }
                if (serviceChanged) {
                    BigDecimal newPrice = item.getService().getBasePrice() != null ? item.getService().getBasePrice() : BigDecimal.ZERO;
                    item.setUnitPrice(newPrice);
                    item.setDiscountAmount(BigDecimal.ZERO);
                    item.setFinalPrice(newPrice);
                }
                PerformedService savedPs = paraclinicalStore.save(item);
                if (serviceCommissionService != null) {
                    if (serviceChanged) {
                        serviceCommissionService.recalculateCommissionsForPerformedService(savedPs);
                    } else if (wasCancelled) {
                        serviceCommissionService.calculateCommissionsForPerformedService(savedPs);
                    }
                }
            }
        } else {
            if (Boolean.TRUE.equals(meta.getSyncedToBilling()) || item.getStatus() == PerformedServiceStatus.COMPLETED) {
                boolean isBilled = item.getPerformedId() != null && invoiceItemRepository != null
                        && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(item.getPerformedId());
                if (isBilled) {
                    throw new IllegalStateException("Chỉ định cận lâm sàng đã được lập hóa đơn còn hiệu lực, không thể hủy dịch vụ thực hiện.");
                }
                if (serviceCommissionService != null && item.getPerformedId() != null) {
                    serviceCommissionService.cancelPendingCommissionsForPerformedService(item.getPerformedId());
                }
                item.setStatus(meta.getItemStatus() == ParaclinicalOrderItemStatus.CANCELLED
                        ? PerformedServiceStatus.CANCELLED
                        : PerformedServiceStatus.IN_PROGRESS);
                meta.setSyncedToBilling(false);
                paraclinicalStore.save(item);
            }
        }
    }

    @Override
    @Transactional
    public void syncParaclinicalOrdersToPerformedServices(Long visitId) {
        if (visitId == null) return;
        List<PerformedService> items = paraclinicalStore.findByVisitId(visitId);
        for (PerformedService candidate : items) {
            if (candidate.getPerformedId() == null) continue;
            PerformedService item = paraclinicalStore.findByIdForUpdate(candidate.getPerformedId()).orElse(candidate);
            ParaclinicalMetaVO meta = metaOf(item);
            if (meta.getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED
                    && (!Boolean.TRUE.equals(meta.getSyncedToBilling()) || item.getStatus() != PerformedServiceStatus.COMPLETED)) {
                syncOrderItemToPerformedService(item, false);
            }
        }
    }

    @Override
    @Transactional
    public ParaclinicalBackfillReportDTO reconcileCompletedOrdersMissingPerformedService(boolean dryRun) {
        ParaclinicalBackfillReportDTO report = new ParaclinicalBackfillReportDTO();
        report.setDryRun(dryRun);
        if (performedServiceRepository == null) return report;

        List<Long> candidateIds = paraclinicalStore.findCompletedIdsMissingBillingSync();
        if (candidateIds == null || candidateIds.isEmpty()) return report;
        report.setTotalCandidates(candidateIds.size());

        for (Long orderItemId : candidateIds) {
            PerformedService item = paraclinicalStore.findByIdForUpdate(orderItemId).orElse(null);
            if (item == null
                    || metaOf(item).getItemStatus() != ParaclinicalOrderItemStatus.COMPLETED
                    || (Boolean.TRUE.equals(metaOf(item).getSyncedToBilling()) && item.getStatus() == PerformedServiceStatus.COMPLETED)
                    || isExternalLabItem(item)) {
                report.setSkippedCount(report.getSkippedCount() + 1);
                continue;
            }
            Visit visit = item.getVisit();
            PatientProfile patient = visit != null ? visit.getPatientProfile() : null;
            Branch branch = visit != null ? visit.getBranch() : null;
            StaffProfile doctor = item.getDoctor() != null ? item.getDoctor() : (visit != null ? visit.getPrimaryDoctor() : null);
            com.cvdcms.entity.Service service = item.getService();

            if (visit == null || patient == null || branch == null || doctor == null || service == null) {
                report.setErrorCount(report.getErrorCount() + 1);
                report.getErrors().add("OrderItem ID " + orderItemId
                        + " thiếu liên kết bắt buộc (visit/patient/branch/doctor/service).");
                continue;
            }

            if (dryRun) {
                report.setProcessedCount(report.getProcessedCount() + 1);
                report.getAffectedOrderItemIds().add(orderItemId);
            } else {
                syncOrderItemToPerformedService(item, false);
                report.setProcessedCount(report.getProcessedCount() + 1);
                report.getAffectedOrderItemIds().add(orderItemId);
                report.getCreatedPerformedIds().add(item.getPerformedId());
            }
        }

        return report;
    }

    @Override
    @Transactional
    public List<ServiceDTO> getParaclinicalServices() {
        initDefaultParaclinicalServicesIfMissing();
        List<com.cvdcms.entity.Service> list = serviceRepository
                .findByIsParaclinicalTrueAndStatus(ServiceStatus.ACTIVE);
        if (list.isEmpty()) {
            list = serviceRepository.findByServiceTypeInAndStatus(
                    List.of(ServiceType.XRAY, ServiceType.LAB),
                    ServiceStatus.ACTIVE
            );
        }

        return list.stream().map(s -> ServiceDTO.builder()
                .serviceId(s.getServiceId())
                .categoryId(s.getCategory() != null ? s.getCategory().getCategoryId() : null)
                .serviceCode(s.getServiceCode())
                .serviceName(s.getServiceName())
                .serviceType(s.getServiceType() != null ? s.getServiceType().name() : "XRAY")
                .unit(s.getUnit())
                .basePrice(s.getBasePrice())
                .requiresTooth(s.getRequiresTooth())
                .isParaclinical(s.getIsParaclinical())
                .description(s.getDescription())
                .categoryName(s.getCategory() != null ? s.getCategory().getCategoryName() : "Cận lâm sàng")
                .build()
        ).collect(Collectors.toList());
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void normalizeParaclinicalServiceCategoriesOnStartup() {
        try {
            normalizeParaclinicalServiceCategories();
        } catch (Exception ex) {
            log.warn("Không thể tự chuẩn hóa nhóm dịch vụ cận lâm sàng khi khởi động: {}", ex.getMessage());
        }
    }

    private void normalizeParaclinicalServiceCategories() {
        List<com.cvdcms.entity.Service> allServices = serviceRepository.findAll();
        if (allServices.isEmpty()) {
            return;
        }

        com.cvdcms.DTO.ServiceCategoryDTO canonicalXrayCategory = resolveXrayCategory(allServices);
        com.cvdcms.DTO.ServiceCategoryDTO labCategory = resolveLabCategory(allServices);
        List<com.cvdcms.entity.Service> toSave = new ArrayList<>();

        for (com.cvdcms.entity.Service s : allServices) {
            boolean isOldCombinedCode = "CAN_LAM_SANG".equalsIgnoreCase(s.getCategoryCode());
            if (s.getServiceType() == ServiceType.LAB) {
                ServiceType currentCatType = s.getCategory() != null ? s.getCategory().getCategoryType() : null;
                boolean isShortLabName = "XET_NGHIEM".equalsIgnoreCase(s.getCategoryCode())
                        && "Xét nghiệm".equals(s.getCategoryName());
                if (isOldCombinedCode || currentCatType != ServiceType.LAB || isShortLabName) {
                    s.setCategory(labCategory);
                    toSave.add(s);
                }
            } else if (s.getServiceType() == ServiceType.XRAY) {
                Long currentCatId = s.getClinicalSpecs() != null ? s.getClinicalSpecs().getCategoryId() : null;
                boolean isOldShortXrayName = "CDHA_XRAY".equalsIgnoreCase(s.getCategoryCode())
                        && "Chẩn đoán hình ảnh – X-Quang".equals(s.getCategoryName());
                if (isOldCombinedCode || currentCatId == null || isOldShortXrayName) {
                    s.setCategory(canonicalXrayCategory);
                    toSave.add(s);
                }
            }
        }

        if (!toSave.isEmpty()) {
            serviceRepository.saveAll(toSave);
        }
    }

    private com.cvdcms.DTO.ServiceCategoryDTO resolveXrayCategory(List<com.cvdcms.entity.Service> allServices) {
        return allServices.stream()
                .filter(s -> s.getServiceType() == ServiceType.XRAY
                        && s.getCategoryCode() != null
                        && !"CAN_LAM_SANG".equalsIgnoreCase(s.getCategoryCode())
                        && !"Chẩn đoán hình ảnh – X-Quang".equals(s.getCategoryName())
                        && s.getClinicalSpecs() != null
                        && s.getClinicalSpecs().getCategoryId() != null)
                .map(com.cvdcms.entity.Service::getCategory)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> {
                    Long existingId = allServices.stream()
                            .filter(s -> "CAN_LAM_SANG".equalsIgnoreCase(s.getCategoryCode())
                                    && s.getClinicalSpecs() != null
                                    && s.getClinicalSpecs().getCategoryId() != null)
                            .map(s -> s.getClinicalSpecs().getCategoryId())
                            .findFirst()
                            .orElse(5L);
                    com.cvdcms.DTO.ServiceCategoryDTO c = new com.cvdcms.DTO.ServiceCategoryDTO();
                    c.setCategoryId(existingId);
                    c.setCategoryCode("CDHA_XRAY");
                    c.setCategoryName("Cận lâm sàng – Chẩn đoán hình ảnh");
                    c.setCategoryType(ServiceType.XRAY);
                    c.setDisplayOrder(5);
                    c.setIsActive(true);
                    return c;
                });
    }

    private com.cvdcms.DTO.ServiceCategoryDTO resolveLabCategory(List<com.cvdcms.entity.Service> allServices) {
        return allServices.stream()
                .filter(s -> s.getServiceType() == ServiceType.LAB
                        && s.getCategoryCode() != null
                        && !"CAN_LAM_SANG".equalsIgnoreCase(s.getCategoryCode())
                        && !"Xét nghiệm".equals(s.getCategoryName())
                        && s.getCategory() != null
                        && s.getCategory().getCategoryType() == ServiceType.LAB)
                .map(com.cvdcms.entity.Service::getCategory)
                .findFirst()
                .orElseGet(() -> {
                    long nextId = allServices.stream()
                            .map(com.cvdcms.entity.Service::getClinicalSpecs)
                            .filter(Objects::nonNull)
                            .map(com.cvdcms.entity.vo.ServiceClinicalSpecsVO::getCategoryId)
                            .filter(Objects::nonNull)
                            .mapToLong(Long::longValue)
                            .max()
                            .orElse(6L) + 1L;
                    com.cvdcms.DTO.ServiceCategoryDTO c = new com.cvdcms.DTO.ServiceCategoryDTO();
                    c.setCategoryId(Math.max(7L, nextId));
                    c.setCategoryCode("XET_NGHIEM");
                    c.setCategoryName("Cận lâm sàng – Xét nghiệm");
                    c.setCategoryType(ServiceType.LAB);
                    c.setDisplayOrder(7);
                    c.setIsActive(true);
                    return c;
                });
    }

    @Transactional
    public synchronized void initDefaultParaclinicalServicesIfMissing() {
        normalizeParaclinicalServiceCategories();
        if (serviceRepository.findByServiceCode("CLS-XQ-CHOP").isPresent()) {
            return;
        }

        List<com.cvdcms.entity.Service> allServices = serviceRepository.findAll();
        com.cvdcms.DTO.ServiceCategoryDTO xrayCategory = resolveXrayCategory(allServices);
        com.cvdcms.DTO.ServiceCategoryDTO labCategory = resolveLabCategory(allServices);

        createServiceIfMissing("CLS-XQ-CHOP", "Chụp X-quang quanh chóp (Periapical)", ServiceType.XRAY, new BigDecimal("50000"), "Phim", true, xrayCategory);
        createServiceIfMissing("CLS-PANO", "Chụp Panorama toàn cảnh (Toàn hàm)", ServiceType.XRAY, new BigDecimal("150000"), "Phim", false, xrayCategory);
        createServiceIfMissing("CLS-CT-3D", "Chụp CT ConeBeam 3D khảo sát xương", ServiceType.XRAY, new BigDecimal("500000"), "Lần", false, xrayCategory);
        createServiceIfMissing("CLS-XN-MAU", "Xét nghiệm máu đông (PT/APTT/INR)", ServiceType.LAB, new BigDecimal("200000"), "Lần", false, labCategory);
        createServiceIfMissing("CLS-CEPHALO", "Chụp Cephalometric sọ nghiêng", ServiceType.XRAY, new BigDecimal("200000"), "Phim", false, xrayCategory);
    }

    private void createServiceIfMissing(String code, String name, ServiceType type, BigDecimal price, String unit, boolean reqTooth, com.cvdcms.DTO.ServiceCategoryDTO cat) {
        if (serviceRepository.findByServiceCode(code).isEmpty()) {
            com.cvdcms.entity.Service s = new com.cvdcms.entity.Service();
            s.setServiceCode(code);
            s.setServiceName(name);
            s.setServiceType(type);
            s.setBasePrice(price);
            s.setUnit(unit);
            s.setRequiresTooth(reqTooth);
            s.setIsParaclinical(true);
            s.setStatus(ServiceStatus.ACTIVE);
            s.setCategory(cat);
            serviceRepository.save(s);
        }
    }

    private ParaclinicalOrderItemResponseDTO mapToDTO(PerformedService item) {
        return mapToDTO(item, null);
    }

    private ParaclinicalOrderItemResponseDTO mapToDTO(PerformedService item, Long viewingVisitId) {
        ParaclinicalMetaVO meta = metaOf(item);
        ParaclinicalOrderItemStatus itemStatus = meta.getItemStatus() != null ? meta.getItemStatus() : ParaclinicalOrderItemStatus.WAITING;
        String statusLabel = "Chờ thực hiện";
        if (itemStatus == ParaclinicalOrderItemStatus.COMPLETED) {
            statusLabel = "Đã có kết quả";
        } else if (itemStatus == ParaclinicalOrderItemStatus.IN_PROGRESS) {
            statusLabel = "Đang đồng bộ";
        } else if (itemStatus == ParaclinicalOrderItemStatus.CANCELLED) {
            statusLabel = "Đã hủy";
        }

        String doctorName = item.getDoctor() != null ? item.getDoctor().getFullName() : "Bác sĩ điều trị";
        String orderTimeStr = meta.getOrderTime() != null
                ? meta.getOrderTime().format(DATE_TIME_FORMATTER)
                : LocalDateTime.now().format(DATE_TIME_FORMATTER);
        String performedAtStr = meta.getPerformedAt() != null
                ? meta.getPerformedAt().format(DATE_TIME_FORMATTER) : null;

        String externalRef = (item.getNanopixStudyUid() != null && !item.getNanopixStudyUid().isBlank())
                ? item.getNanopixStudyUid()
                : (item.getPerformedId() != null ? "XQ" + item.getPerformedId() : "");

        List<ParaclinicalOrderItemResponseDTO.AttachmentDTO> attachmentDTOs = new ArrayList<>();
        String primaryImageUrl = null;
        List<MedicalAttachment> itemAttachments = (medicalAttachmentRepository != null && item.getPerformedId() != null)
                ? medicalAttachmentRepository.findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(
                        AttachmentOwnerType.PARACLINICAL, item.getPerformedId())
                : Collections.emptyList();
        if (itemAttachments != null && !itemAttachments.isEmpty()) {
            for (MedicalAttachment att : itemAttachments) {
                if (att == null || att.getFileUrl() == null) continue;
                if (primaryImageUrl == null) {
                    primaryImageUrl = att.getFileUrl();
                }
                com.cvdcms.entity.vo.MedicalAttachmentMetaVO attMeta = att.getFileMeta();
                attachmentDTOs.add(ParaclinicalOrderItemResponseDTO.AttachmentDTO.builder()
                        .attachmentId(att.getAttachmentId())
                        .fileName(att.getFileName())
                        .fileUrl(att.getFileUrl())
                        .fileType(attMeta != null && attMeta.getFileType() != null ? attMeta.getFileType() : "IMAGE")
                        .caption(attMeta != null ? attMeta.getCaption() : null)
                        .uploadedAt(att.getCreatedAt() != null ? att.getCreatedAt().format(DATE_TIME_FORMATTER) : performedAtStr)
                        .build());
            }
        }

        LabExternalMetaVO ext = meta.getLabExternal();
        boolean isExt = isExternalLabItem(item);
        Visit orderVisit = item.getVisit();
        Long originVisitId = orderVisit != null ? orderVisit.getVisitId() : null;
        String originVisitCode = orderVisit != null ? orderVisit.getVisitCode() : null;
        boolean fromPrev = viewingVisitId != null && originVisitId != null && !Objects.equals(viewingVisitId, originVisitId);
        if (primaryImageUrl == null && ext != null && ext.getResultFileUrl() != null && !ext.getResultFileUrl().isBlank()) {
            primaryImageUrl = ext.getResultFileUrl();
        }

        return ParaclinicalOrderItemResponseDTO.builder()
                .orderItemId(item.getPerformedId())
                .orderId(meta.getOrderId() != null ? meta.getOrderId() : item.getPerformedId())
                .orderCode(meta.getOrderCode() != null ? meta.getOrderCode() : "")
                .externalRefId(externalRef)
                .serviceId(item.getService() != null ? item.getService().getServiceId() : null)
                .serviceCode(item.getService() != null ? item.getService().getServiceCode() : "")
                .serviceName(item.getService() != null ? item.getService().getServiceName() : "Chỉ định cận lâm sàng")
                .serviceType(item.getService() != null && item.getService().getServiceType() != null ? item.getService().getServiceType().name() : "XRAY")
                .price(item.getService() != null ? item.getService().getBasePrice() : BigDecimal.ZERO)
                .toothNumbers(item.getToothNumbers() != null ? item.getToothNumbers() : "Toàn hàm")
                .status(itemStatus.name())
                .statusLabel(statusLabel)
                .doctorName(doctorName)
                .orderTime(orderTimeStr)
                .performedAt(performedAtStr)
                .resultSummary(meta.getResultSummary() != null ? meta.getResultSummary() : "")
                .imageUrl(primaryImageUrl != null ? primaryImageUrl : "")
                .attachmentsCount(attachmentDTOs.size())
                .primaryImageUrl(primaryImageUrl)
                .attachments(attachmentDTOs)
                .isExternalLab(isExt)
                .labOrderId(ext != null ? ext.getLabOrderId() : null)
                .labPartnerName(ext != null ? ext.getLabPartnerName() : null)
                .sampleCode(ext != null ? ext.getSampleCode() : null)
                .sampleType(ext != null ? ext.getSampleType() : null)
                .labStatus(ext != null && ext.getLabStatus() != null ? ext.getLabStatus().name() : null)
                .sentAt(ext != null && ext.getSentAt() != null ? ext.getSentAt().format(DATE_TIME_FORMATTER) : null)
                .expectedResultDate(ext != null && ext.getExpectedResultDate() != null ? ext.getExpectedResultDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : null)
                .receivedResultAt(ext != null && ext.getReceivedResultAt() != null ? ext.getReceivedResultAt().format(DATE_TIME_FORMATTER) : null)
                .resultFileUrl(ext != null ? ext.getResultFileUrl() : primaryImageUrl)
                .originVisitId(originVisitId)
                .originVisitCode(originVisitCode)
                .fromPreviousVisit(fromPrev)
                .build();
    }

    private TreatmentPlanItem resolveActivePlanItemForOrder(Visit visit, Long serviceId) {
        if (visit == null || visit.getVisitId() == null || serviceId == null || workflowStore == null) {
            return null;
        }
        List<PerformedService> candidates = new ArrayList<>(workflowStore.findByVisitId(visit.getVisitId()));
        if (visit.getPatientProfile() != null && visit.getPatientProfile().getProfileId() != null) {
            for (PerformedService pe : workflowStore.findByPatientIdOrderByStartedAtDesc(visit.getPatientProfile().getProfileId())) {
                if (candidates.stream().noneMatch(c -> Objects.equals(c.getPerformedId(), pe.getPerformedId()))) {
                    candidates.add(pe);
                }
            }
        }
        for (PerformedService ex : candidates) {
            WorkflowMetaVO wf = ex != null && ex.getExecutionAndResult() != null ? ex.getExecutionAndResult().getWorkflow() : null;
            if (wf == null || (wf.getStatus() != WorkflowExecutionStatus.IN_PROGRESS && wf.getStatus() != WorkflowExecutionStatus.PAUSED)) {
                continue;
            }
            TreatmentPlanItem directItem = ex.getPlanItem();
            if (isOpenPlanItemForService(directItem, serviceId)) {
                return directItem;
            }
            if (wf.getPlanStageId() != null && treatmentPlanStore != null) {
                List<TreatmentPlanItem> stageItems = treatmentPlanStore.findItemsByStageId(wf.getPlanStageId());
                for (TreatmentPlanItem stageItem : stageItems) {
                    if (isOpenPlanItemForService(stageItem, serviceId)) {
                        return stageItem;
                    }
                }
            }
        }
        return null;
    }

    private boolean isOpenPlanItemForService(TreatmentPlanItem item, Long serviceId) {
        if (item == null || item.getService() == null || !Objects.equals(item.getService().getServiceId(), serviceId)) {
            return false;
        }
        if (item.getStatus() == TreatmentPlanItemStatus.COMPLETED || item.getStatus() == TreatmentPlanItemStatus.CANCELLED) {
            return false;
        }
        TreatmentPlan parentPlan = item.getPlan() != null
                ? item.getPlan()
                : (item.getStage() != null ? item.getStage().getPlan() : null);
        if (parentPlan != null && parentPlan.getStatus() == TreatmentPlanStatus.CANCELLED) {
            return false;
        }
        return performedServiceRepository.findByPlanItem_PlanItemId(item.getPlanItemId()).stream()
                .noneMatch(ps -> ps.getStatus() == PerformedServiceStatus.COMPLETED);
    }

    private void saveParaclinicalAttachment(PerformedService item, String fileName, String fileUrl,
                                            ParaclinicalFileType fileType, String caption) {
        if (medicalAttachmentRepository == null || item == null || item.getPerformedId() == null) {
            return;
        }
        Visit orderVisit = item.getVisit();
        PatientProfile profile = orderVisit != null ? orderVisit.getPatientProfile() : null;
        if (profile == null) return;
        MedicalAttachment att = new MedicalAttachment();
        att.setOwnerType(AttachmentOwnerType.PARACLINICAL);
        att.setOwnerId(item.getPerformedId());
        att.setPatientProfile(profile);
        att.setVisit(orderVisit);
        att.setCategoryTag(fileType != null ? fileType.name() : ParaclinicalFileType.IMAGE.name());
        att.setToothNumbers(item.getToothNumbers());
        att.setFileName(fileName);
        att.setFileUrl(fileUrl);
        att.setFileMeta(com.cvdcms.entity.vo.MedicalAttachmentMetaVO.builder()
                .fileType(fileType != null ? fileType.name() : ParaclinicalFileType.IMAGE.name())
                .caption(caption)
                .build());
        medicalAttachmentRepository.save(att);
    }
}
