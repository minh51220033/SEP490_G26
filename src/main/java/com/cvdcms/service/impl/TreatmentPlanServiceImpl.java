package com.cvdcms.service.impl;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.PerformedServiceStatus;
import com.cvdcms.entity.enums.TreatmentPlanItemStatus;
import com.cvdcms.entity.enums.TreatmentPlanStageStatus;
import com.cvdcms.entity.enums.TreatmentPlanStatus;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.TreatmentPlanService;
import com.cvdcms.service.TreatmentPlanStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * [Phân hệ]: Kế hoạch điều trị, Bàn giao kế toán & Thu theo đợt trả góp
 * [Vai trò]: Triển khai toàn bộ nghiệp vụ lập/sửa/xóa kế hoạch điều trị, đồng bộ tiến độ giai đoạn/thủ thuật với quy trình lâm sàng, bàn giao phác đồ sang Kế toán, thiết lập lịch trả góp, hạch toán thu tiền theo đợt linh hoạt và nhắc hẹn thanh toán.
 */
@Slf4j
@Service
public class TreatmentPlanServiceImpl implements TreatmentPlanService {

    private final TreatmentPlanRepository treatmentPlanRepository;
    private final TreatmentPlanItemRepository treatmentPlanItemRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceRepository serviceRepository;
    private final PerformedServiceRepository performedServiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final TreatmentPlanStore treatmentPlanStore;

    /**
     * [Hàm hỗ trợ]: Constructor chính được Spring tiêm các repository quản lý kế hoạch điều trị, bước thủ thuật, dịch vụ thực hiện, hóa đơn và TreatmentPlanStore.
     */
    @org.springframework.beans.factory.annotation.Autowired
    public TreatmentPlanServiceImpl(
            TreatmentPlanRepository treatmentPlanRepository,
            TreatmentPlanItemRepository treatmentPlanItemRepository,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            ServiceRepository serviceRepository,
            PerformedServiceRepository performedServiceRepository,
            InvoiceItemRepository invoiceItemRepository,
            TreatmentPlanStore treatmentPlanStore) {
        this.treatmentPlanRepository = treatmentPlanRepository;
        this.treatmentPlanItemRepository = treatmentPlanItemRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.serviceRepository = serviceRepository;
        this.performedServiceRepository = performedServiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.treatmentPlanStore = treatmentPlanStore;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FinancialTransactionRepository financialTransactionRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserRepository userRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.LoyaltyService loyaltyService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.cvdcms.service.PerformedServiceService performedServiceService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VisitRepository visitRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AppointmentRepository appointmentRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.PerformedWorkflowStore workflowExecutionRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    /**
     * [Chức năng]: Lấy danh sách toàn bộ kế hoạch điều trị kèm chi tiết giai đoạn, bước thủ thuật và lịch trả góp của một bệnh nhân.
     * [Mục đích]: Truy vấn TreatmentPlanRepository.findByProfileIdWithDetails theo patientId và chuyển đổi sang TreatmentPlanResponseDTO phục vụ màn hình hồ sơ bệnh nhân/khám bệnh.
     */
    @Override
    @Transactional(readOnly = true)
    public List<TreatmentPlanResponseDTO> getPlansByPatientId(Long patientId) {
        List<TreatmentPlan> plans = treatmentPlanRepository.findByProfileIdWithDetails(patientId);
        return plans.stream().map(this::mapToResponseDTO).collect(Collectors.toList());
    }

    /**
     * [Chức năng]: Tự động khởi tạo hoặc bổ sung dịch vụ đặt lịch hẹn vào kế hoạch điều trị mặc định của lượt khám.
     * [Mục đích]: Đảm bảo ca khám có lịch hẹn dịch vụ lâm sàng (không phải X-quang/xét nghiệm cận lâm sàng) và chưa bị khóa EMR luôn có sẵn bước thủ thuật tương ứng trong kế hoạch điều trị của lượt khám để bác sĩ thực hiện và theo dõi tiến độ.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO ensureVisitDefaultPlanWithBookedService(Long visitId, Long actingDoctorStaffId) {
        if (visitId == null || visitRepository == null || appointmentRepository == null) {
            return null;
        }
        Visit visit = visitRepository.lockById(visitId).orElse(null);
        if (visit == null || visit.getPatientProfile() == null || visit.getAppointmentId() == null) {
            return null;
        }
        if (visit.getStatus() == com.cvdcms.entity.enums.VisitStatus.WAITING_PAYMENT
                || visit.getStatus() == com.cvdcms.entity.enums.VisitStatus.COMPLETED
                || visit.getStatus() == com.cvdcms.entity.enums.VisitStatus.CANCELLED) {
            return null;
        }
        if (visit.getEmrStatus() == com.cvdcms.entity.enums.EmrCompactStatus.SIGNED_LOCKED
                || (visit.getEmrRecord() != null && com.cvdcms.util.EmrStatePolicy.isEmrLockedStatus(visit.getEmrRecord().getStatus()))) {
            return null;
        }
        Appointment appt = appointmentRepository.findById(visit.getAppointmentId()).orElse(null);
        com.cvdcms.entity.Service bookedSvc = appt != null ? appt.getService() : null;
        if (bookedSvc == null || bookedSvc.getServiceId() == null
                || Boolean.TRUE.equals(bookedSvc.getIsParaclinical())
                || bookedSvc.getServiceType() == com.cvdcms.entity.enums.ServiceType.XRAY
                || bookedSvc.getServiceType() == com.cvdcms.entity.enums.ServiceType.LAB) {
            return null;
        }

        Long profileId = visit.getPatientProfile().getProfileId();
        List<TreatmentPlan> existingPlans = treatmentPlanRepository.findByProfileIdWithDetails(profileId);
        List<TreatmentPlan> visitPlans = existingPlans == null ? List.of() : existingPlans.stream()
                .filter(p -> p.getVisit() != null && Objects.equals(visitId, p.getVisit().getVisitId())
                        && p.getStatus() != TreatmentPlanStatus.CANCELLED)
                .toList();

        // Nếu BẤT KỲ KHDT nào của ca khám hôm nay đã chứa dịch vụ đặt lịch (kể cả đã COMPLETED), tuyệt đối không chèn trùng sang KHDT mới.
        TreatmentPlan planCoveringBooked = visitPlans.stream()
                .filter(p -> p.getStages() != null && p.getStages().stream()
                        .filter(st -> st.getItems() != null)
                        .flatMap(st -> st.getItems().stream())
                        .anyMatch(it -> it.getStatus() != TreatmentPlanItemStatus.CANCELLED
                                && it.getService() != null
                                && Objects.equals(bookedSvc.getServiceId(), it.getService().getServiceId())))
                .findFirst()
                .orElse(null);
        if (planCoveringBooked != null) {
            return mapToResponseDTO(planCoveringBooked);
        }

        TreatmentPlan visitPlan = visitPlans.stream()
                .min(Comparator.comparing(TreatmentPlan::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(TreatmentPlan::getPlanId, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);

        if (visitPlan != null) {
            if (visitPlan.getStatus() == TreatmentPlanStatus.COMPLETED
                    || Boolean.TRUE.equals(visitPlan.getIsInstallment())) {
                return mapToResponseDTO(visitPlan);
            }
            if (visitPlan.getStages() == null) {
                visitPlan.setStages(new ArrayList<>());
            }
            int nextOrder = visitPlan.getStages().stream()
                    .mapToInt(s -> s.getStageOrder() != null ? s.getStageOrder() : 0)
                    .max().orElse(0) + 1;
            LocalDate today = visit.getCheckInAt() != null ? visit.getCheckInAt().toLocalDate() : LocalDate.now();
            BigDecimal basePrice = bookedSvc.getBasePrice() != null ? bookedSvc.getBasePrice() : BigDecimal.ZERO;

            TreatmentPlanStageVO stage = new TreatmentPlanStageVO();
            stage.setPlan(visitPlan);
            stage.setStageOrder(nextOrder);
            stage.setStageName("[SV #" + nextOrder + "] " + bookedSvc.getServiceName());
            stage.setDescription("Dịch vụ: " + bookedSvc.getServiceName());
            stage.setExpectedEndDate(today);
            stage.setStatus(TreatmentPlanStageStatus.PENDING);
            stage.setItems(new ArrayList<>());

            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setPlan(visitPlan);
            item.setStage(stage);
            item.setService(bookedSvc);
            item.setStepName(bookedSvc.getServiceName());
            item.setToothNumbers(resolveDefaultBookedToothScope(bookedSvc));
            item.setQuantity(BigDecimal.ONE);
            item.setEstimatedPrice(basePrice);
            item.setStatus(TreatmentPlanItemStatus.PLANNED);
            stage.getItems().add(item);

            visitPlan.getStages().add(stage);
            BigDecimal curTotal = visitPlan.getTotalEstimatedCost() != null ? visitPlan.getTotalEstimatedCost() : BigDecimal.ZERO;
            BigDecimal curFinal = visitPlan.getFinalEstimatedCost() != null ? visitPlan.getFinalEstimatedCost() : BigDecimal.ZERO;
            visitPlan.setTotalEstimatedCost(curTotal.add(basePrice));
            visitPlan.setFinalEstimatedCost(curFinal.add(basePrice));
            return mapToResponseDTO(treatmentPlanStore.savePlan(visitPlan));
        }

        Branch branch = visit.getBranch() != null ? visit.getBranch() : visit.getPatientProfile().getPreferredBranch();
        if (branch == null) {
            branch = branchRepository.findAll().stream().findFirst().orElse(null);
        }
        StaffProfile doctor = visit.getPrimaryDoctor();
        if (doctor == null && actingDoctorStaffId != null) {
            doctor = staffProfileRepository.findById(actingDoctorStaffId).orElse(null);
        }
        if (doctor == null) {
            doctor = staffProfileRepository.findAll().stream().findFirst().orElse(null);
        }
        if (branch == null || doctor == null) {
            return null;
        }

        LocalDate today = visit.getCheckInAt() != null ? visit.getCheckInAt().toLocalDate() : LocalDate.now();
        BigDecimal basePrice = bookedSvc.getBasePrice() != null ? bookedSvc.getBasePrice() : BigDecimal.ZERO;

        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode("KHDT" + (System.currentTimeMillis() % 100000000));
        plan.setPatientProfile(visit.getPatientProfile());
        plan.setBranch(branch);
        plan.setVisit(visit);
        plan.setDoctor(doctor);
        plan.setPlanName("Kế hoạch ca khám hôm nay — " + bookedSvc.getServiceName());
        plan.setStatus(TreatmentPlanStatus.ACCEPTED);
        plan.setStartDate(today);
        plan.setExpectedEndDate(today);
        plan.setTotalEstimatedCost(basePrice);
        plan.setFinalEstimatedCost(basePrice);
        plan.setIsInstallment(false);
        plan.setTotalPaidAmount(BigDecimal.ZERO);
        plan.setSentToAccounting(true);
        plan.setSentToAccountingAt(LocalDateTime.now());
        plan.setStages(new ArrayList<>());

        TreatmentPlanStageVO stage = new TreatmentPlanStageVO();
        stage.setPlan(plan);
        stage.setStageOrder(1);
        stage.setStageName("[SV #1] " + bookedSvc.getServiceName());
        stage.setDescription("Dịch vụ: " + bookedSvc.getServiceName());
        stage.setExpectedEndDate(today);
        stage.setStatus(TreatmentPlanStageStatus.PENDING);
        stage.setItems(new ArrayList<>());

        TreatmentPlanItem item = new TreatmentPlanItem();
        item.setPlan(plan);
        item.setStage(stage);
        item.setService(bookedSvc);
        item.setStepName(bookedSvc.getServiceName());
        item.setToothNumbers(resolveDefaultBookedToothScope(bookedSvc));
        item.setQuantity(BigDecimal.ONE);
        item.setEstimatedPrice(basePrice);
        item.setStatus(TreatmentPlanItemStatus.PLANNED);
        stage.getItems().add(item);

        plan.getStages().add(stage);
        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        log.info("Auto-created visit KHDT {} for visitId={} with booked service {}",
                saved.getPlanCode(), visitId, bookedSvc.getServiceCode());
        return mapToResponseDTO(saved);
    }

    /**
     * [Hàm hỗ trợ]: Xác định phạm vi răng mặc định ("Toàn hàm" hoặc null) cho dịch vụ đặt hẹn dựa trên cờ requiresTooth, đơn vị tính và tên dịch vụ.
     */
    private String resolveDefaultBookedToothScope(com.cvdcms.entity.Service svc) {
        if (svc == null || Boolean.TRUE.equals(svc.getRequiresTooth())) {
            return null;
        }
        String u = normalizeClinicalScopeText(svc.getUnit());
        String n = normalizeClinicalScopeText(svc.getServiceName());

        if (u.contains("rang") || u.contains("cai") || u.contains("tru")
                || u.contains("ong tuy") || u.contains("xoang") || u.contains("mat")
                || u.contains("chot") || u.contains("mao")) {
            return null;
        }
        if (n.contains("tram") || n.contains("han rang") || n.contains("xoang")
                || n.contains("nho") || n.contains("rang khon") || n.contains("rang so")
                || n.contains("rang sua") || n.contains("rang ngam") || n.contains("rang thua")
                || n.contains("tuy") || n.contains("noi nha") || n.contains("cat chop")
                || n.contains("implant") || n.contains("cay ghep") || n.contains("rang su")
                || n.contains("mao su") || n.contains("veneer") || n.contains("inlay")
                || n.contains("onlay") || n.contains("chot") || n.contains("dinh da")
                || n.contains("than rang")) {
            return null;
        }
        if (Boolean.TRUE.equals(svc.getIsParaclinical())
                || u.contains("ham") || u.contains("goi") || u.contains("lieu trinh")
                || n.contains("toan ham") || n.contains("2 ham") || n.contains("hai ham")
                || n.contains("cao voi") || n.contains("lay cao") || n.contains("danh bong")
                || n.contains("tay trang") || n.contains("kham") || n.contains("tu van")
                || n.contains("chinh nha") || n.contains("nieng") || n.contains("thao lap")
                || n.contains("mang")) {
            return "Toàn hàm";
        }
        return null;
    }

    private String normalizeClinicalScopeText(String input) {
        if (input == null) {
            return "";
        }
        return java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    /**
     * [Chức năng]: Lấy thông tin chi tiết của một kế hoạch điều trị theo mã planId.
     * [Mục đích]: Truy vấn TreatmentPlanRepository.findByIdWithDetails (ném IllegalArgumentException nếu không tồn tại) và ánh xạ sang TreatmentPlanResponseDTO.
     */
    @Override
    @Transactional(readOnly = true)
    public TreatmentPlanResponseDTO getPlanById(Long planId) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));
        return mapToResponseDTO(plan);
    }

    /**
     * [Chức năng]: Tạo mới kế hoạch điều trị gồm các giai đoạn, bước thủ thuật, chi phí dự kiến và lịch chia đợt thanh toán (nếu trả góp).
     * [Mục đích]: Kiểm tra bệnh nhân, lượt khám chưa khóa EMR và khớp hồ sơ bệnh nhân; xây dựng cây TreatmentPlan -> TreatmentPlanStage -> TreatmentPlanItem, tính tổng chi phí, áp dụng lịch trả góp qua applyInstallmentSchedule (nếu isInstallment = true) và tự động bật cờ bàn giao sang Kế toán (sentToAccounting = true) trước khi lưu.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO createPlan(TreatmentPlanRequestDTO request) {
        if (request.getPatientId() == null) {
            throw new IllegalArgumentException("Vui lòng chỉ định bệnh nhân cho kế hoạch điều trị!");
        }

        PatientProfile patient = patientProfileRepository.findById(request.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân."));

        Visit linkedVisit = null;
        if (request.getVisitId() != null && visitRepository != null) {
            linkedVisit = visitRepository.findById(request.getVisitId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca khám phù hợp."));
            com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                    linkedVisit,
                    "Ca khám đã khóa/hoàn tất lâm sàng, không thể lập kế hoạch điều trị");
            if (linkedVisit.getPatientProfile() != null && !linkedVisit.getPatientProfile().getProfileId().equals(patient.getProfileId())) {
                throw new IllegalArgumentException("Ca khám không khớp với hồ sơ bệnh nhân.");
            }
        }

        Branch branch = null;
        if (request.getBranchId() != null) {
            branch = branchRepository.findById(request.getBranchId()).orElse(null);
        }
        if (branch == null && patient.getPreferredBranch() != null) {
            branch = patient.getPreferredBranch();
        }
        if (branch == null) {
            branch = branchRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("Hệ thống chưa có chi nhánh nào!"));
        }

        StaffProfile doctor = null;
        if (request.getDoctorId() != null) {
            doctor = staffProfileRepository.findById(request.getDoctorId()).orElse(null);
        }
        if (doctor == null) {
            doctor = staffProfileRepository.findAll().stream().findFirst().orElse(null);
        }

        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode("KHDT" + (System.currentTimeMillis() % 100000000));
        plan.setPatientProfile(patient);
        plan.setBranch(branch);
        plan.setVisit(linkedVisit);
        plan.setDoctor(doctor);
        String rawPlanName = request.getPlanName() != null && !request.getPlanName().trim().isEmpty() 
                ? request.getPlanName().trim() : "Kế hoạch điều trị nha khoa";
        // Cho phep luu ten phac do dai day du vao cot TEXT
        plan.setPlanName(rawPlanName);

        TreatmentPlanStatus planStatus = TreatmentPlanStatus.PROPOSED;
        if (request.getStatus() != null) {
            try {
                planStatus = TreatmentPlanStatus.valueOf(request.getStatus().toUpperCase());
            } catch (Exception ignored) {}
        }
        plan.setStatus(planStatus);

        LocalDate startDate = parseLocalDateSafe(request.getStartDate(), LocalDate.now());
        plan.setStartDate(startDate);

        LocalDate expectedEndDate = parseLocalDateSafe(request.getExpectedEndDate(), startDate.plusDays(7));
        plan.setExpectedEndDate(expectedEndDate);

        plan.setNotes(buildPlanNotesWithDiagnosis(request.getNotes(), request.getDiagnosisText()));

        // Chống tạo trùng dịch vụ đã có trong KHDT đang hoạt động của cùng ca khám (VD: KHDT tự sinh từ dịch vụ đặt hẹn)
        if (linkedVisit != null && request.getStages() != null && !request.getStages().isEmpty()) {
            final Long targetVisitId = linkedVisit.getVisitId();
            List<TreatmentPlan> existingVisitPlans = treatmentPlanRepository.findByProfileIdWithDetails(patient.getProfileId());
            if (existingVisitPlans != null && !existingVisitPlans.isEmpty()) {
                List<TreatmentPlan> activeSameVisitPlans = existingVisitPlans.stream()
                        .filter(p -> p.getVisit() != null
                                && Objects.equals(targetVisitId, p.getVisit().getVisitId())
                                && p.getStatus() != TreatmentPlanStatus.CANCELLED)
                        .toList();
                if (!activeSameVisitPlans.isEmpty()) {
                    for (TreatmentPlanStageRequestDTO stageReq : request.getStages()) {
                        if (stageReq == null || stageReq.getItems() == null) continue;
                        for (TreatmentPlanItemRequestDTO itemReq : stageReq.getItems()) {
                            if (itemReq == null || itemReq.getServiceId() == null) continue;
                            String reqScope = normalizeClinicalScopeText(itemReq.getToothNumbers());
                            for (TreatmentPlan existingPlan : activeSameVisitPlans) {
                                if (existingPlan.getStages() == null) continue;
                                for (TreatmentPlanStageVO exStage : existingPlan.getStages()) {
                                    if (exStage.getItems() == null) continue;
                                    for (TreatmentPlanItem exItem : exStage.getItems()) {
                                        if (exItem.getStatus() == TreatmentPlanItemStatus.CANCELLED
                                                || exItem.getService() == null
                                                || !Objects.equals(itemReq.getServiceId(), exItem.getService().getServiceId())) {
                                            continue;
                                        }
                                        String exScope = normalizeClinicalScopeText(exItem.getToothNumbers());
                                        boolean sameOrOverlappingScope = reqScope.isEmpty() || exScope.isEmpty()
                                                || reqScope.equals(exScope)
                                                || "toan ham".equals(reqScope) || "toan ham".equals(exScope);
                                        if (sameOrOverlappingScope) {
                                            String svcLabel = exItem.getService().getServiceName() != null
                                                    ? exItem.getService().getServiceName()
                                                    : (exItem.getStepName() != null ? exItem.getStepName() : "Dịch vụ");
                                            String codeLabel = existingPlan.getPlanCode() != null ? existingPlan.getPlanCode() : ("#" + existingPlan.getPlanId());
                                            throw new IllegalStateException(
                                                    "Dịch vụ '" + svcLabel + "' đã có trong kế hoạch điều trị " + codeLabel
                                                            + " của ca khám hôm nay. Vui lòng chỉnh sửa kế hoạch hiện có thay vì tạo mới trùng lặp.");
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        BigDecimal totalEstimated = BigDecimal.ZERO;
        List<com.cvdcms.entity.Service> allServices = serviceRepository.findAll();

        // Xử lý các giai đoạn (Stages) và chi tiết (Items)
        if (request.getStages() != null && !request.getStages().isEmpty()) {
            int maxOrder = 0;
            Set<Integer> usedOrders = new HashSet<>();
            for (TreatmentPlanStageRequestDTO stageReq : request.getStages()) {
                Integer reqOrder = stageReq.getStageOrder();
                int resolvedOrder;
                if (reqOrder != null && reqOrder > 0 && usedOrders.add(reqOrder)) {
                    resolvedOrder = reqOrder;
                    maxOrder = Math.max(maxOrder, resolvedOrder);
                } else {
                    resolvedOrder = ++maxOrder;
                    usedOrders.add(resolvedOrder);
                }
                TreatmentPlanStageVO stage = new TreatmentPlanStageVO();
                stage.setPlan(plan);
                stage.setStageOrder(resolvedOrder);
                stage.setStageName(stageReq.getStageName() != null && !stageReq.getStageName().trim().isEmpty()
                        ? stageReq.getStageName().trim() : "Giai đoạn " + stage.getStageOrder());
                stage.setDescription(stageReq.getDescription());
                if (stageReq.getEstimatedDaysFromStart() != null && stageReq.getEstimatedDaysFromStart() >= 0) {
                    stage.setExpectedEndDate(startDate.plusDays(stageReq.getEstimatedDaysFromStart()));
                }

                TreatmentPlanStageStatus stageStatus = TreatmentPlanStageStatus.PENDING;
                if (stageReq.getStatus() != null) {
                    try {
                        stageStatus = TreatmentPlanStageStatus.valueOf(stageReq.getStatus().toUpperCase());
                    } catch (Exception ignored) {}
                }
                stage.setStatus(stageStatus);

                if (stageReq.getItems() != null && !stageReq.getItems().isEmpty()) {
                    for (TreatmentPlanItemRequestDTO itemReq : stageReq.getItems()) {
                        TreatmentPlanItem item = buildPlanItemEntity(stage, plan, itemReq, allServices);
                        totalEstimated = totalEstimated.add(item.getEstimatedPrice().multiply(item.getQuantity()));
                        stage.getItems().add(item);
                    }
                }
                plan.getStages().add(stage);
            }
        }

        if ((request.getStages() == null || request.getStages().isEmpty())
                && totalEstimated.compareTo(BigDecimal.ZERO) == 0) {
            if (request.getFinalEstimatedCost() != null && request.getFinalEstimatedCost().compareTo(BigDecimal.ZERO) > 0) {
                totalEstimated = request.getFinalEstimatedCost();
            } else if (request.getTotalEstimatedCost() != null && request.getTotalEstimatedCost().compareTo(BigDecimal.ZERO) > 0) {
                totalEstimated = request.getTotalEstimatedCost();
            }
        }

        BigDecimal validatedDiscount = BigDecimal.ZERO;
        BigDecimal finalCost = totalEstimated.subtract(validatedDiscount).max(BigDecimal.ZERO);
        plan.setTotalEstimatedCost(totalEstimated);
        plan.setFinalEstimatedCost(finalCost);

        plan.setIsInstallment(Boolean.TRUE.equals(request.getIsInstallment()));
        plan.setTotalPaidAmount(BigDecimal.ZERO);

        if (Boolean.TRUE.equals(request.getIsInstallment())) {
            if (request.getInstallments() == null || request.getInstallments().isEmpty()) {
                throw new IllegalArgumentException("Vui lòng thiết lập ít nhất 1 đợt thanh toán khi bật chế độ trả theo đợt!");
            }
            applyInstallmentSchedule(plan, request.getInstallments(), false);
        }

        // Nút Lưu Kế hoạch điều trị tự động kích hoạt logic chuyển kế toán
        plan.setSentToAccounting(true);
        plan.setSentToAccountingAt(LocalDateTime.now());

        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        log.info("Created TreatmentPlan ID: {}, Code: {}", saved.getPlanId(), saved.getPlanCode());
        return mapToResponseDTO(saved);
    }

    /**
     * [Chức năng]: Cập nhật nội dung, giai đoạn, bước thủ thuật và cấu hình trả góp của một kế hoạch điều trị hiện có.
     * [Mục đích]: Chặn sửa phác đồ đã hủy hoặc ca khám đã khóa EMR; khóa cứng hình thức thanh toán và lộ trình chia đợt khi đã có tiền thu (totalPaidAmount > 0 hoặc đã tất toán); chặn đổi hình thức thanh toán khi đã có dịch vụ thực hiện; đối soát giữ nguyên các bước đã thực hiện (reconcilePlanStagesForUpdate), đảm bảo tổng chi phí mới không nhỏ hơn số tiền đã thu và đồng bộ lại trạng thái phác đồ/đợt thanh toán.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO updatePlan(Long planId, TreatmentPlanRequestDTO request) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));

        if (plan.getStatus() == TreatmentPlanStatus.CANCELLED) {
            throw new IllegalStateException("Không thể chỉnh sửa kế hoạch điều trị đã hủy!");
        }
        if (plan.getStatus() == TreatmentPlanStatus.COMPLETED) {
            throw new IllegalStateException("Không thể chỉnh sửa kế hoạch điều trị đã hoàn thành!");
        }

        if (request.getPatientId() != null && plan.getPatientProfile() != null
                && !request.getPatientId().equals(plan.getPatientProfile().getProfileId())) {
            throw new IllegalArgumentException("Kế hoạch điều trị không thuộc về hồ sơ bệnh nhân đang chọn!");
        }

        if (request.getVisitId() != null && visitRepository != null) {
            Visit visit = visitRepository.findById(request.getVisitId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca khám phù hợp."));
            com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                    visit,
                    "Ca khám đã khóa/hoàn tất lâm sàng, không thể chỉnh sửa kế hoạch điều trị");
            if (visit.getPatientProfile() != null && plan.getPatientProfile() != null
                    && !visit.getPatientProfile().getProfileId().equals(plan.getPatientProfile().getProfileId())) {
                throw new IllegalArgumentException("Ca khám không khớp với hồ sơ bệnh nhân của kế hoạch điều trị.");
            }
        }

        BigDecimal paidAmount = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
        boolean scheduleLocked = paidAmount.compareTo(BigDecimal.ZERO) > 0 || plan.isFullyPaid();
        boolean wasInstallment = Boolean.TRUE.equals(plan.getIsInstallment());
        boolean wantsInstallment = request.getIsInstallment() != null
                ? Boolean.TRUE.equals(request.getIsInstallment())
                : wasInstallment;

        if (scheduleLocked) {
            if (wantsInstallment != wasInstallment) {
                throw new IllegalStateException("Phác đồ đã ghi nhận thanh toán hoặc đã tất toán, không thể thay đổi hình thức thanh toán!");
            }
            if (request.getInstallments() != null && !isSameInstallmentSchedule(plan.getInstallments(), request.getInstallments())) {
                throw new IllegalStateException("Kế hoạch điều trị đã phát sinh thanh toán hoặc đã tất toán, lộ trình chia đợt đã được khóa cứng!");
            }
        }

        if (wantsInstallment != wasInstallment && hasLinkedPerformedServices(plan)) {
            throw new IllegalStateException("Phác đồ đã có dịch vụ thực hiện trong ca khám, không thể chuyển đổi giữa thanh toán đơn lẻ và trả theo đợt!");
        }

        if (request.getBranchId() != null) {
            branchRepository.findById(request.getBranchId()).ifPresent(plan::setBranch);
        }
        if (request.getDoctorId() != null) {
            staffProfileRepository.findById(request.getDoctorId()).ifPresent(plan::setDoctor);
        }

        if (request.getPlanName() != null && !request.getPlanName().trim().isEmpty()) {
            plan.setPlanName(request.getPlanName().trim());
        }

        LocalDate startDate = parseLocalDateSafe(request.getStartDate(),
                plan.getStartDate() != null ? plan.getStartDate() : LocalDate.now());
        plan.setStartDate(startDate);
        if (request.getExpectedEndDate() != null && !request.getExpectedEndDate().isBlank()) {
            plan.setExpectedEndDate(parseLocalDateSafe(request.getExpectedEndDate(), plan.getExpectedEndDate()));
        }
        plan.setNotes(buildPlanNotesWithDiagnosis(request.getNotes(), request.getDiagnosisText()));

        BigDecimal previousFinalCost = plan.getEstimatedCost();
        BigDecimal totalEstimated = request.getStages() != null
                ? reconcilePlanStagesForUpdate(plan, request.getStages(), startDate)
                : computePlanStagesTotal(plan);

        if ((request.getStages() == null || request.getStages().isEmpty())
                && totalEstimated.compareTo(BigDecimal.ZERO) == 0) {
            if (request.getFinalEstimatedCost() != null && request.getFinalEstimatedCost().compareTo(BigDecimal.ZERO) > 0) {
                totalEstimated = request.getFinalEstimatedCost();
            } else if (request.getTotalEstimatedCost() != null && request.getTotalEstimatedCost().compareTo(BigDecimal.ZERO) > 0) {
                totalEstimated = request.getTotalEstimatedCost();
            }
        }

        BigDecimal validatedDiscount = BigDecimal.ZERO;
        BigDecimal finalCost = totalEstimated.subtract(validatedDiscount).max(BigDecimal.ZERO);

        if (finalCost.compareTo(paidAmount) < 0) {
            throw new IllegalArgumentException("Tổng chi phí phác đồ sau chỉnh sửa không được nhỏ hơn số tiền bệnh nhân đã thanh toán!");
        }

        if (scheduleLocked && wasInstallment && finalCost.compareTo(previousFinalCost) != 0) {
            throw new IllegalStateException(
                    "Phác đồ trả góp đã phát sinh thanh toán hoặc đã tất toán, không thể thay đổi tổng chi phí phác đồ! Vui lòng lập phác đồ bổ sung nếu phát sinh dịch vụ mới.");
        }

        plan.setTotalEstimatedCost(totalEstimated);
        plan.setFinalEstimatedCost(finalCost);

        // Bảo toàn trạng thái IN_PROGRESS / COMPLETED dựa trên tiến độ thực tế của các giai đoạn & bước thủ thuật
        syncPlanStatusFromStages(plan, request.getStatus());

        plan.setIsInstallment(wantsInstallment);
        if (wantsInstallment) {
            if (request.getInstallments() != null && !scheduleLocked) {
                if (request.getInstallments().isEmpty()) {
                    throw new IllegalArgumentException("Vui lòng thiết lập ít nhất 1 đợt thanh toán khi bật chế độ trả theo đợt!");
                }
                applyInstallmentSchedule(plan, request.getInstallments(), false);
            } else {
                if (!scheduleLocked && (plan.getInstallments() == null || plan.getInstallments().isEmpty())) {
                    throw new IllegalArgumentException("Vui lòng thiết lập ít nhất 1 đợt thanh toán khi bật chế độ trả theo đợt!");
                }
                if (!scheduleLocked && !plan.getInstallments().isEmpty() && finalCost.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal existingScheduled = plan.getInstallments().stream()
                            .map(i -> i.getExpectedAmount() != null ? i.getExpectedAmount() : BigDecimal.ZERO)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    if (existingScheduled.compareTo(finalCost) != 0) {
                        throw new IllegalArgumentException(
                                "Tổng chi phí phác đồ đã thay đổi, vui lòng cập nhật lại số tiền các đợt trả góp cho khớp tổng chi phí phác đồ!");
                    }
                }
                recalculateInstallmentsInternal(plan);
            }
        } else {
            plan.getInstallments().clear();
        }

        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        log.info("Updated TreatmentPlan Code: {}", saved.getPlanCode());
        return mapToResponseDTO(saved);
    }

    /**
     * [Chức năng]: Cập nhật trực tiếp trạng thái tổng của kế hoạch điều trị.
     * [Mục đích]: Chuyển đổi chuỗi status sang enum TreatmentPlanStatus, cập nhật vào TreatmentPlan và trả về DTO sau khi lưu.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO updatePlanStatus(Long planId, String status) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));

        TreatmentPlanStatus newStatus;
        try {
            if (status == null || status.isBlank()) {
                throw new IllegalArgumentException("empty");
            }
            newStatus = TreatmentPlanStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Trạng thái kế hoạch không hợp lệ: " + status);
        }

        TreatmentPlanStatus currentStatus = plan.getStatus();
        if (currentStatus == newStatus) {
            return mapToResponseDTO(plan);
        }
        if (currentStatus == TreatmentPlanStatus.COMPLETED || currentStatus == TreatmentPlanStatus.CANCELLED) {
            throw new IllegalStateException("Không thể thay đổi trạng thái của kế hoạch đã "
                    + (currentStatus == TreatmentPlanStatus.COMPLETED ? "hoàn thành." : "hủy."));
        }

        int totalStages = 0;
        int completedStages = 0;
        int totalItems = 0;
        int completedItems = 0;
        boolean hasStartedWork = false;
        boolean hasActiveInvoice = false;

        if (plan.getStages() != null) {
            for (TreatmentPlanStageVO st : plan.getStages()) {
                totalStages++;
                if (st.getStatus() == TreatmentPlanStageStatus.COMPLETED) {
                    completedStages++;
                    hasStartedWork = true;
                } else if (st.getStatus() == TreatmentPlanStageStatus.IN_PROGRESS) {
                    hasStartedWork = true;
                }
                if (st.getItems() != null) {
                    for (TreatmentPlanItem it : st.getItems()) {
                        if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED) {
                            continue;
                        }
                        totalItems++;
                        if (it.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                            completedItems++;
                            hasStartedWork = true;
                        } else if (it.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS) {
                            hasStartedWork = true;
                        }
                        if (it.getPlanItemId() != null && performedServiceRepository != null) {
                            for (PerformedService ps : performedServiceRepository.findByPlanItem_PlanItemId(it.getPlanItemId())) {
                                if (ps.getStatus() != PerformedServiceStatus.CANCELLED) {
                                    hasStartedWork = true;
                                }
                                if (!hasActiveInvoice && invoiceItemRepository != null && ps.getPerformedId() != null
                                        && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(ps.getPerformedId())) {
                                    hasActiveInvoice = true;
                                }
                            }
                        }
                    }
                }
            }
        }

        if (newStatus == TreatmentPlanStatus.COMPLETED) {
            if (totalStages == 0 && totalItems == 0) {
                throw new IllegalStateException("Kế hoạch điều trị chưa có giai đoạn/hạng mục nào để đánh dấu hoàn thành!");
            }
            if ((totalItems > 0 && completedItems < totalItems) || (totalStages > 0 && completedStages < totalStages)) {
                String remainMsg = totalItems > 0
                        ? (totalItems - completedItems) + " hạng mục"
                        : (totalStages - completedStages) + " giai đoạn";
                throw new IllegalStateException("Không thể đánh dấu Hoàn thành phác đồ khi vẫn còn " + remainMsg + " chưa hoàn tất!");
            }
        }

        if ((newStatus == TreatmentPlanStatus.ACCEPTED
                || newStatus == TreatmentPlanStatus.DRAFT
                || newStatus == TreatmentPlanStatus.PROPOSED) && hasStartedWork) {
            throw new IllegalStateException("Không thể chuyển lùi về trạng thái "
                    + getPlanStatusDisplayName(newStatus)
                    + " khi phác đồ đã có giai đoạn/thủ thuật đang thực hiện hoặc đã hoàn thành!");
        }

        if (newStatus == TreatmentPlanStatus.CANCELLED) {
            if (plan.getTotalPaidAmount() != null && plan.getTotalPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalStateException("Không thể hủy kế hoạch điều trị đã phát sinh thanh toán! Vui lòng hoàn tiền/tất toán trước khi đóng phác đồ.");
            }
            if (hasActiveInvoice) {
                throw new IllegalStateException("Không thể hủy kế hoạch điều trị vì đã có thủ thuật được lập hóa đơn viện phí hiệu lực! Vui lòng hủy hóa đơn liên quan trước.");
            }
            if (hasStartedWork) {
                throw new IllegalStateException("Không thể hủy kế hoạch điều trị khi đã có giai đoạn/thủ thuật đang thực hiện hoặc đã hoàn thành! Vui lòng hoàn tác bước chưa lập hóa đơn về Chưa thực hiện trước hoặc chỉnh sửa gỡ riêng giai đoạn chưa làm.");
            }
        }

        plan.setStatus(newStatus);
        TreatmentPlan updated = treatmentPlanStore.savePlan(plan);
        log.info("Updated TreatmentPlan {} from {} to status: {}", plan.getPlanCode(), currentStatus, newStatus);
        return mapToResponseDTO(updated);
    }

    /**
     * [Chức năng]: Xóa kế hoạch điều trị chưa phát sinh thanh toán theo đợt và chưa lập hóa đơn.
     * [Mục đích]: Chặn xóa nếu totalPaidAmount > 0; gọi detachLinkedRecordsForPlanDelete để kiểm tra các bước đang/đã thực hiện, kiểm tra hóa đơn còn hiệu lực, hủy và gỡ khóa ngoại trên PerformedService/WorkflowExecution rồi xóa bản ghi TreatmentPlan.
     */
    @Override
    @Transactional
    public void deletePlan(Long planId) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));

        if (plan.getTotalPaidAmount() != null && plan.getTotalPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalStateException("Không thể xóa kế hoạch điều trị đã có thanh toán theo đợt!");
        }
        boolean allowDeleteCompletedUnbilled = plan.getStatus() == TreatmentPlanStatus.CANCELLED;
        detachLinkedRecordsForPlanDelete(plan, allowDeleteCompletedUnbilled);

        treatmentPlanRepository.delete(plan);
        log.info("Deleted TreatmentPlan {}", plan.getPlanCode());
    }

    /**
     * [Chức năng]: Kiểm tra ràng buộc và gỡ toàn bộ liên kết giữa kế hoạch điều trị với các bản ghi dịch vụ thực hiện và quy trình lâm sàng trước khi xóa phác đồ.
     * [Mục đích]: Chặn xóa nếu có dịch vụ đã xuất hóa đơn còn hiệu lực hoặc có thủ thuật đang/đã làm mà kế hoạch chưa chuyển CANCELLED; hủy và gỡ tham chiếu planStage/planItem trên WorkflowExecution và PerformedService rồi flush để tránh lỗi ràng buộc khóa ngoại.
     */
    private void detachLinkedRecordsForPlanDelete(TreatmentPlan plan, boolean allowDeleteCompletedUnbilled) {
        if (plan.getStages() == null) {
            return;
        }
        List<PerformedService> servicesToSave = new ArrayList<>();
        List<PerformedService> executionsToSave = new ArrayList<>();
        Set<Long> seenExecIds = new HashSet<>();

        for (TreatmentPlanStageVO stage : plan.getStages()) {
            if (stage.getStageId() != null && workflowExecutionRepository != null) {
                for (PerformedService ex : workflowExecutionRepository.findByPlanStageId(stage.getStageId())) {
                    if (ex.getPerformedId() != null && seenExecIds.add(ex.getPerformedId())) {
                        var wf = ex.executionAndResultOrCreate().workflowOrCreate();
                        wf.setPlanStageId(null);
                        ex.setPlanItem(null);
                        if (wf.getStatus() != com.cvdcms.entity.enums.WorkflowExecutionStatus.COMPLETED
                                && wf.getStatus() != com.cvdcms.entity.enums.WorkflowExecutionStatus.CANCELLED) {
                            wf.setStatus(com.cvdcms.entity.enums.WorkflowExecutionStatus.CANCELLED);
                            wf.setCurrentStepId(null);
                            wf.setCurrentStepName(null);
                            wf.setCompletedAt(LocalDateTime.now());
                        }
                        executionsToSave.add(ex);
                    }
                }
            }
            if (stage.getItems() == null) {
                continue;
            }
            for (TreatmentPlanItem item : stage.getItems()) {
                if (!allowDeleteCompletedUnbilled && isPlanItemLockedForEdit(item)) {
                    throw new IllegalStateException("Không thể xóa kế hoạch điều trị đã có thủ thuật đang thực hiện hoặc đã hoàn thành trong ca khám! Nếu muốn xóa, hãy chuyển trạng thái sang Đã hủy trước.");
                }
                if (item.getPlanItemId() == null) {
                    continue;
                }
                if (performedServiceRepository != null) {
                    for (PerformedService ps : performedServiceRepository.findByPlanItem_PlanItemId(item.getPlanItemId())) {
                        boolean isBilled = invoiceItemRepository != null && ps.getPerformedId() != null
                                && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(ps.getPerformedId());
                        if (isBilled) {
                            throw new IllegalStateException("Không thể xóa kế hoạch điều trị đã có dịch vụ được lập hóa đơn!");
                        }
                        if (ps.getStatus() != PerformedServiceStatus.CANCELLED) {
                            ps.setStatus(PerformedServiceStatus.CANCELLED);
                        }
                        ps.setPlanItem(null);
                        servicesToSave.add(ps);
                    }
                }
                if (workflowExecutionRepository != null) {
                    for (PerformedService ex : workflowExecutionRepository.findByPlanItemId(item.getPlanItemId())) {
                        if (ex.getPerformedId() != null && seenExecIds.add(ex.getPerformedId())) {
                            var wf = ex.executionAndResultOrCreate().workflowOrCreate();
                            ex.setPlanItem(null);
                            wf.setPlanStageId(null);
                            if (wf.getStatus() != com.cvdcms.entity.enums.WorkflowExecutionStatus.COMPLETED
                                    && wf.getStatus() != com.cvdcms.entity.enums.WorkflowExecutionStatus.CANCELLED) {
                                wf.setStatus(com.cvdcms.entity.enums.WorkflowExecutionStatus.CANCELLED);
                                wf.setCurrentStepId(null);
                                wf.setCurrentStepName(null);
                                wf.setCompletedAt(LocalDateTime.now());
                            }
                            executionsToSave.add(ex);
                        }
                    }
                }
            }
        }
        if (!servicesToSave.isEmpty() && performedServiceRepository != null) {
            performedServiceRepository.saveAll(servicesToSave);
            performedServiceRepository.flush();
        }
        if (!executionsToSave.isEmpty() && workflowExecutionRepository != null) {
            for (PerformedService ex : executionsToSave) {
                workflowExecutionRepository.save(ex);
            }
        }
    }

    /**
     * [Chức năng]: Bàn giao kế hoạch điều trị sang bộ phận Kế toán/Thu ngân theo dõi thu tiền.
     * [Mục đích]: Tìm kế hoạch theo planId, đánh dấu sentToAccounting = true và ghi nhận thời điểm sentToAccountingAt = now() trong bảng treatment_plans để kế hoạch xuất hiện trên danh sách chờ thu/trả góp của Kế toán.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO handoverToAccounting(Long planId) {
        TreatmentPlan plan = treatmentPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));
        plan.setSentToAccounting(true);
        plan.setSentToAccountingAt(LocalDateTime.now());
        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        log.info("Kế hoạch điều trị {} đã được chuyển sang Kế toán thành công.", saved.getPlanCode());
        return mapToResponseDTO(saved);
    }

    /**
     * [Chức năng]: Cập nhật trạng thái một giai đoạn điều trị (COMPLETED, IN_PROGRESS, PENDING, SKIPPED) và đồng bộ các bước con cùng quy trình lâm sàng.
     * [Mục đích]: Chặn thao tác nếu phác đồ đã hủy; khi đặt COMPLETED tự hoàn tất toàn bộ bước con và ghi mốc thời gian; khi đặt lại PENDING sẽ kiểm tra khóa EMR, hủy các PerformedService chưa xuất hóa đơn và hoàn tác quy trình lâm sàng (syncWorkflowExecutionsAfterRevert), sau đó đồng bộ tiến độ toàn kế hoạch qua syncPlanProgressAndStatus.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO updateStageStatus(Long stageId, String statusStr) {
        TreatmentPlanStageVO stage = treatmentPlanStore.findStageById(stageId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy giai đoạn với ID: " + stageId));

        if (stage.getPlan() != null && stage.getPlan().getStatus() == TreatmentPlanStatus.CANCELLED) {
            throw new IllegalStateException("Kế hoạch điều trị đã hủy, không thể cập nhật trạng thái giai đoạn.");
        }

        TreatmentPlanStageStatus newStatus = TreatmentPlanStageStatus.valueOf(statusStr.toUpperCase());
        stage.setStatus(newStatus);

        LocalDateTime now = LocalDateTime.now();
        if (newStatus == TreatmentPlanStageStatus.COMPLETED) {
            stage.setCompletedAt(now);
            if (stage.getItems() != null) {
                for (TreatmentPlanItem it : stage.getItems()) {
                    it.setStatus(TreatmentPlanItemStatus.COMPLETED);
                    it.setCompletedAt(now);
                }
            }
        } else if (newStatus == TreatmentPlanStageStatus.IN_PROGRESS) {
            if (stage.getCompletedAt() == null) {
                stage.setCompletedAt(now);
            }
            if (stage.getItems() != null) {
                for (TreatmentPlanItem it : stage.getItems()) {
                    if (it.getStatus() == TreatmentPlanItemStatus.PLANNED) {
                        it.setStatus(TreatmentPlanItemStatus.IN_PROGRESS);
                    }
                }
            }
        } else if (newStatus == TreatmentPlanStageStatus.PENDING) {
            if (stage.getItems() != null) {
                for (TreatmentPlanItem it : stage.getItems()) {
                    if (it.getPlanItemId() != null) {
                        List<PerformedService> activeServices = performedServiceRepository
                                .findByPlanItem_PlanItemIdAndStatusNot(it.getPlanItemId(), PerformedServiceStatus.CANCELLED);
                        for (PerformedService ps : activeServices) {
                            com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                                    ps.getVisit(),
                                    "Bệnh án lâm sàng đã khóa/hủy, không thể đặt lại trạng thái giai đoạn phác đồ");
                            if (performedServiceService != null && ps.getPerformedId() != null) {
                                performedServiceService.cancelPerformedService(ps.getPerformedId());
                            } else {
                                if (invoiceItemRepository != null && ps.getPerformedId() != null
                                        && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(ps.getPerformedId())) {
                                    throw new IllegalStateException(
                                            "Giai đoạn này có bước thủ thuật đã được lập hóa đơn viện phí, không thể hoàn tác về Chưa thực hiện!");
                                }
                                ps.setStatus(PerformedServiceStatus.CANCELLED);
                                performedServiceRepository.save(ps);
                            }
                        }
                    }
                }
                for (TreatmentPlanItem it : stage.getItems()) {
                    it.setStatus(TreatmentPlanItemStatus.PLANNED);
                    it.setCompletedAt(null);
                }
            }
            stage.setCompletedAt(null);
            treatmentPlanStore.saveStage(stage);
            syncWorkflowExecutionsAfterRevert(stage, null);
        }

        treatmentPlanStore.saveStage(stage);

        if (stage.getPlan() != null) {
            return syncPlanProgressAndStatus(stage.getPlan().getPlanId());
        }
        syncWorkflowExecutionsForStage(stage, null);
        return null;
    }

    /**
     * [Chức năng]: Cập nhật trạng thái từng bước thủ thuật trong kế hoạch điều trị và tự động tính lại trạng thái giai đoạn, phác đồ và quy trình lâm sàng.
     * [Mục đích]: Chặn thao tác nếu phác đồ đã hủy; khi chuyển về PLANNED hoặc CANCELLED sẽ kiểm tra bất biến EMR, hủy dịch vụ thực hiện liên kết (chặn nếu đã xuất hóa đơn) và gọi syncWorkflowExecutionsAfterRevert; sau đó cập nhật trạng thái giai đoạn cha và đồng bộ toàn kế hoạch qua syncPlanProgressAndStatus.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO updateItemStatus(Long planItemId, String statusStr) {
        TreatmentPlanItem item = treatmentPlanItemRepository.findById(planItemId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thủ thuật với ID: " + planItemId));

        TreatmentPlan parentPlan = item.getPlan() != null
                ? item.getPlan()
                : (item.getStage() != null ? item.getStage().getPlan() : null);
        if (parentPlan != null && parentPlan.getStatus() == TreatmentPlanStatus.CANCELLED) {
            throw new IllegalStateException("Kế hoạch điều trị đã hủy, không thể cập nhật trạng thái bước thủ thuật.");
        }

        TreatmentPlanItemStatus newStatus = TreatmentPlanItemStatus.valueOf(statusStr.toUpperCase());
        if (newStatus == TreatmentPlanItemStatus.PLANNED || newStatus == TreatmentPlanItemStatus.CANCELLED) {
            List<PerformedService> activeServices = performedServiceRepository.findByPlanItem_PlanItemIdAndStatusNot(
                    planItemId, PerformedServiceStatus.CANCELLED);
            for (PerformedService ps : activeServices) {
                com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                        ps.getVisit(),
                        "Bệnh án lâm sàng đã khóa/hủy, không thể hoàn tác bước thủ thuật phác đồ");
                if (performedServiceService != null && ps.getPerformedId() != null) {
                    performedServiceService.cancelPerformedService(ps.getPerformedId());
                } else {
                    boolean isBilled = invoiceItemRepository != null && ps.getPerformedId() != null
                            && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(ps.getPerformedId());
                    if (isBilled) {
                        throw new IllegalStateException("Bước thủ thuật này đã được lập hóa đơn viện phí, không thể hoàn tác!");
                    }
                    ps.setStatus(PerformedServiceStatus.CANCELLED);
                    performedServiceRepository.save(ps);
                }
            }
        }
        item.setStatus(newStatus);
        LocalDateTime now = LocalDateTime.now();
        if (newStatus == TreatmentPlanItemStatus.COMPLETED) {
            item.setCompletedAt(now);
        } else {
            item.setCompletedAt(null);
        }
        treatmentPlanItemRepository.save(item);

        TreatmentPlanStageVO stage = item.getStage();
        if (stage == null && parentPlan != null) {
            parentPlan.getStages();
            stage = item.getStage();
        }
        if (stage != null) {
            List<TreatmentPlanItem> items = stage.getItems();
            boolean allCompleted = items != null && !items.isEmpty() && items.stream().allMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED);
            boolean anyActive = items != null && items.stream().anyMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED || i.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS);

            if (allCompleted) {
                stage.setStatus(TreatmentPlanStageStatus.COMPLETED);
                if (stage.getCompletedAt() == null) stage.setCompletedAt(now);
            } else if (anyActive) {
                stage.setStatus(TreatmentPlanStageStatus.IN_PROGRESS);
                stage.setCompletedAt(null);
            } else {
                stage.setStatus(TreatmentPlanStageStatus.PENDING);
                stage.setCompletedAt(null);
            }
            treatmentPlanStore.saveStage(stage);
        }

        if (newStatus == TreatmentPlanItemStatus.PLANNED || newStatus == TreatmentPlanItemStatus.CANCELLED) {
            syncWorkflowExecutionsAfterRevert(stage, item);
        }

        if (stage != null && stage.getPlan() != null) {
            return syncPlanProgressAndStatus(stage.getPlan().getPlanId());
        }
        if (parentPlan != null && parentPlan.getPlanId() != null) {
            return syncPlanProgressAndStatus(parentPlan.getPlanId());
        }
        if (newStatus == TreatmentPlanItemStatus.COMPLETED || newStatus == TreatmentPlanItemStatus.IN_PROGRESS) {
            syncWorkflowExecutionsForStage(stage, item);
        }
        return null;
    }

    /**
     * [Chức năng]: Đồng bộ hoặc xóa/đặt lại phiên thực thi quy trình lâm sàng (FT43) khi hoàn tác bước hoặc giai đoạn kế hoạch điều trị về chưa thực hiện.
     * [Mục đích]: Giữ tiến độ giữa tab Kế hoạch điều trị và tab Quy trình điều trị luôn khớp 100%: nếu không còn bước nào hoàn thành/đang làm thì xóa WorkflowExecution và các bước ad-hoc; nếu còn thì đưa các bước bị hoàn tác về PENDING và cập nhật bước hiện tại (currentStep) của phiên quy trình.
     */
    private void syncWorkflowExecutionsAfterRevert(TreatmentPlanStageVO stage, TreatmentPlanItem targetItem) {
        if (workflowExecutionRepository == null) {
            return;
        }
        Long targetServiceId = (targetItem != null && targetItem.getService() != null)
                ? targetItem.getService().getServiceId()
                : null;
        Long targetItemId = targetItem != null ? targetItem.getPlanItemId() : null;

        Map<Long, PerformedService> matchedExecs = new LinkedHashMap<>();
        if (targetItemId != null) {
            for (PerformedService ex : workflowExecutionRepository.findByPlanItemId(targetItemId)) {
                if (ex.getPerformedId() != null) {
                    matchedExecs.put(ex.getPerformedId(), ex);
                }
            }
        }
        if (stage != null && stage.getStageId() != null) {
            for (PerformedService ex : workflowExecutionRepository.findByPlanStageId(stage.getStageId())) {
                if (ex.getPerformedId() == null) {
                    continue;
                }
                if (targetServiceId != null) {
                    Long exServiceId = ex.getService() != null ? ex.getService().getServiceId() : null;
                    boolean sameItem = ex.getPlanItem() != null && Objects.equals(ex.getPlanItem().getPlanItemId(), targetItemId);
                    if (!sameItem && exServiceId != null && !Objects.equals(exServiceId, targetServiceId)) {
                        continue;
                    }
                }
                matchedExecs.put(ex.getPerformedId(), ex);
            }
        }

        if (matchedExecs.isEmpty()) {
            return;
        }

        for (PerformedService ex : matchedExecs.values()) {
            var wf = ex.executionAndResultOrCreate().workflowOrCreate();
            Long exStageId = wf.getPlanStageId() != null
                    ? wf.getPlanStageId()
                    : (stage != null ? stage.getStageId()
                    : (ex.getPlanItem() != null && ex.getPlanItem().getStage() != null ? ex.getPlanItem().getStage().getStageId() : null));
            Long exServiceId = ex.getService() != null ? ex.getService().getServiceId() : targetServiceId;

            List<TreatmentPlanItem> stageServiceItems = new ArrayList<>();
            if (exStageId != null) {
                for (TreatmentPlanItem it : treatmentPlanStore.findItemsByStageId(exStageId)) {
                    if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED) {
                        continue;
                    }
                    if (exServiceId == null || (it.getService() != null && Objects.equals(it.getService().getServiceId(), exServiceId))) {
                        stageServiceItems.add(it);
                    }
                }
                stageServiceItems.sort(Comparator.comparing(TreatmentPlanItem::getPlanItemId));
            } else if (ex.getPlanItem() != null && ex.getPlanItem().getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                stageServiceItems.add(ex.getPlanItem());
            } else if (targetItem != null && targetItem.getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                stageServiceItems.add(targetItem);
            }

            long completedItemCount = stageServiceItems.stream()
                    .filter(it -> it.getStatus() == TreatmentPlanItemStatus.COMPLETED)
                    .count();
            long inProgressItemCount = stageServiceItems.stream()
                    .filter(it -> it.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS)
                    .count();

            if (completedItemCount == 0 && inProgressItemCount == 0) {
                workflowExecutionRepository.delete(ex);
                continue;
            }

            List<com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO> stepExecs = new ArrayList<>(wf.getSteps());
            stepExecs.sort(Comparator.comparingInt(se -> se.getStepOrder() != null
                    ? se.getStepOrder()
                    : (se.getSequenceOrder() != null ? se.getSequenceOrder() : 999)));

            List<com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO> templateSteps = stepExecs.stream()
                    .filter(se -> se.getAdhocExecutionId() == null)
                    .toList();

            Map<Long, TreatmentPlanItem> matchedByStepExecId = mapPlanItemsToTemplateStepsForSync(stageServiceItems, templateSteps);
            LocalDateTime now = LocalDateTime.now();
            for (var se : templateSteps) {
                TreatmentPlanItem matchedItem = se.getStepExecutionId() != null
                        ? matchedByStepExecId.get(se.getStepExecutionId())
                        : null;
                if (matchedItem != null && matchedItem.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                    if (se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED
                            && se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.SKIPPED) {
                        LocalDateTime doneAt = matchedItem.getCompletedAt() != null ? matchedItem.getCompletedAt() : now;
                        se.setStatus(com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED);
                        if (se.getStartedAt() == null) se.setStartedAt(doneAt);
                        se.setCompletedAt(doneAt);
                        if (se.getResultNote() == null || se.getResultNote().isBlank()) {
                            se.setResultNote("Đã hoàn thành nhanh từ Kế hoạch điều trị");
                        }
                    }
                } else {
                    se.setStatus(com.cvdcms.entity.enums.WorkflowStepExecutionStatus.PENDING);
                    se.setStartedAt(null);
                    se.setCompletedAt(null);
                    se.setApprovedBy(null);
                    se.setApprovedAt(null);
                }
            }

            var firstOpen = stepExecs.stream()
                    .filter(se -> se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED
                            && se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.SKIPPED)
                    .findFirst()
                    .orElse(null);

            TreatmentPlanItem nextOpenItem = stageServiceItems.stream()
                    .filter(it -> it.getStatus() != TreatmentPlanItemStatus.COMPLETED)
                    .findFirst()
                    .orElse(null);
            if (nextOpenItem != null) {
                ex.setPlanItem(nextOpenItem);
            }
            wf.setStatus(com.cvdcms.entity.enums.WorkflowExecutionStatus.IN_PROGRESS);
            wf.setCompletedAt(null);
            wf.setCurrentStepId(firstOpen != null ? firstOpen.getStepId() : null);
            wf.setCurrentStepName(firstOpen != null ? firstOpen.getStepName() : null);
            workflowExecutionRepository.save(ex);
        }
    }

    /**
     * [Chức năng]: Tính toán lại và đồng bộ trạng thái tất cả các giai đoạn, trạng thái tổng của kế hoạch điều trị và các quy trình lâm sàng liên kết.
     * [Mục đích]: Duyệt toàn bộ giai đoạn và bước thủ thuật thuộc planId để cập nhật PENDING/IN_PROGRESS/COMPLETED cho từng giai đoạn, tự chuyển phác đồ sang COMPLETED khi xong hết hoặc IN_PROGRESS/ACCEPTED khi còn bước mở, sau đó gọi syncWorkflowExecutionsForStage và trả về DTO mới nhất.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO syncPlanProgressAndStatus(Long planId) {
        TreatmentPlan plan = treatmentPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch ID: " + planId));

        List<TreatmentPlanStageVO> stages = new ArrayList<>(plan.getStages());
        stages.sort(Comparator.comparing(TreatmentPlanStageVO::getStageOrder, Comparator.nullsLast(Comparator.naturalOrder())));
        int totalStages = stages.size();
        int completedStages = 0;
        boolean anyStageActive = false;

        for (TreatmentPlanStageVO st : stages) {
            List<TreatmentPlanItem> items = (st.getItems() != null && !st.getItems().isEmpty())
                    ? st.getItems()
                    : treatmentPlanStore.findItemsByStageId(st.getStageId());
            boolean allItemsDone = items != null && !items.isEmpty() &&
                    items.stream().allMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED);
            boolean anyItemActive = items != null &&
                    items.stream().anyMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED || i.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS);

            if (allItemsDone) {
                st.setStatus(TreatmentPlanStageStatus.COMPLETED);
                if (st.getCompletedAt() == null) st.setCompletedAt(LocalDateTime.now());
                completedStages++;
                anyStageActive = true;
            } else if (anyItemActive) {
                st.setStatus(TreatmentPlanStageStatus.IN_PROGRESS);
                st.setCompletedAt(null);
                anyStageActive = true;
            } else {
                st.setStatus(TreatmentPlanStageStatus.PENDING);
                st.setCompletedAt(null);
            }
        }

        if (totalStages > 0 && completedStages == totalStages) {
            plan.setStatus(TreatmentPlanStatus.COMPLETED);
        } else if (anyStageActive || completedStages > 0) {
            plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        } else {
            if (plan.getStatus() == TreatmentPlanStatus.COMPLETED || plan.getStatus() == TreatmentPlanStatus.IN_PROGRESS) {
                plan.setStatus(TreatmentPlanStatus.ACCEPTED);
            }
        }
        treatmentPlanStore.savePlan(plan);
        for (TreatmentPlanStageVO st : stages) {
            syncWorkflowExecutionsForStage(st, null);
        }
        return mapToResponseDTO(treatmentPlanRepository.findByIdWithDetails(planId).orElse(plan));
    }

    /**
     * [Chức năng]: Đồng bộ tiến độ thuận từ giai đoạn/bước kế hoạch điều trị sang các phiên thực thi quy trình lâm sàng (WorkflowExecution).
     * [Mục đích]: Ánh xạ các TreatmentPlanItem đã hoàn thành sang WorkflowStepExecution tương ứng, tự động đánh dấu COMPLETED cho bước quy trình và cập nhật trạng thái tổng (COMPLETED/PAUSED/IN_PROGRESS) cùng currentStep của WorkflowExecution.
     */
    private void syncWorkflowExecutionsForStage(TreatmentPlanStageVO stage, TreatmentPlanItem targetItem) {
        if (workflowExecutionRepository == null) {
            return;
        }
        Map<Long, PerformedService> matchedExecs = new LinkedHashMap<>();
        if (stage != null && stage.getStageId() != null) {
            for (PerformedService ex : workflowExecutionRepository.findByPlanStageId(stage.getStageId())) {
                if (ex.getPerformedId() != null) {
                    matchedExecs.put(ex.getPerformedId(), ex);
                }
            }
            for (TreatmentPlanItem it : treatmentPlanStore.findItemsByStageId(stage.getStageId())) {
                if (it.getPlanItemId() != null) {
                    for (PerformedService ex : workflowExecutionRepository.findByPlanItemId(it.getPlanItemId())) {
                        if (ex.getPerformedId() != null) {
                            matchedExecs.put(ex.getPerformedId(), ex);
                        }
                    }
                }
            }
        } else if (targetItem != null && targetItem.getPlanItemId() != null) {
            for (PerformedService ex : workflowExecutionRepository.findByPlanItemId(targetItem.getPlanItemId())) {
                if (ex.getPerformedId() != null) {
                    matchedExecs.put(ex.getPerformedId(), ex);
                }
            }
        }
        if (matchedExecs.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        for (PerformedService ex : matchedExecs.values()) {
            var wf = ex.executionAndResultOrCreate().workflowOrCreate();
            if (wf.getStatus() == com.cvdcms.entity.enums.WorkflowExecutionStatus.CANCELLED) {
                continue;
            }
            Long exStageId = wf.getPlanStageId() != null
                    ? wf.getPlanStageId()
                    : (stage != null ? stage.getStageId()
                    : (ex.getPlanItem() != null && ex.getPlanItem().getStage() != null ? ex.getPlanItem().getStage().getStageId() : null));
            Long exServiceId = ex.getService() != null ? ex.getService().getServiceId() : null;

            List<TreatmentPlanItem> stageServiceItems = new ArrayList<>();
            if (exStageId != null) {
                for (TreatmentPlanItem it : treatmentPlanStore.findItemsByStageId(exStageId)) {
                    if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED) {
                        continue;
                    }
                    if (exServiceId == null || (it.getService() != null && Objects.equals(it.getService().getServiceId(), exServiceId))) {
                        stageServiceItems.add(it);
                    }
                }
                stageServiceItems.sort(Comparator.comparing(TreatmentPlanItem::getPlanItemId));
            } else if (ex.getPlanItem() != null && ex.getPlanItem().getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                stageServiceItems.add(ex.getPlanItem());
            } else if (targetItem != null && targetItem.getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                stageServiceItems.add(targetItem);
            }
            if (stageServiceItems.isEmpty()) {
                continue;
            }

            List<com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO> stepExecs = new ArrayList<>(wf.getSteps());
            if (stepExecs.isEmpty()) {
                continue;
            }
            stepExecs.sort(Comparator.comparingInt(se -> se.getStepOrder() != null
                    ? se.getStepOrder()
                    : (se.getSequenceOrder() != null ? se.getSequenceOrder() : 999)));
            List<com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO> templateSteps = stepExecs.stream()
                    .filter(se -> se.getAdhocExecutionId() == null)
                    .toList();

            Map<Long, TreatmentPlanItem> matchedByStepExecId = mapPlanItemsToTemplateStepsForSync(stageServiceItems, templateSteps);
            boolean stepsChanged = false;
            for (var se : templateSteps) {
                TreatmentPlanItem matchedItem = se.getStepExecutionId() != null
                        ? matchedByStepExecId.get(se.getStepExecutionId())
                        : null;
                if (matchedItem != null && matchedItem.getStatus() == TreatmentPlanItemStatus.COMPLETED
                        && se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED
                        && se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.SKIPPED) {
                    LocalDateTime doneAt = matchedItem.getCompletedAt() != null ? matchedItem.getCompletedAt() : now;
                    se.setStatus(com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED);
                    if (se.getStartedAt() == null) se.setStartedAt(doneAt);
                    se.setCompletedAt(doneAt);
                    if (se.getResultNote() == null || se.getResultNote().isBlank()) {
                        se.setResultNote("Đã hoàn thành nhanh từ Kế hoạch điều trị");
                    }
                    stepsChanged = true;
                }
            }

            var firstOpen = stepExecs.stream()
                    .filter(se -> se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.COMPLETED
                            && se.getStatus() != com.cvdcms.entity.enums.WorkflowStepExecutionStatus.SKIPPED)
                    .findFirst()
                    .orElse(null);

            if (firstOpen == null) {
                if (stepsChanged || wf.getStatus() != com.cvdcms.entity.enums.WorkflowExecutionStatus.COMPLETED || wf.getCurrentStepId() != null) {
                    wf.setStatus(com.cvdcms.entity.enums.WorkflowExecutionStatus.COMPLETED);
                    wf.setCurrentStepId(null);
                    wf.setCurrentStepName(null);
                    if (wf.getCompletedAt() == null) wf.setCompletedAt(now);
                    workflowExecutionRepository.save(ex);
                }
            } else {
                TreatmentPlanItem nextOpenItem = stageServiceItems.stream()
                        .filter(it -> it.getStatus() != TreatmentPlanItemStatus.COMPLETED)
                        .findFirst()
                        .orElse(ex.getPlanItem());
                com.cvdcms.entity.enums.WorkflowExecutionStatus expectedStatus =
                        firstOpen.getStatus() == com.cvdcms.entity.enums.WorkflowStepExecutionStatus.PAUSED
                                ? com.cvdcms.entity.enums.WorkflowExecutionStatus.PAUSED
                                : com.cvdcms.entity.enums.WorkflowExecutionStatus.IN_PROGRESS;
                Long curStepId = wf.getCurrentStepId();
                Long nextStepId = firstOpen.getStepId();
                Long curItemId = ex.getPlanItem() != null ? ex.getPlanItem().getPlanItemId() : null;
                Long nextItemId = nextOpenItem != null ? nextOpenItem.getPlanItemId() : null;

                if (stepsChanged || wf.getStatus() != expectedStatus
                        || !Objects.equals(curStepId, nextStepId)
                        || (nextItemId != null && !Objects.equals(curItemId, nextItemId))) {
                    wf.setStatus(expectedStatus);
                    wf.setCompletedAt(null);
                    wf.setCurrentStepId(nextStepId);
                    wf.setCurrentStepName(firstOpen.getStepName());
                    if (nextOpenItem != null) {
                        ex.setPlanItem(nextOpenItem);
                    }
                    workflowExecutionRepository.save(ex);
                }
            }
        }
    }

    /**
     * [Hàm hỗ trợ]: Ánh xạ danh sách bước trong kế hoạch điều trị (TreatmentPlanItem) với các bước mẫu của quy trình lâm sàng (WorkflowStepExecution) theo tên chuẩn hóa và vị trí thứ tự.
     */
    private Map<Long, TreatmentPlanItem> mapPlanItemsToTemplateStepsForSync(
            List<TreatmentPlanItem> linkedItems,
            List<com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO> templateSteps) {
        Map<Long, TreatmentPlanItem> mapping = new LinkedHashMap<>();
        if (linkedItems == null || linkedItems.isEmpty() || templateSteps == null || templateSteps.isEmpty()) {
            return mapping;
        }
        if (linkedItems.size() == 1) {
            TreatmentPlanItem single = linkedItems.get(0);
            if (single.getStatus() == TreatmentPlanItemStatus.COMPLETED || templateSteps.size() == 1) {
                for (var se : templateSteps) {
                    if (se.getStepExecutionId() != null) {
                        mapping.put(se.getStepExecutionId(), single);
                    }
                }
            }
            return mapping;
        }

        boolean[] usedStep = new boolean[templateSteps.size()];
        Set<Integer> usedItemIdx = new HashSet<>();

        for (int i = 0; i < linkedItems.size() && i < templateSteps.size(); i++) {
            String itemNorm = normalizeStepNameForSync(linkedItems.get(i).getStepName());
            String stepNorm = normalizeStepNameForSync(templateSteps.get(i).getStepName());
            if (!itemNorm.isEmpty() && itemNorm.equals(stepNorm)) {
                if (templateSteps.get(i).getStepExecutionId() != null) {
                    mapping.put(templateSteps.get(i).getStepExecutionId(), linkedItems.get(i));
                }
                usedStep[i] = true;
                usedItemIdx.add(i);
            }
        }

        for (int i = 0; i < linkedItems.size(); i++) {
            if (usedItemIdx.contains(i)) continue;
            String itemNorm = normalizeStepNameForSync(linkedItems.get(i).getStepName());
            if (itemNorm.isEmpty()) continue;
            for (int j = 0; j < templateSteps.size(); j++) {
                if (usedStep[j]) continue;
                String stepNorm = normalizeStepNameForSync(templateSteps.get(j).getStepName());
                if (itemNorm.equals(stepNorm)) {
                    if (templateSteps.get(j).getStepExecutionId() != null) {
                        mapping.put(templateSteps.get(j).getStepExecutionId(), linkedItems.get(i));
                    }
                    usedStep[j] = true;
                    usedItemIdx.add(i);
                    break;
                }
            }
        }

        for (int i = 0; i < linkedItems.size() && i < templateSteps.size(); i++) {
            if (!usedItemIdx.contains(i) && !usedStep[i]) {
                if (templateSteps.get(i).getStepExecutionId() != null) {
                    mapping.put(templateSteps.get(i).getStepExecutionId(), linkedItems.get(i));
                }
                usedStep[i] = true;
                usedItemIdx.add(i);
            }
        }
        return mapping;
    }

    /**
     * [Hàm hỗ trợ]: Chuẩn hóa tên bước thủ thuật (bỏ dấu tiếng Việt, chuyển chữ thường, xóa khoảng trắng thừa) phục vụ so khớp đồng bộ kế hoạch - quy trình.
     */
    private String normalizeStepNameForSync(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'd')
                .trim().toLowerCase(Locale.ROOT);
    }

    /**
     * [Hàm hỗ trợ]: Chuyển đổi entity TreatmentPlan sang TreatmentPlanResponseDTO đầy đủ gồm tiến độ phần trăm, các giai đoạn, bước thủ thuật, tổng đã thu, số tiền còn lại, đợt thanh toán kế tiếp và danh sách lịch trả góp.
     */
    private TreatmentPlanResponseDTO mapToResponseDTO(TreatmentPlan p) {
        PatientProfile patient = p.getPatientProfile();
        Branch branch = p.getBranch();
        StaffProfile doctor = p.getDoctor();
        Visit visit = p.getVisit();

        int totalStages = (p.getStages() != null) ? p.getStages().size() : 0;
        int completedStages = 0;
        int totalItems = 0;
        int completedItems = 0;
        LocalDate minExecutedDate = null;
        LocalDate maxExecutedDate = null;

        List<TreatmentPlanStageResponseDTO> stageDTOs = new ArrayList<>();
        if (p.getStages() != null) {
            for (TreatmentPlanStageVO s : p.getStages()) {
                if (s.getStatus() == TreatmentPlanStageStatus.COMPLETED) {
                    completedStages++;
                }
                if (s.getCompletedAt() != null) {
                    LocalDate stDate = s.getCompletedAt().toLocalDate();
                    if (minExecutedDate == null || stDate.isBefore(minExecutedDate)) minExecutedDate = stDate;
                    if (maxExecutedDate == null || stDate.isAfter(maxExecutedDate)) maxExecutedDate = stDate;
                }

                BigDecimal stageTotalCost = BigDecimal.ZERO;
                List<TreatmentPlanItemResponseDTO> itemDTOs = new ArrayList<>();
                if (s.getItems() != null) {
                    for (TreatmentPlanItem it : s.getItems()) {
                        totalItems++;
                        if (it.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                            completedItems++;
                        }
                        com.cvdcms.entity.Service svc = it.getService();
                        BigDecimal estPrice = it.getEstimatedPrice() != null
                                ? it.getEstimatedPrice()
                                : (svc != null && svc.getBasePrice() != null ? svc.getBasePrice() : BigDecimal.ZERO);
                        BigDecimal qtyVal = it.getQuantity() != null ? it.getQuantity() : BigDecimal.ONE;
                        BigDecimal itemTotal = estPrice.multiply(qtyVal);
                        stageTotalCost = stageTotalCost.add(itemTotal);

                        int estMins = (svc != null && svc.getEstimatedDurationMinutes() != null && svc.getEstimatedDurationMinutes() > 0)
                                ? svc.getEstimatedDurationMinutes()
                                : ((svc != null && svc.getProcedureDurationMinutes() != null && svc.getProcedureDurationMinutes() > 0)
                                        ? svc.getProcedureDurationMinutes()
                                        : 30);

                        LocalDateTime itemCompletedAt = it.getCompletedAt();
                        if (itemCompletedAt == null && it.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                            if (it.getPlanItemId() != null && performedServiceRepository != null) {
                                List<PerformedService> doneServices = performedServiceRepository
                                        .findByPlanItem_PlanItemIdAndStatusNot(it.getPlanItemId(), PerformedServiceStatus.CANCELLED);
                                if (doneServices != null) {
                                    itemCompletedAt = doneServices.stream()
                                            .map(PerformedService::getCompletedAt)
                                            .filter(Objects::nonNull)
                                            .max(LocalDateTime::compareTo)
                                            .orElse(null);
                                }
                            }
                            if (itemCompletedAt == null) {
                                itemCompletedAt = s.getCompletedAt();
                            }
                        }
                        if (itemCompletedAt != null) {
                            LocalDate itemDate = itemCompletedAt.toLocalDate();
                            if (minExecutedDate == null || itemDate.isBefore(minExecutedDate)) minExecutedDate = itemDate;
                            if (maxExecutedDate == null || itemDate.isAfter(maxExecutedDate)) maxExecutedDate = itemDate;
                        }

                        itemDTOs.add(TreatmentPlanItemResponseDTO.builder()
                                .planItemId(it.getPlanItemId())
                                .serviceId(svc != null ? svc.getServiceId() : null)
                                .serviceCode(svc != null ? svc.getServiceCode() : null)
                                .serviceName(svc != null ? svc.getServiceName() : "Dịch vụ nha khoa")
                                .stepName(it.getStepName() != null && !it.getStepName().isBlank() ? it.getStepName() : (svc != null ? svc.getServiceName() : "Bước thủ thuật"))
                                .categoryName(svc != null && svc.getCategory() != null ? svc.getCategory().getCategoryName() : null)
                                .unit(svc != null ? svc.getUnit() : "Lần")
                                .toothNumbers(it.getToothNumbers())
                                .quantity(qtyVal)
                                .estimatedPrice(estPrice)
                                .totalPrice(itemTotal)
                                .status(it.getStatus() != null ? it.getStatus().name() : "PLANNED")
                                .statusBadgeClass(getItemStatusBadgeClass(it.getStatus()))
                                .statusDisplayName(getItemStatusDisplayName(it.getStatus()))
                                .completedAt(itemCompletedAt != null ? itemCompletedAt.format(DATE_TIME_FORMATTER) : null)
                                .estimatedDurationMinutes(estMins)
                                .allowSameVisit(svc == null || !Boolean.FALSE.equals(svc.getAllowSameVisit()))
                                .isParaclinical(svc != null && Boolean.TRUE.equals(svc.getIsParaclinical()))
                                .requiresWorkflow(svc != null && svc.requiresStepByStepWorkflow())
                                .requiresTooth(svc != null && Boolean.TRUE.equals(svc.getRequiresTooth()))
                                .build());
                    }
                }

                LocalDate stageExpectedEnd = s.getExpectedEndDate();
                if (stageExpectedEnd == null && p.getExpectedEndDate() != null) {
                    stageExpectedEnd = p.getExpectedEndDate();
                }
                String stageExpectedEndStr = stageExpectedEnd != null ? stageExpectedEnd.format(DATE_FORMATTER) : null;

                stageDTOs.add(TreatmentPlanStageResponseDTO.builder()
                        .stageId(s.getStageId())
                        .stageOrder(s.getStageOrder())
                        .stageName(s.getStageName())
                        .description(s.getDescription())
                        .status(s.getStatus() != null ? s.getStatus().name() : "PENDING")
                        .statusBadgeClass(getStageStatusBadgeClass(s.getStatus()))
                        .statusDisplayName(getStageStatusDisplayName(s.getStatus()))
                        .completedAt(s.getCompletedAt() != null ? s.getCompletedAt().format(DATE_TIME_FORMATTER) : null)
                        .expectedEndDate(stageExpectedEndStr)
                        .stageTotalCost(stageTotalCost)
                        .items(itemDTOs)
                        .build());
            }
        }

        int progressPercent = 0;
        if (totalItems > 0) {
            progressPercent = (completedItems * 100) / totalItems;
        } else if (totalStages > 0) {
            progressPercent = (completedStages * 100) / totalStages;
        }
        TreatmentPlanStatus planStatus = p.getStatus() != null ? p.getStatus() : TreatmentPlanStatus.DRAFT;

        LocalDate actualStart = minExecutedDate != null ? minExecutedDate : p.getStartDate();
        String executionPeriodDisplay;
        if (planStatus == TreatmentPlanStatus.COMPLETED) {
            LocalDate actualEnd = maxExecutedDate != null ? maxExecutedDate : actualStart;
            executionPeriodDisplay = (actualStart != null && actualEnd != null)
                    ? (actualStart.format(DATE_FORMATTER) + " \u2192 " + actualEnd.format(DATE_FORMATTER))
                    : "\u0110\u00e3 ho\u00e0n th\u00e0nh";
        } else if (planStatus == TreatmentPlanStatus.CANCELLED) {
            executionPeriodDisplay = minExecutedDate != null
                    ? (minExecutedDate.format(DATE_FORMATTER) + " \u2192 \u0110\u00e3 h\u1ee7y")
                    : "\u0110\u00e3 h\u1ee7y";
        } else if (planStatus == TreatmentPlanStatus.IN_PROGRESS || minExecutedDate != null || completedItems > 0) {
            executionPeriodDisplay = (actualStart != null ? actualStart.format(DATE_FORMATTER) : "---")
                    + " \u2192 \u0110ang th\u1ef1c hi\u1ec7n";
        } else {
            executionPeriodDisplay = "Ch\u01b0a th\u1ef1c hi\u1ec7n";
        }

        List<TreatmentPlanInstallmentDTO> installmentDTOs = new ArrayList<>();
        TreatmentPlanInstallmentDTO nextInstDTO = null;
        if (p.getInstallments() != null) {
            for (TreatmentPlanInstallmentVO inst : p.getInstallments()) {
                TreatmentPlanInstallmentDTO instDTO = mapInstallmentToDTO(inst, p);
                installmentDTOs.add(instDTO);
                if (nextInstDTO == null && (inst.getStatus() == com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PENDING
                        || inst.getStatus() == com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PARTIAL
                        || inst.getStatus() == com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.OVERDUE)) {
                    nextInstDTO = instDTO;
                }
            }
        }

        BigDecimal totalPaid = p.getTotalPaidAmount() != null ? p.getTotalPaidAmount() : BigDecimal.ZERO;
        BigDecimal estCost = p.getEstimatedCost();
        BigDecimal remainingCost = planStatus == TreatmentPlanStatus.CANCELLED
                ? BigDecimal.ZERO
                : estCost.subtract(totalPaid);
        if (remainingCost.compareTo(BigDecimal.ZERO) < 0) remainingCost = BigDecimal.ZERO;

        return TreatmentPlanResponseDTO.builder()
                .planId(p.getPlanId())
                .planCode(p.getPlanCode())
                .patientId(patient != null ? patient.getProfileId() : null)
                .patientCode(patient != null ? patient.getPatientCode() : null)
                .patientName(patient != null ? patient.getFullName() : null)
                .phoneNumber(patient != null ? patient.getPhoneNumber() : null)
                .branchId(branch != null ? branch.getBranchId() : null)
                .branchName(branch != null ? branch.getBranchName() : null)
                .visitId(visit != null ? visit.getVisitId() : null)
                .visitCode(visit != null ? visit.getVisitCode() : null)
                .visitCheckInDate(visit != null && visit.getCheckInAt() != null ? visit.getCheckInAt().format(DATE_FORMATTER) : null)
                .doctorId(doctor != null ? doctor.getStaffId() : null)
                .doctorName(doctor != null ? doctor.getFullName() : null)
                .planName(p.getPlanName())
                .diagnosisText(extractDiagnosisFromNotes(p.getNotes()))
                .totalEstimatedCost(p.getTotalEstimatedCost())
                .finalEstimatedCost(p.getFinalEstimatedCost())
                .status(planStatus.name())
                .statusBadgeClass(getPlanStatusBadgeClass(planStatus))
                .statusDisplayName(getPlanStatusDisplayName(planStatus))
                .startDate(p.getStartDate() != null ? p.getStartDate().format(DATE_FORMATTER) : null)
                .expectedEndDate(p.getExpectedEndDate() != null ? p.getExpectedEndDate().format(DATE_FORMATTER) : null)
                .executionPeriodDisplay(executionPeriodDisplay)
                .notes(p.getNotes())
                .sentToAccounting(Boolean.TRUE.equals(p.getSentToAccounting()))
                .sentToAccountingAt(p.getSentToAccountingAt() != null ? p.getSentToAccountingAt().format(DATE_TIME_FORMATTER) : null)
                .createdAt(p.getCreatedAt() != null ? p.getCreatedAt().format(DATE_TIME_FORMATTER) : null)
                .totalStages(totalStages)
                .completedStages(completedStages)
                .totalItems(totalItems)
                .completedItems(completedItems)
                .progressPercent(progressPercent)
                .isInstallment(Boolean.TRUE.equals(p.getIsInstallment()))
                .totalPaidAmount(totalPaid)
                .remainingCost(remainingCost)
                .nextInstallment(nextInstDTO)
                .installments(installmentDTOs)
                .stages(stageDTOs)
                .build();
    }

    /**
     * [Hàm hỗ trợ]: Chuyển đổi entity TreatmentPlanInstallment sang TreatmentPlanInstallmentDTO gồm thông tin bệnh nhân, chi nhánh, số tiền dự kiến, đã thu, còn lại và trạng thái nhắc hẹn.
     */
    private TreatmentPlanInstallmentDTO mapInstallmentToDTO(TreatmentPlanInstallmentVO inst, TreatmentPlan plan) {
        if (inst == null) return null;
        PatientProfile pat = plan != null ? plan.getPatientProfile() : null;
        Branch branch = plan != null ? plan.getBranch() : null;
        BigDecimal expected = inst.getExpectedAmount() != null ? inst.getExpectedAmount() : BigDecimal.ZERO;
        BigDecimal paid = inst.getPaidAmount() != null ? inst.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal remaining = expected.subtract(paid);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;

        return TreatmentPlanInstallmentDTO.builder()
                .installmentId(inst.getInstallmentId())
                .planId(plan != null ? plan.getPlanId() : null)
                .planCode(plan != null ? plan.getPlanCode() : null)
                .planName(plan != null ? plan.getPlanName() : null)
                .patientId(pat != null ? pat.getProfileId() : null)
                .patientCode(pat != null ? pat.getPatientCode() : null)
                .patientName(pat != null ? pat.getFullName() : null)
                .patientPhone(pat != null ? pat.getPhoneNumber() : null)
                .branchId(branch != null ? branch.getBranchId() : null)
                .branchName(branch != null ? branch.getBranchName() : null)
                .installmentOrder(inst.getInstallmentOrder())
                .phaseName(inst.getPhaseName())
                .expectedDate(inst.getExpectedDate() != null ? inst.getExpectedDate().format(DATE_FORMATTER) : null)
                .expectedDateRaw(inst.getExpectedDate() != null ? inst.getExpectedDate().toString() : null)
                .expectedAmount(expected)
                .paidAmount(paid)
                .remainingAmount(remaining)
                .status(inst.getStatus() != null ? inst.getStatus().name() : "PENDING")
                .statusDisplayName(inst.getStatus() != null ? inst.getStatus().getDisplayName() : "Chưa thanh toán")
                .statusBadgeClass(inst.getStatus() != null ? inst.getStatus().getBadgeClass() : "badge bg-secondary")
                .notes(inst.getNotes())
                .reminded(Boolean.TRUE.equals(inst.getReminded()))
                .remindedAt(inst.getRemindedAt() != null ? inst.getRemindedAt().format(DATE_TIME_FORMATTER) : null)
                .build();
    }

    /**
     * [Chức năng]: Lấy danh sách tất cả các đợt thanh toán trả góp của một kế hoạch điều trị.
     * [Mục đích]: Truy vấn TreatmentPlan theo planId và ánh xạ từng TreatmentPlanInstallment sang TreatmentPlanInstallmentDTO.
     */
    @Override
    @Transactional(readOnly = true)
    public List<TreatmentPlanInstallmentDTO> getPlanInstallments(Long planId) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));
        return plan.getInstallments().stream()
                .map(inst -> mapInstallmentToDTO(inst, plan))
                .collect(Collectors.toList());
    }

    /**
     * [Chức năng]: Thiết lập hoặc cập nhật lịch chia đợt thanh toán trả góp cho kế hoạch điều trị.
     * [Mục đích]: Khóa không cho chỉnh sửa nếu phác đồ đã phát sinh thanh toán (totalPaidAmount > 0) hoặc đã tất toán, yêu cầu ít nhất 1 đợt thanh toán, sau đó gọi applyInstallmentSchedule để bật cờ isInstallment, kiểm tra trần tổng chi phí và lưu lịch trả góp vào CSDL.
     */
     @Override
    @Transactional
    public TreatmentPlanResponseDTO saveInstallments(Long planId, List<TreatmentPlanInstallmentDTO> installmentDTOs) {
        TreatmentPlan plan = treatmentPlanRepository.findByIdWithDetails(planId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));
        BigDecimal currentPaid = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
        if (currentPaid.compareTo(BigDecimal.ZERO) > 0 || plan.isFullyPaid()) {
            throw new IllegalStateException("Kế hoạch điều trị đã phát sinh thanh toán hoặc đã tất toán, lộ trình chia đợt đã được khóa cứng!");
        }
        if (installmentDTOs == null || installmentDTOs.isEmpty()) {
            throw new IllegalArgumentException("Lộ trình chia đợt phải có ít nhất 1 đợt thanh toán!");
        }
        applyInstallmentSchedule(plan, installmentDTOs, true);
        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        return mapToResponseDTO(saved);
    }

    /**
     * [Chức năng]: Ghi nhận nhanh khoản thu trả góp theo số tiền (dạng đơn giản không hạch toán sổ cái Payment, dùng cho gọi nội bộ/tương thích).
     * [Mục đích]: Tạo InstallmentPaymentRequestDTO mặc định phương thức CASH và ủy quyền cho recordInstallmentPaymentInternal với cờ recordAccountingLedger = false để cập nhật totalPaidAmount và phân bổ đợt thanh toán.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO recordInstallmentPayment(Long planId, BigDecimal amount, Long invoiceId) {
        InstallmentPaymentRequestDTO req = new InstallmentPaymentRequestDTO();
        req.setPlanId(planId);
        req.setAmount(amount);
        req.setPaymentMethod(com.cvdcms.entity.enums.PaymentMethod.CASH);
        return recordInstallmentPaymentInternal(planId, req, null, false);
    }

    /**
     * [Chức năng]: Ghi nhận giao dịch thu tiền theo đợt trả góp đầy đủ có hạch toán sổ cái thanh toán (Payment) và kiểm tra quyền thu ngân.
     * [Mục đích]: Ủy quyền cho recordInstallmentPaymentInternal bật hạch toán bảng payments (khi paymentRepository khả dụng) theo tài khoản thu ngân cashierUserId.
     */
    @Override
    @Transactional
    public TreatmentPlanResponseDTO recordInstallmentPayment(Long planId, InstallmentPaymentRequestDTO request, Long cashierUserId) {
        return recordInstallmentPaymentInternal(planId, request, cashierUserId, financialTransactionRepository != null);
    }

    /**
     * [Chức năng]: Xử lý lõi nghiệp vụ thu tiền theo đợt cho kế hoạch điều trị trả góp (linh hoạt số tiền, đảm bảo an toàn đồng thời và hạch toán kế toán).
     * [Mục đích]: Khóa bi quan TreatmentPlan (findByIdForUpdate), chặn kế hoạch đã hủy, xác thực thu ngân có quyền PAYMENT_COLLECT và thuộc chi nhánh, kiểm tra chống trùng giao dịch theo idempotencyKey/transactionRef, chặn thu vượt số tiền còn lại; nếu hạch toán sổ cái thì trừ ví cọc (có khóa bi quan PatientProfile nếu dùng DEPOSIT_WALLET), gắn snapshot tài khoản ngân hàng (nếu BANK_TRANSFER), lưu Payment, cộng điểm thưởng qua LoyaltyService (trừ ví cọc), cộng dồn totalPaidAmount và phân bổ tự động sang các đợt trả góp qua recalculateInstallmentsInternal.
     */
    private TreatmentPlanResponseDTO recordInstallmentPaymentInternal(
            Long planId,
            InstallmentPaymentRequestDTO request,
            Long cashierUserId,
            boolean recordAccountingLedger) {
        if (request == null || request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền thanh toán phải lớn hơn 0!");
        }
        BigDecimal amount = request.getAmount();
        com.cvdcms.entity.enums.PaymentMethod paymentMethod = request.getPaymentMethod() != null
                ? request.getPaymentMethod() : com.cvdcms.entity.enums.PaymentMethod.CASH;


        TreatmentPlan plan = treatmentPlanRepository.findByIdForUpdate(planId)
                .or(() -> treatmentPlanRepository.findByIdWithDetails(planId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kế hoạch điều trị."));
        if (plan.getStatus() == TreatmentPlanStatus.CANCELLED) {
            throw new IllegalStateException("Không thể thu tiền cho kế hoạch điều trị đã bị hủy.");
        }

        Branch branch = plan.getBranch();
        PatientProfile patient = plan.getPatientProfile();

        StaffProfile cashier = null;
        if (recordAccountingLedger) {
            cashier = validateInstallmentCashier(cashierUserId, branch != null ? branch.getBranchId() : null);
        }

        String idempotencyKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim() : null;
        String transactionRef = (request.getTransactionRef() != null && !request.getTransactionRef().isBlank())
                ? request.getTransactionRef().trim() : null;

        if (recordAccountingLedger && idempotencyKey != null) {
            Optional<FinancialTransaction> existingOpt = financialTransactionRepository.findByIdempotencyKeyNative(
                    List.of(com.cvdcms.entity.enums.FinancialTxCategory.PATIENT_PAYMENT.name(),
                            com.cvdcms.entity.enums.FinancialTxCategory.PATIENT_DEPOSIT.name()),
                    idempotencyKey);
            if (existingOpt != null && existingOpt.isPresent()) {
                FinancialTransaction existing = existingOpt.get();
                boolean matches = existing.getInvoice() == null
                        && existing.getPaymentType() == com.cvdcms.entity.enums.PaymentType.PAYMENT
                        && existing.getPaymentMethod() == paymentMethod
                        && existing.getAmount() != null && existing.getAmount().compareTo(amount) == 0
                        && (patient == null || (existing.getPatientProfile() != null && existing.getPatientProfile().getProfileId().equals(patient.getProfileId())))
                        && (branch == null || (existing.getBranch() != null && existing.getBranch().getBranchId().equals(branch.getBranchId())))
                        && (plan.getPlanCode() == null || (existing.getNotes() != null && existing.getNotes().contains(plan.getPlanCode())));
                if (matches) {
                    return mapToResponseDTO(plan);
                }
                throw new IllegalStateException("Khóa giao dịch (" + idempotencyKey + ") đã được sử dụng cho giao dịch khác.");
            }
        }

        if (recordAccountingLedger && transactionRef != null) {
            Optional<FinancialTransaction> existingRefOpt = financialTransactionRepository.findByTransactionRefNative(transactionRef);
            if (existingRefOpt != null && existingRefOpt.isPresent()) {
                FinancialTransaction existing = existingRefOpt.get();
                boolean matches = existing.getInvoice() == null
                        && existing.getPaymentType() == com.cvdcms.entity.enums.PaymentType.PAYMENT
                        && existing.getAmount() != null && existing.getAmount().compareTo(amount) == 0
                        && (patient == null || (existing.getPatientProfile() != null && existing.getPatientProfile().getProfileId().equals(patient.getProfileId())))
                        && (branch == null || (existing.getBranch() != null && existing.getBranch().getBranchId().equals(branch.getBranchId())))
                        && (plan.getPlanCode() == null || (existing.getNotes() != null && existing.getNotes().contains(plan.getPlanCode())));
                if (matches) {
                    return mapToResponseDTO(plan);
                }
                throw new IllegalStateException("Mã tham chiếu giao dịch (" + transactionRef + ") đã được sử dụng cho giao dịch khác.");
            }
        }
        BigDecimal estimatedCost = plan.getEstimatedCost() != null ? plan.getEstimatedCost() : BigDecimal.ZERO;
        BigDecimal currentPaid = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
        BigDecimal remainingCost = estimatedCost.subtract(currentPaid);
        if (remainingCost.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Kế hoạch điều trị này đã thu đủ, không thể thu thêm!");
        }
        if (amount.compareTo(remainingCost) > 0) {
            throw new IllegalArgumentException(String.format(
                    "Số tiền thu (%,.0f đ) vượt quá số tiền còn lại cần thu (%,.0f đ)!",
                    amount, remainingCost));
        }

        if (recordAccountingLedger) {
            if (patient == null || branch == null) {
                throw new IllegalStateException("Kế hoạch điều trị thiếu thông tin bệnh nhân hoặc chi nhánh.");
            }
            PatientProfile targetPatient = patient;
            if (paymentMethod == com.cvdcms.entity.enums.PaymentMethod.DEPOSIT_WALLET) {
                PatientProfile lockedPatient = patientProfileRepository.findByIdForUpdate(patient.getProfileId())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + patient.getProfileId()));
                BigDecimal depositBalance = lockedPatient.getDepositBalance() != null ? lockedPatient.getDepositBalance() : BigDecimal.ZERO;
                if (depositBalance.compareTo(amount) < 0) {
                    throw new IllegalStateException("Số dư ví tạm ứng (" + depositBalance + " đ) không đủ để thanh toán số tiền (" + amount + " đ).");
                }
                lockedPatient.setDepositBalance(depositBalance.subtract(amount));
                patientProfileRepository.save(lockedPatient);
                targetPatient = lockedPatient;
            }

            FinancialTransaction payment = new FinancialTransaction();
            payment.setDirection(com.cvdcms.entity.enums.FinancialDirection.IN);
            payment.setTxCategory(com.cvdcms.entity.enums.FinancialTxCategory.PATIENT_PAYMENT);
            payment.setStatus(com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED);
            payment.setTransactedAt(LocalDateTime.now());
            payment.setPaymentCode("TT" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            payment.setInvoice(null);
            payment.setPatientProfile(targetPatient);
            payment.setBranch(branch);
            payment.setCashier(cashier);
            if (cashier != null && cashier.getUser() != null) {
                payment.setCreatedBy(cashier.getUser());
            }
            payment.setPaymentType(com.cvdcms.entity.enums.PaymentType.PAYMENT);
            payment.setPaymentMethod(paymentMethod);
            payment.setAmount(amount);
            payment.setTransactionRef(transactionRef);
            payment.setIdempotencyKey(idempotencyKey);

            String basePrefix = "[KHDT: " + plan.getPlanCode() + "]";
            String userNotes = request.getNotes() != null ? request.getNotes().trim() : "";
            String combinedNotes = userNotes.isEmpty() ? basePrefix : (basePrefix + " " + userNotes);
            if (combinedNotes.length() > 255) {
                combinedNotes = combinedNotes.substring(0, 255);
            }
            payment.setNotes(combinedNotes);

            if (paymentMethod == com.cvdcms.entity.enums.PaymentMethod.BANK_TRANSFER && branch != null) {
                attachInstallmentBankTransferSnapshot(payment, request, branch,
                        (plan.getPlanCode() != null ? plan.getPlanCode() : "KHDT") + " TT ");
            }

            FinancialTransaction savedPayment = financialTransactionRepository.save(payment);
            if (savedPayment == null) {
                savedPayment = payment;
            }
            if (loyaltyService != null && paymentMethod != com.cvdcms.entity.enums.PaymentMethod.DEPOSIT_WALLET) {
                loyaltyService.recordPaymentPoints(savedPayment);
            }
        }

        plan.setTotalPaidAmount(currentPaid.add(amount));

        recalculateInstallmentsInternal(plan);

        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        log.info("Ghi nhận thanh toán {} đ ({}) cho Kế hoạch điều trị {}. Tổng đã thu: {} đ",
                amount, paymentMethod.name(), saved.getPlanCode(), saved.getTotalPaidAmount());
        return mapToResponseDTO(saved);
    }

    /**
     * [Chức năng]: Xác thực tài khoản và hồ sơ nhân sự thu ngân được phép thực hiện thu tiền trả góp tại chi nhánh.
     * [Mục đích]: Kiểm tra tài khoản đang ACTIVE, có vai trò Admin hoặc quyền PAYMENT_COLLECT, hồ sơ StaffProfile đang hoạt động và có phân công chi nhánh ACTIVE khớp branchId của kế hoạch điều trị.
     */
    private StaffProfile validateInstallmentCashier(Long cashierUserId, Long branchId) {
        if (cashierUserId == null) {
            throw new org.springframework.security.access.AccessDeniedException("Chưa đăng nhập hoặc không xác định được thu ngân.");
        }
        if (userRepository == null) {
            return null;
        }
        User user = userRepository.findById(cashierUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản người dùng ID: " + cashierUserId));
        if (!Boolean.TRUE.equals(user.getIsActive()) || !"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalStateException("Tài khoản người dùng đang bị khóa hoặc ngưng hoạt động.");
        }
        boolean isAdmin = userRepository.hasActiveAdminRole(cashierUserId);
        if (!isAdmin && !userRepository.hasActivePermission(cashierUserId, "PAYMENT_COLLECT")) {
            throw new org.springframework.security.access.AccessDeniedException("Bạn không có quyền thu tiền trả góp (PAYMENT_COLLECT).");
        }
        StaffProfile cashier = staffProfileRepository.findByUser_UserId(cashierUserId)
                .orElseThrow(() -> new IllegalStateException("Tài khoản chưa được liên kết với hồ sơ nhân sự."));
        if (cashier.getStatus() != com.cvdcms.entity.enums.StaffStatus.ACTIVE) {
            throw new IllegalStateException("Hồ sơ nhân viên không ở trạng thái hoạt động.");
        }
        boolean isSystemAdmin = userRepository.isSystemAdmin(cashierUserId);
        if (!isSystemAdmin && branchId != null) {
            java.util.Set<Long> activeBranches = new java.util.LinkedHashSet<>(userRepository.findManagedBranchIds(cashierUserId));
            activeBranches.addAll(cashier.getActiveBranchIds());
            boolean hasAssignment = activeBranches.contains(branchId);
            if (!hasAssignment) {
                boolean matchesUserBranch = activeBranches.isEmpty()
                        && user.getBranch() != null && branchId.equals(user.getBranch().getBranchId());
                if (!matchesUserBranch) {
                    throw new org.springframework.security.access.AccessDeniedException(
                            "Nhân sự (" + cashier.getFullName() + ") không được phân công hoạt động tại chi nhánh ID: " + branchId);
                }
            }
        }
        return cashier;
    }

    /**
     * [Chức năng]: Gắn thông tin snapshot tài khoản ngân hàng nhận tiền của chi nhánh và nội dung chuyển khoản kỳ vọng lên bản ghi Payment thu trả góp.
     * [Mục đích]: Kiểm tra tài khoản ngân hàng được chọn (hoặc tài khoản mặc định đang hoạt động của chi nhánh) thuộc đúng chi nhánh giao dịch, sao chép bankBin/bankName/accountNumber/accountHolder vào Payment để đối soát lịch sử không bị ảnh hưởng khi chi nhánh đổi cấu hình sau này.
     */
    private void attachInstallmentBankTransferSnapshot(FinancialTransaction payment, InstallmentPaymentRequestDTO request,
                                                       Branch branch, String expectedContentPrefix) {
        com.cvdcms.entity.vo.BranchBankAccountVO chosenAccount = null;
        Long requestedAccountId = request.getBankAccountId();
        List<com.cvdcms.entity.vo.BranchBankAccountVO> branchAccounts = branch != null
                ? branch.getBankAccountsSafe() : Collections.emptyList();
        if (requestedAccountId != null) {
            com.cvdcms.entity.vo.BranchBankAccountVO account = branchAccounts.stream()
                    .filter(a -> java.util.Objects.equals(a.getAccountId(), requestedAccountId))
                    .findFirst()
                    .orElse(null);
            if (account == null) {
                boolean existsElsewhere = branchRepository.findAll().stream()
                        .anyMatch(b -> (branch == null || !java.util.Objects.equals(b.getBranchId(), branch.getBranchId()))
                                && b.getBankAccountsSafe().stream()
                                .anyMatch(a -> java.util.Objects.equals(a.getAccountId(), requestedAccountId)));
                if (existsElsewhere) {
                    throw new IllegalArgumentException("Tài khoản nhận tiền không thuộc chi nhánh giao dịch.");
                }
                throw new IllegalArgumentException("Không tìm thấy tài khoản ngân hàng ID: " + requestedAccountId);
            }
            if (!Boolean.TRUE.equals(account.getIsActive())) {
                throw new IllegalStateException("Tài khoản ngân hàng nhận tiền đã ngừng sử dụng.");
            }
            chosenAccount = account;
        } else if (branch != null) {
            chosenAccount = branchAccounts.stream()
                    .filter(a -> Boolean.TRUE.equals(a.getIsActive()))
                    .sorted(Comparator
                            .comparing((com.cvdcms.entity.vo.BranchBankAccountVO a) -> !Boolean.TRUE.equals(a.getIsDefault()))
                            .thenComparing(a -> a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN,
                                    Comparator.reverseOrder()))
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
            String ik = request.getIdempotencyKey();
            String refPart = ik != null && ik.length() >= 4
                    ? ik.substring(Math.max(0, ik.length() - 6))
                    : UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            expectedContent = expectedContentPrefix + refPart;
        }
        payment.setExpectedTransferContent(expectedContent.trim().toUpperCase());
    }

    /**
     * [Chức năng]: Phân bổ tuần tự tổng số tiền bệnh nhân đã thanh toán (totalPaidAmount) vào từng đợt trả góp và cập nhật trạng thái đợt (PAID, PARTIAL, OVERDUE, PENDING).
     * [Mục đích]: Duyệt danh sách installments theo thứ tự, khấu trừ dần số tiền chưa phân bổ để xác định paidAmount và trạng thái từng đợt (tự đánh dấu OVERDUE nếu chưa thanh toán và đã quá expectedDate); phần dư (nếu có) cộng vào đợt cuối.
     */
    private void recalculateInstallmentsInternal(TreatmentPlan plan) {
        if (plan.getInstallments() == null || plan.getInstallments().isEmpty()) {
            return;
        }

        BigDecimal unallocated = plan.getTotalPaidAmount() != null ? plan.getTotalPaidAmount() : BigDecimal.ZERO;
        LocalDate today = LocalDate.now();

        for (TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
            BigDecimal expected = inst.getExpectedAmount() != null ? inst.getExpectedAmount() : BigDecimal.ZERO;
            if (unallocated.compareTo(BigDecimal.ZERO) <= 0) {
                inst.setPaidAmount(BigDecimal.ZERO);
                if (inst.getExpectedDate() != null && inst.getExpectedDate().isBefore(today)) {
                    inst.setStatus(com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.OVERDUE);
                } else {
                    inst.setStatus(com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PENDING);
                }
            } else if (unallocated.compareTo(expected) >= 0) {
                inst.setPaidAmount(expected);
                inst.setStatus(com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PAID);
                unallocated = unallocated.subtract(expected);
            } else {
                inst.setPaidAmount(unallocated);
                inst.setStatus(com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PARTIAL);
                unallocated = BigDecimal.ZERO;
            }
        }

        if (unallocated.compareTo(BigDecimal.ZERO) > 0 && !plan.getInstallments().isEmpty()) {
            TreatmentPlanInstallmentVO last = plan.getInstallments().get(plan.getInstallments().size() - 1);
            last.setPaidAmount(last.getPaidAmount().add(unallocated));
        }
    }

    /**
     * [Chức năng]: Đánh dấu đã nhắc lịch thanh toán đợt tới cho bệnh nhân và lưu ghi chú trao đổi.
     * [Mục đích]: Chặn nhắc hẹn nếu đợt đã PAID hoặc kế hoạch đã tất toán; cập nhật cờ reminded = true, thời điểm remindedAt = now(), nối thêm ghi chú của lễ tân và lưu vào TreatmentPlanInstallmentRepository.
     */
        @Override
    @Transactional
    public TreatmentPlanInstallmentDTO markReminderSent(Long installmentId, String notes) {
        TreatmentPlanInstallmentVO inst = treatmentPlanStore.findInstallmentById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt thanh toán cần nhắc hẹn."));
        if (inst.getStatus() == com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PAID
                || (inst.getPlan() != null && inst.getPlan().isFullyPaid())) {
            throw new IllegalStateException("Đợt thanh toán này đã hoàn tất, không cần nhắc hẹn!");
        }
        inst.setReminded(true);
        inst.setRemindedAt(LocalDateTime.now());
        if (notes != null && !notes.isBlank()) {
            inst.setNotes((inst.getNotes() != null ? inst.getNotes() + " | " : "") + notes);
        }
        TreatmentPlanInstallmentVO saved = treatmentPlanStore.saveInstallment(inst);
        return mapInstallmentToDTO(saved, saved.getPlan());
    }

    // ==================== Shared Private Helpers ====================

    /**
     * [Hàm hỗ trợ]: Chuyển đổi an toàn chuỗi ngày định dạng ISO (yyyy-MM-dd) hoặc dd/MM/yyyy sang LocalDate, trả về fallback nếu null hoặc sai định dạng.
     */
    private LocalDate parseLocalDateSafe(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String trimmed = raw.trim();
        try {
            return LocalDate.parse(trimmed);
        } catch (Exception ignored) {
            try {
                return LocalDate.parse(trimmed, DATE_FORMATTER);
            } catch (Exception ignored2) {
                return fallback;
            }
        }
    }

    /**
     * [Hàm hỗ trợ]: Chuẩn hóa chuỗi ghi chú kế hoạch điều trị kèm thẻ tiền tố [Chẩn đoán: ...] mà không bị lặp thẻ khi cập nhật nhiều lần.
     */
    private String buildPlanNotesWithDiagnosis(String notes, String diagnosisText) {
        String cleanedNotes = notes != null ? notes.trim() : "";
        if (!cleanedNotes.isEmpty()) {
            cleanedNotes = cleanedNotes.replaceAll("\\[Chẩn đoán:\\s*[^\\]]*\\]\\s*(\\|\\s*)?", "").trim();
            if (cleanedNotes.startsWith("|")) {
                cleanedNotes = cleanedNotes.substring(1).trim();
            }
            if (cleanedNotes.endsWith("|")) {
                cleanedNotes = cleanedNotes.substring(0, cleanedNotes.length() - 1).trim();
            }
        }
        if (diagnosisText != null && !diagnosisText.trim().isEmpty()) {
            String diagTag = "[Chẩn đoán: " + diagnosisText.trim() + "]";
            return cleanedNotes.isEmpty() ? diagTag : (diagTag + " | " + cleanedNotes);
        }
        return cleanedNotes.isEmpty() ? null : cleanedNotes;
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra kế hoạch điều trị đã có bất kỳ dịch vụ thực hiện (PerformedService) chưa hủy nào gắn với các bước thủ thuật hay chưa.
     */
    private boolean hasLinkedPerformedServices(TreatmentPlan plan) {
        if (plan == null || plan.getStages() == null || performedServiceRepository == null) {
            return false;
        }
        for (TreatmentPlanStageVO st : plan.getStages()) {
            if (st.getItems() == null) continue;
            for (TreatmentPlanItem it : st.getItems()) {
                if (it.getPlanItemId() != null
                        && performedServiceRepository.existsByPlanItem_PlanItemIdAndStatusNot(
                                it.getPlanItemId(), PerformedServiceStatus.CANCELLED)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * [Hàm hỗ trợ]: So sánh danh sách đợt thanh toán hiện tại với danh sách gửi lên (số đợt, số tiền dự kiến, ngày dự kiến, tên đợt) để phát hiện thay đổi khi lộ trình trả góp đã bị khóa.
     */
    private boolean isSameInstallmentSchedule(
            List<TreatmentPlanInstallmentVO> existing,
            List<TreatmentPlanInstallmentDTO> incoming) {
        if (existing == null) existing = Collections.emptyList();
        if (incoming == null) return true;
        if (existing.size() != incoming.size()) {
            return false;
        }
        for (int i = 0; i < existing.size(); i++) {
            TreatmentPlanInstallmentVO oldInst = existing.get(i);
            TreatmentPlanInstallmentDTO newDto = incoming.get(i);
            BigDecimal oldAmt = oldInst.getExpectedAmount() != null ? oldInst.getExpectedAmount() : BigDecimal.ZERO;
            BigDecimal newAmt = newDto.getExpectedAmount() != null ? newDto.getExpectedAmount() : BigDecimal.ZERO;
            if (oldAmt.compareTo(newAmt) != 0) {
                return false;
            }
            LocalDate newDate = parseLocalDateSafe(
                    newDto.getExpectedDateRaw() != null && !newDto.getExpectedDateRaw().isBlank()
                            ? newDto.getExpectedDateRaw()
                            : newDto.getExpectedDate(),
                    null);
            if (!Objects.equals(oldInst.getExpectedDate(), newDate)) {
                return false;
            }
            String oldPhase = oldInst.getPhaseName() != null ? oldInst.getPhaseName().trim() : "";
            String newPhase = newDto.getPhaseName() != null ? newDto.getPhaseName().trim() : oldPhase;
            if (!oldPhase.equals(newPhase)) {
                return false;
            }
        }
        return true;
    }

    /**
     * [Hàm hỗ trợ]: Tính tổng chi phí dự kiến của toàn bộ các bước thủ thuật chưa bị hủy trong các giai đoạn của kế hoạch điều trị.
     */
    private BigDecimal computePlanStagesTotal(TreatmentPlan plan) {
        BigDecimal total = BigDecimal.ZERO;
        if (plan == null || plan.getStages() == null) {
            return total;
        }
        for (TreatmentPlanStageVO st : plan.getStages()) {
            if (st.getItems() == null) continue;
            for (TreatmentPlanItem it : st.getItems()) {
                if (it.getStatus() == TreatmentPlanItemStatus.CANCELLED) continue;
                BigDecimal qty = it.getQuantity() != null ? it.getQuantity() : BigDecimal.ONE;
                BigDecimal price = it.getEstimatedPrice() != null ? it.getEstimatedPrice() : BigDecimal.ZERO;
                total = total.add(price.multiply(qty));
            }
        }
        return total;
    }

    /**
     * [Hàm hỗ trợ]: Đồng bộ trạng thái tổng của kế hoạch điều trị (COMPLETED/IN_PROGRESS/trạng thái yêu cầu) dựa trên tiến độ thực tế của các giai đoạn và bước thủ thuật.
     */
    private void syncPlanStatusFromStages(TreatmentPlan plan, String requestedStatus) {
        List<TreatmentPlanStageVO> stages = plan.getStages() != null ? plan.getStages() : Collections.emptyList();
        int totalStages = stages.size();
        int completedStages = 0;
        boolean anyStageActive = false;

        for (TreatmentPlanStageVO st : stages) {
            List<TreatmentPlanItem> items = st.getItems() != null ? st.getItems() : Collections.emptyList();
            boolean allItemsDone = !items.isEmpty() && items.stream().allMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED);
            boolean anyItemActive = items.stream().anyMatch(i ->
                    i.getStatus() == TreatmentPlanItemStatus.COMPLETED || i.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS);
            if (allItemsDone || (items.isEmpty() && st.getStatus() == TreatmentPlanStageStatus.COMPLETED)) {
                completedStages++;
                anyStageActive = true;
            } else if (anyItemActive || st.getStatus() == TreatmentPlanStageStatus.IN_PROGRESS || st.getStatus() == TreatmentPlanStageStatus.COMPLETED) {
                anyStageActive = true;
            }
        }

        if (totalStages > 0 && completedStages == totalStages) {
            plan.setStatus(TreatmentPlanStatus.COMPLETED);
        } else if (anyStageActive || completedStages > 0) {
            plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        } else if (requestedStatus != null && !requestedStatus.isBlank()) {
            try {
                TreatmentPlanStatus newStatus = TreatmentPlanStatus.valueOf(requestedStatus.toUpperCase());
                if (newStatus != TreatmentPlanStatus.COMPLETED && newStatus != TreatmentPlanStatus.IN_PROGRESS) {
                    plan.setStatus(newStatus);
                } else if (plan.getStatus() == TreatmentPlanStatus.COMPLETED || plan.getStatus() == TreatmentPlanStatus.IN_PROGRESS) {
                    plan.setStatus(TreatmentPlanStatus.ACCEPTED);
                }
            } catch (Exception ignored) {}
        }
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra một bước thủ thuật đã bị khóa chỉnh sửa hay chưa (đang IN_PROGRESS/COMPLETED hoặc đã có bản ghi PerformedService chưa hủy).
     */
    private boolean isPlanItemLockedForEdit(TreatmentPlanItem item) {
        if (item == null) return false;
        if (item.getStatus() == TreatmentPlanItemStatus.COMPLETED || item.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS) {
            return true;
        }
        if (item.getPlanItemId() != null && performedServiceRepository != null) {
            if (performedServiceRepository.existsByPlanItem_PlanItemIdAndStatusNot(item.getPlanItemId(), PerformedServiceStatus.CANCELLED)) {
                return true;
            }
            if (invoiceItemRepository != null) {
                for (PerformedService ps : performedServiceRepository.findByPlanItem_PlanItemId(item.getPlanItemId())) {
                    if (ps.getPerformedId() != null
                            && invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(ps.getPerformedId())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * [Hàm hỗ trợ]: Tạo entity TreatmentPlanItem mới từ dữ liệu request, ánh xạ dịch vụ, số lượng, kiểm tra đơn giá không âm và gán trạng thái bước thủ thuật.
     */
    private TreatmentPlanItem buildPlanItemEntity(
            TreatmentPlanStageVO stage,
            TreatmentPlan plan,
            TreatmentPlanItemRequestDTO itemReq,
            List<com.cvdcms.entity.Service> allServices) {
        TreatmentPlanItem item = new TreatmentPlanItem();
        item.setStage(stage);
        item.setPlan(plan);

        com.cvdcms.entity.Service service = resolveServiceForPlanItem(itemReq, allServices);
        if (itemReq.getWorkflowTemplateId() != null) {
            var wfDef = service.getWorkflowDefinition();
            if (wfDef == null || (!itemReq.getWorkflowTemplateId().equals(service.getServiceId())
                    && !itemReq.getWorkflowTemplateId().equals(wfDef.getTemplateId()))) {
                throw new IllegalArgumentException("Quy trình áp dụng phải đúng chuẩn của dịch vụ đã chọn!");
            }
        }
        item.setService(service);
        String stepName = (itemReq.getStepName() != null && !itemReq.getStepName().trim().isEmpty())
                ? itemReq.getStepName().trim()
                : ((itemReq.getCustomServiceName() != null && !itemReq.getCustomServiceName().trim().isEmpty())
                    ? itemReq.getCustomServiceName().trim()
                    : (service.getServiceName() != null ? service.getServiceName() : "Bước thủ thuật"));
        item.setStepName(stepName);
        if (Boolean.TRUE.equals(service.getRequiresTooth())) {
            String toothScope = normalizeClinicalScopeText(itemReq.getToothNumbers());
            if (toothScope.isEmpty() || "toan ham".equals(toothScope)) {
                throw new IllegalArgumentException(
                        "Dịch vụ \"" + service.getServiceName() + "\" yêu cầu chọn vị trí răng cụ thể (FDI) trước khi lưu kế hoạch.");
            }
        }
        item.setToothNumbers(itemReq.getToothNumbers());

        BigDecimal qty = (itemReq.getQuantity() != null && itemReq.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                ? itemReq.getQuantity() : BigDecimal.ONE;
        item.setQuantity(qty);

        BigDecimal price = itemReq.getEstimatedPrice();
        if (price == null) {
            price = service.getBasePrice() != null ? service.getBasePrice() : BigDecimal.ZERO;
        } else if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Đơn giá bước thủ thuật không được nhỏ hơn 0.");
        }
        item.setEstimatedPrice(price);

        TreatmentPlanItemStatus itemStatus = TreatmentPlanItemStatus.PLANNED;
        if (itemReq.getStatus() != null) {
            try {
                itemStatus = TreatmentPlanItemStatus.valueOf(itemReq.getStatus().toUpperCase());
            } catch (Exception ignored) {}
        }
        item.setStatus(itemStatus);
        return item;
    }

    /**
     * [Hàm hỗ trợ]: Tìm entity Service tương ứng cho bước thủ thuật theo serviceId, đối chiếu tên tùy chỉnh (customServiceName) hoặc fallback sang dịch vụ đầu tiên trong danh mục.
     */
    private com.cvdcms.entity.Service resolveServiceForPlanItem(
            TreatmentPlanItemRequestDTO itemReq,
            List<com.cvdcms.entity.Service> allServices) {
        com.cvdcms.entity.Service service = null;
        if (itemReq.getServiceId() != null) {
            service = serviceRepository.findById(itemReq.getServiceId()).orElse(null);
        }
        if (service == null && itemReq.getCustomServiceName() != null && !itemReq.getCustomServiceName().trim().isEmpty()) {
            String custom = itemReq.getCustomServiceName().trim().toLowerCase();
            service = allServices.stream()
                    .filter(s -> s.getServiceName() != null
                            && (s.getServiceName().toLowerCase().contains(custom) || custom.contains(s.getServiceName().toLowerCase())))
                    .findFirst()
                    .orElse(null);
        }
        if (service == null && !allServices.isEmpty()) {
            service = allServices.get(0);
        }
        if (service == null) {
            throw new IllegalArgumentException("Hệ thống chưa có danh mục dịch vụ điều trị nào để gắn vào kế hoạch.");
        }
        return service;
    }

    /**
     * [Chức năng]: Đối soát và cập nhật cấu trúc các giai đoạn cùng danh sách bước thủ thuật khi chỉnh sửa kế hoạch điều trị.
     * [Mục đích]: Nếu chưa có bước nào bị khóa thì tạo mới hoàn toàn danh sách giai đoạn; nếu đã có bước đang/đã thực hiện thì chặn việc xóa các bước bị khóa, dịch tạm stageOrder để tránh trùng khóa duy nhất uk_tps, giữ bất biến các bước đã làm và tính lại tổng chi phí dự kiến của toàn phác đồ.
     */
    private BigDecimal reconcilePlanStagesForUpdate(
            TreatmentPlan plan,
            List<TreatmentPlanStageRequestDTO> stageReqs,
            LocalDate startDate) {
        List<TreatmentPlanStageVO> existingStages = plan.getStages() != null ? plan.getStages() : new ArrayList<>();
        Map<Long, TreatmentPlanItem> existingItemsById = new HashMap<>();
        Set<Long> lockedItemIds = new LinkedHashSet<>();
        for (TreatmentPlanStageVO es : existingStages) {
            if (es.getItems() == null) continue;
            for (TreatmentPlanItem it : es.getItems()) {
                if (it.getPlanItemId() != null) {
                    existingItemsById.put(it.getPlanItemId(), it);
                    if (isPlanItemLockedForEdit(it)) {
                        lockedItemIds.add(it.getPlanItemId());
                    }
                }
            }
        }

        List<com.cvdcms.entity.Service> allServices = serviceRepository.findAll();

        if (lockedItemIds.isEmpty()) {
            List<TreatmentPlanStageVO> newStages = new ArrayList<>();
            BigDecimal totalEstimated = BigDecimal.ZERO;
            if (stageReqs != null) {
                int maxOrder = 0;
                Set<Integer> usedOrders = new HashSet<>();
                for (TreatmentPlanStageRequestDTO stageReq : stageReqs) {
                    Integer reqOrder = stageReq.getStageOrder();
                    int resolvedOrder;
                    if (reqOrder != null && reqOrder > 0 && usedOrders.add(reqOrder)) {
                        resolvedOrder = reqOrder;
                        maxOrder = Math.max(maxOrder, resolvedOrder);
                    } else {
                        resolvedOrder = ++maxOrder;
                        usedOrders.add(resolvedOrder);
                    }
                    TreatmentPlanStageVO stage = new TreatmentPlanStageVO();
                    stage.setPlan(plan);
                    stage.setStageOrder(resolvedOrder);
                    stage.setStageName(stageReq.getStageName() != null && !stageReq.getStageName().trim().isEmpty()
                            ? stageReq.getStageName().trim() : "Giai đoạn " + resolvedOrder);
                    stage.setDescription(stageReq.getDescription());
                    if (stageReq.getEstimatedDaysFromStart() != null && stageReq.getEstimatedDaysFromStart() >= 0) {
                        stage.setExpectedEndDate(startDate.plusDays(stageReq.getEstimatedDaysFromStart()));
                    }
                    TreatmentPlanStageStatus stageStatus = TreatmentPlanStageStatus.PENDING;
                    if (stageReq.getStatus() != null) {
                        try {
                            stageStatus = TreatmentPlanStageStatus.valueOf(stageReq.getStatus().toUpperCase());
                        } catch (Exception ignored) {}
                    }
                    stage.setStatus(stageStatus);
                    if (stageReq.getItems() != null) {
                        for (TreatmentPlanItemRequestDTO itemReq : stageReq.getItems()) {
                            TreatmentPlanItem item = buildPlanItemEntity(stage, plan, itemReq, allServices);
                            totalEstimated = totalEstimated.add(item.getEstimatedPrice().multiply(item.getQuantity()));
                            stage.getItems().add(item);
                        }
                    }
                    newStages.add(stage);
                }
            }
            plan.replaceStages(newStages);
            return totalEstimated;
        }

        Set<Long> retainedLockedIds = new HashSet<>();
        if (stageReqs != null) {
            for (TreatmentPlanStageRequestDTO sr : stageReqs) {
                if (sr.getItems() == null) continue;
                for (TreatmentPlanItemRequestDTO ir : sr.getItems()) {
                    if (ir.getPlanItemId() != null && lockedItemIds.contains(ir.getPlanItemId())) {
                        retainedLockedIds.add(ir.getPlanItemId());
                    }
                }
            }
        }
        if (!retainedLockedIds.containsAll(lockedItemIds)) {
            throw new IllegalStateException("Không thể xóa bước thủ thuật đang thực hiện hoặc đã hoàn thành trong ca khám!");
        }

        Map<Long, TreatmentPlanStageVO> existingStagesById = new HashMap<>();
        for (TreatmentPlanStageVO es : existingStages) {
            if (es.getStageId() != null) {
                existingStagesById.put(es.getStageId(), es);
            }
        }

        Set<Long> seenLockedItemIds = new HashSet<>();
        List<TreatmentPlanStageVO> rebuiltStages = new ArrayList<>();
        BigDecimal totalEstimated = BigDecimal.ZERO;

        if (stageReqs != null) {
            int maxOrder = 0;
            Set<Integer> usedOrders = new HashSet<>();
            for (TreatmentPlanStageRequestDTO stageReq : stageReqs) {
                Integer reqOrder = stageReq.getStageOrder();
                int resolvedOrder;
                if (reqOrder != null && reqOrder > 0 && usedOrders.add(reqOrder)) {
                    resolvedOrder = reqOrder;
                    maxOrder = Math.max(maxOrder, resolvedOrder);
                } else {
                    resolvedOrder = ++maxOrder;
                    usedOrders.add(resolvedOrder);
                }
                TreatmentPlanStageVO stage = (stageReq.getStageId() != null && existingStagesById.containsKey(stageReq.getStageId()))
                        ? existingStagesById.get(stageReq.getStageId())
                        : new TreatmentPlanStageVO();
                stage.setPlan(plan);
                stage.setStageOrder(resolvedOrder);
                stage.setStageName(stageReq.getStageName() != null && !stageReq.getStageName().trim().isEmpty()
                        ? stageReq.getStageName().trim() : "Giai đoạn " + resolvedOrder);
                stage.setDescription(stageReq.getDescription());
                if (stageReq.getEstimatedDaysFromStart() != null && stageReq.getEstimatedDaysFromStart() >= 0) {
                    stage.setExpectedEndDate(startDate.plusDays(stageReq.getEstimatedDaysFromStart()));
                }

                List<TreatmentPlanItem> updatedItems = new ArrayList<>();
                boolean hasPendingItem = false;
                boolean hasInProgressItem = false;
                boolean hasCompletedItem = false;
                if (stageReq.getItems() != null) {
                    for (TreatmentPlanItemRequestDTO itemReq : stageReq.getItems()) {
                        TreatmentPlanItem existingItem = itemReq.getPlanItemId() != null ? existingItemsById.get(itemReq.getPlanItemId()) : null;
                        TreatmentPlanItem item;
                        if (existingItem != null && lockedItemIds.contains(existingItem.getPlanItemId())) {
                            seenLockedItemIds.add(existingItem.getPlanItemId());
                            BigDecimal oldPrice = existingItem.getEstimatedPrice() != null ? existingItem.getEstimatedPrice() : BigDecimal.ZERO;
                            BigDecimal oldQty = existingItem.getQuantity() != null ? existingItem.getQuantity() : BigDecimal.ONE;
                            if ((itemReq.getEstimatedPrice() != null && itemReq.getEstimatedPrice().compareTo(oldPrice) != 0)
                                    || (itemReq.getQuantity() != null && itemReq.getQuantity().compareTo(oldQty) != 0)) {
                                throw new IllegalStateException(
                                        "Không thể thay đổi đơn giá hoặc số lượng của bước thủ thuật '"
                                                + (existingItem.getStepName() != null ? existingItem.getStepName() : ("#" + existingItem.getPlanItemId()))
                                                + "' đã thực hiện hoặc đã xuất hóa đơn!");
                            }
                            item = existingItem;
                            item.setStage(stage);
                        } else {
                            item = buildPlanItemEntity(stage, plan, itemReq, allServices);
                        }
                        BigDecimal qty = item.getQuantity() != null ? item.getQuantity() : BigDecimal.ONE;
                        BigDecimal price = item.getEstimatedPrice() != null ? item.getEstimatedPrice() : BigDecimal.ZERO;
                        if (item.getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                            totalEstimated = totalEstimated.add(price.multiply(qty));
                        }
                        if (item.getStatus() == TreatmentPlanItemStatus.COMPLETED) {
                            hasCompletedItem = true;
                        } else if (item.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS) {
                            hasInProgressItem = true;
                        } else if (item.getStatus() != TreatmentPlanItemStatus.CANCELLED) {
                            hasPendingItem = true;
                        }
                        updatedItems.add(item);
                    }
                }
                if (stage.getItems() == null) {
                    stage.setItems(new ArrayList<>());
                }
                stage.getItems().clear();
                stage.getItems().addAll(updatedItems);
                if (hasCompletedItem && !hasInProgressItem && !hasPendingItem) {
                    stage.setStatus(TreatmentPlanStageStatus.COMPLETED);
                    if (stage.getCompletedAt() == null) {
                        stage.setCompletedAt(LocalDateTime.now());
                    }
                } else if (hasCompletedItem || hasInProgressItem) {
                    stage.setStatus(TreatmentPlanStageStatus.IN_PROGRESS);
                    stage.setCompletedAt(null);
                } else {
                    stage.setStatus(TreatmentPlanStageStatus.PENDING);
                    stage.setCompletedAt(null);
                }
                rebuiltStages.add(stage);
            }
        }

        if (!seenLockedItemIds.containsAll(lockedItemIds)) {
            throw new IllegalStateException(
                    "Không thể xóa bước thủ thuật đã thực hiện hoặc đã xuất hóa đơn khỏi kế hoạch điều trị!");
        }

        plan.replaceStages(rebuiltStages);
        return totalEstimated;
    }

    /**
     * [Chức năng]: Kiểm tra hợp lệ và áp dụng danh sách đợt thanh toán (lịch trả góp) mới vào kế hoạch điều trị.
     * [Mục đích]: Đảm bảo số tiền dự kiến từng đợt không âm, tổng tiền các đợt không vượt tổng chi phí phác đồ, bảo toàn trạng thái đã nhắc hẹn (reminded/remindedAt) của các đợt tương ứng, cập nhật danh sách installments và gọi recalculateInstallmentsInternal tính lại trạng thái từng đợt.
     */
    private void applyInstallmentSchedule(
            TreatmentPlan plan,
            List<TreatmentPlanInstallmentDTO> installmentDTOs,
            boolean forceInstallmentFlag) {
        if (forceInstallmentFlag) {
            plan.setIsInstallment(true);
        }

        Map<Integer, Boolean> prevReminded = new HashMap<>();
        Map<Integer, LocalDateTime> prevRemindedAt = new HashMap<>();
        if (plan.getInstallments() != null) {
            for (TreatmentPlanInstallmentVO oldInst : plan.getInstallments()) {
                if (oldInst.getInstallmentOrder() != null && Boolean.TRUE.equals(oldInst.getReminded())) {
                    prevReminded.put(oldInst.getInstallmentOrder(), true);
                    prevRemindedAt.put(oldInst.getInstallmentOrder(), oldInst.getRemindedAt());
                }
            }
        }

        BigDecimal totalScheduled = BigDecimal.ZERO;
        List<TreatmentPlanInstallmentVO> newList = new ArrayList<>();
        if (installmentDTOs != null) {
            int order = 1;
            for (TreatmentPlanInstallmentDTO dto : installmentDTOs) {
                BigDecimal expAmount = dto.getExpectedAmount() != null ? dto.getExpectedAmount() : BigDecimal.ZERO;
                if (expAmount.compareTo(BigDecimal.ZERO) < 0) {
                    throw new IllegalArgumentException("Số tiền dự kiến từng đợt không được nhỏ hơn 0!");
                }
                totalScheduled = totalScheduled.add(expAmount);

                TreatmentPlanInstallmentVO inst = new TreatmentPlanInstallmentVO();
                inst.setPlan(plan);
                int instOrder = dto.getInstallmentOrder() != null ? dto.getInstallmentOrder() : order++;
                inst.setInstallmentOrder(instOrder);
                inst.setPhaseName(dto.getPhaseName() != null && !dto.getPhaseName().isBlank()
                        ? dto.getPhaseName() : "Đợt " + instOrder);

                LocalDate expDate = parseLocalDateSafe(
                        dto.getExpectedDateRaw() != null && !dto.getExpectedDateRaw().isBlank()
                                ? dto.getExpectedDateRaw()
                                : dto.getExpectedDate(),
                        null);
                inst.setExpectedDate(expDate);
                inst.setExpectedAmount(expAmount);
                inst.setPaidAmount(BigDecimal.ZERO);
                inst.setStatus(com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.PENDING);
                inst.setNotes(dto.getNotes());
                if (Boolean.TRUE.equals(prevReminded.get(instOrder))) {
                    inst.setReminded(true);
                    inst.setRemindedAt(prevRemindedAt.get(instOrder));
                }
                newList.add(inst);
            }
        }

        BigDecimal effectiveCost = plan.getEstimatedCost();
        if (effectiveCost.compareTo(BigDecimal.ZERO) > 0 && !newList.isEmpty()) {
            if (totalScheduled.compareTo(effectiveCost) > 0) {
                throw new IllegalArgumentException("Tổng tiền các đợt thanh toán không được vượt quá tổng chi phí phác đồ!");
            }
            if (totalScheduled.compareTo(effectiveCost) < 0) {
                throw new IllegalArgumentException("Tổng tiền các đợt thanh toán phải bằng đúng tổng chi phí phác đồ!");
            }
        }

        plan.getInstallments().clear();
        plan.getInstallments().addAll(newList);
        recalculateInstallmentsInternal(plan);
    }

    /**
     * [Chức năng]: Tìm kiếm phân trang các đợt thanh toán trả góp sắp tới hạn hoặc quá hạn theo chi nhánh, khoảng ngày, trạng thái và từ khóa.
     * [Mục đích]: Truy vấn TreatmentPlanInstallmentRepository.searchUpcomingInstallments và ánh xạ sang Page<TreatmentPlanInstallmentDTO> phục vụ màn hình nhắc lịch thu tiền của lễ tân và thu ngân.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<TreatmentPlanInstallmentDTO> searchUpcomingInstallments(
            Long branchId, LocalDate startDate, LocalDate endDate, String statusStr, String keyword, Pageable pageable) {
        com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus status = null;
        if (statusStr != null && !statusStr.isBlank() && !"ALL".equalsIgnoreCase(statusStr)) {
            try {
                status = com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus.valueOf(statusStr.toUpperCase());
            } catch (Exception ignored) {}
        }
        Page<TreatmentPlanInstallmentVO> page = treatmentPlanStore.searchUpcomingInstallments(
                branchId, startDate, endDate, status, keyword, pageable);
        return page.map(inst -> mapInstallmentToDTO(inst, inst.getPlan()));
    }

    /**
     * [Hàm hỗ trợ]: Trích xuất nội dung chẩn đoán nằm trong thẻ [Chẩn đoán: ...] từ chuỗi ghi chú kế hoạch điều trị.
     */
    private String extractDiagnosisFromNotes(String notes) {
        if (notes == null || notes.isEmpty()) return null;
        int start = notes.indexOf("[Chẩn đoán: ");
        if (start >= 0) {
            int end = notes.indexOf("]", start);
            if (end > start) {
                return notes.substring(start + 12, end).trim();
            }
        }
        return null;
    }

    /**
     * [Hàm hỗ trợ]: Trả về class badge Bootstrap tương ứng với trạng thái tổng của kế hoạch điều trị.
     */
    private String getPlanStatusBadgeClass(TreatmentPlanStatus status) {
        if (status == null) return "bg-secondary";
        return switch (status) {
            case DRAFT -> "bg-secondary text-white";
            case PROPOSED -> "bg-warning text-dark";
            case ACCEPTED -> "bg-info text-white";
            case IN_PROGRESS -> "bg-primary text-white";
            case COMPLETED -> "bg-success text-white";
            case CANCELLED -> "bg-danger text-white";
        };
    }

    /**
     * [Hàm hỗ trợ]: Trả về tên hiển thị tiếng Việt tương ứng với trạng thái tổng của kế hoạch điều trị.
     */
    private String getPlanStatusDisplayName(TreatmentPlanStatus status) {
        if (status == null) return "Bản nháp";
        return switch (status) {
            case DRAFT -> "Bản nháp";
            case PROPOSED -> "Chờ BN duyệt";
            case ACCEPTED -> "BN đã đồng ý";
            case IN_PROGRESS -> "Đang điều trị";
            case COMPLETED -> "Đã hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    /**
     * [Hàm hỗ trợ]: Trả về class badge Bootstrap tương ứng với trạng thái của một giai đoạn điều trị.
     */
    private String getStageStatusBadgeClass(TreatmentPlanStageStatus status) {
        if (status == null) return "bg-secondary";
        return switch (status) {
            case PENDING -> "bg-light text-secondary border";
            case IN_PROGRESS -> "bg-primary text-white";
            case COMPLETED -> "bg-success text-white";
            case SKIPPED -> "bg-dark text-white";
        };
    }

    /**
     * [Hàm hỗ trợ]: Trả về tên hiển thị tiếng Việt tương ứng với trạng thái của một giai đoạn điều trị.
     */
    private String getStageStatusDisplayName(TreatmentPlanStageStatus status) {
        if (status == null) return "Chưa thực hiện";
        return switch (status) {
            case PENDING -> "Chưa thực hiện";
            case IN_PROGRESS -> "Đang thực hiện";
            case COMPLETED -> "Hoàn thành";
            case SKIPPED -> "Đã bỏ qua";
        };
    }

    /**
     * [Hàm hỗ trợ]: Trả về class badge Bootstrap tương ứng với trạng thái của từng bước thủ thuật trong kế hoạch.
     */
    private String getItemStatusBadgeClass(TreatmentPlanItemStatus status) {
        if (status == null) return "bg-secondary";
        return switch (status) {
            case PLANNED -> "bg-light text-secondary border";
            case IN_PROGRESS -> "bg-primary text-white";
            case COMPLETED -> "bg-success text-white";
            case CANCELLED -> "bg-danger text-white";
        };
    }

    /**
     * [Hàm hỗ trợ]: Trả về tên hiển thị tiếng Việt tương ứng với trạng thái của từng bước thủ thuật trong kế hoạch.
     */
    private String getItemStatusDisplayName(TreatmentPlanItemStatus status) {
        if (status == null) return "Chưa thực hiện";
        return switch (status) {
            case PLANNED -> "Chưa thực hiện";
            case IN_PROGRESS -> "Đang thực hiện";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }
}

