package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.EmrRecordVO;
import com.cvdcms.entity.vo.EmrRecordVO.EmrVersionVO;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.entity.vo.VisitClinicalExamVO.CoverGrantVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO;
import com.cvdcms.entity.vo.WorkflowDefinitionVO;
import com.cvdcms.repository.*;
import com.cvdcms.security.EmrAccess;
import com.cvdcms.service.impl.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DoctorClinicalUtReport")
class DoctorClinicalUtReportTest {

    // Shared helper factories
    private static Branch branch(Long id) {
        Branch b = new Branch();
        b.setBranchId(id);
        b.setBranchCode("CN01");
        b.setBranchName("Cơ sở 1");
        return b;
    }

    private static PatientProfile patient(Long id, Branch b) {
        PatientProfile p = new PatientProfile();
        p.setProfileId(id);
        p.setPatientCode("BN-001");
        p.setFullName("Nguyễn Văn A");
        p.setPhoneNumber("0901234567");
        p.setPreferredBranch(b);
        return p;
    }

    private static StaffProfile doctor(Long staffId, Long userId, Branch b, String licenseNo) {
        User u = new User();
        u.setUserId(userId);
        u.setUsername("doctor" + staffId);
        u.setPrimaryRole(UserRole.DOCTOR);
        u.setPrimaryBranch(b);
        StaffProfile s = new StaffProfile();
        s.setStaffId(staffId);
        s.setUser(u);
        s.setFullName("BS. Nguyễn Minh");
        s.setPrimaryBranch(b);
        s.setStatus(StaffStatus.ACTIVE);
        s.setPracticeLicenseNo(licenseNo);
        return s;
    }

    private static Visit visit(Long id, Branch b, PatientProfile p, StaffProfile doc, VisitStatus status) {
        Visit v = new Visit();
        v.setVisitId(id);
        v.setVisitCode("VST-" + id);
        v.setBranch(b);
        v.setPatientProfile(p);
        v.setPrimaryDoctor(doc);
        v.setStatus(status);
        v.setCheckInAt(LocalDateTime.now().minusMinutes(20));
        return v;
    }

    private static Service dentalService(Long id, String name, BigDecimal price) {
        Service s = new Service();
        s.setServiceId(id);
        s.setServiceCode("DV-" + id);
        s.setServiceName(name);
        s.setBasePrice(price);
        s.setStatus(ServiceStatus.ACTIVE);
        return s;
    }

    private static InventoryItem medicationItem(Long id, String name, BigDecimal price, boolean active) {
        InventoryItem m = new InventoryItem();
        m.setItemId(id);
        m.setItemCode("TH-" + id);
        m.setItemName(name);
        m.setItemType(InventoryItemType.MEDICATION);
        m.setBaseUnit("Viên");
        m.setSellingPrice(price);
        m.setIsPrescriptionDrug(true);
        m.setIsActive(active);
        return m;
    }

    // -------------------------------------------------------------------------
    // 1. SaveGeneralExam — DiagnosisServiceImpl.saveGeneralExamination
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("SaveGeneralExam")
    class SaveGeneralExam {

        @Mock ExaminationDiagnosisRepository diagnosisRepository;
        @Mock VisitRepository visitRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock VisitPrescriptionStore prescriptionRepository;
        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock AppointmentRepository appointmentRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock InvoiceRepository invoiceRepository;
        @Mock ClinicalExaminationBootstrapService examinations;

        private DiagnosisServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new DiagnosisServiceImpl(
                    diagnosisRepository, visitRepository, staffProfileRepository,
                    performedServiceRepository, prescriptionRepository, treatmentPlanRepository,
                    appointmentRepository, patientProfileRepository, invoiceRepository, examinations);
        }

        private Visit activeVisit() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            VisitClinicalExamVO exam = new VisitClinicalExamVO();
            exam.setExamInitialized(true);
            v.setClinicalExam(exam);
            return v;
        }

        private GeneralExaminationRequestDTO validReq(Long visitId) {
            GeneralExaminationRequestDTO req = new GeneralExaminationRequestDTO();
            req.setVisitId(visitId);
            req.setInitialSymptoms("Đau răng hàm dưới");
            req.setSummaryAssessment("Viêm quanh thân răng 48");
            return req;
        }

        @Test @DisplayName("UTCID01 (N) - Lưu khám tổng quát hợp lệ kèm kết luận summaryAssessment")
        void utcid01_saveValidGeneralExam() {
            Visit v = activeVisit();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            service.saveGeneralExamination(validReq(100L));
            assertEquals("Viêm quanh thân răng 48", v.getClinicalExam().getSummaryAssessment());
            verify(visitRepository, atLeastOnce()).save(v);
        }

        @Test @DisplayName("UTCID02 (N) - Lưu tiền sử dị ứng và bệnh nền đa yếu tố")
        void utcid02_saveMedicalHistoryAndAllergies() {
            Visit v = activeVisit();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            GeneralExaminationRequestDTO req = validReq(100L);
            req.setHasAllergies(true);
            req.setAllergyDetails("Penicillin");
            req.setHasCardiovascularDisease(true);
            req.setHasDiabetes(true);
            req.setHasBleedingDisorder(true);
            req.setIsPregnant(false);

            service.saveGeneralExamination(req);

            PatientProfile p = v.getPatientProfile();
            assertTrue(Boolean.TRUE.equals(p.getHasAllergies()));
            assertEquals("Penicillin", p.getAllergyDetails());
            assertTrue(Boolean.TRUE.equals(p.getHasUnderlyingDisease()));
            assertTrue(p.getUnderlyingDiseaseDetails().contains("Đái tháo đường"));
            verify(patientProfileRepository).save(p);
        }

        @Test @DisplayName("UTCID03 (N) - Khởi tạo mới VisitClinicalExamVO khi chưa có bản ghi")
        void utcid03_createNewExamWhenMissing() {
            Visit v = activeVisit();
            v.setClinicalExam(null);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            service.saveGeneralExamination(validReq(100L));
            assertNotNull(v.getClinicalExam());
            assertTrue(Boolean.TRUE.equals(v.getClinicalExam().getExamInitialized()));
            verify(visitRepository, atLeastOnce()).save(v);
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi request null")
        void utcid04_rejectNullRequest() {
            assertThrows(IllegalArgumentException.class, () -> service.saveGeneralExamination(null));
            verifyNoInteractions(visitRepository);
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi visitId null")
        void utcid05_rejectNullVisitId() {
            GeneralExaminationRequestDTO req = validReq(null);
            assertThrows(IllegalArgumentException.class, () -> service.saveGeneralExamination(req));
            verifyNoInteractions(visitRepository);
        }

        @Test @DisplayName("UTCID06 (A) - Từ chối khi không tìm thấy ca khám")
        void utcid06_rejectVisitNotFound() {
            when(visitRepository.findById(100L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class, () -> service.saveGeneralExamination(validReq(100L)));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn sửa khi Visit ở trạng thái COMPLETED")
        void utcid07_blockWhenVisitCompleted() {
            Visit v = activeVisit();
            v.setStatus(VisitStatus.COMPLETED);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            assertThrows(IllegalStateException.class, () -> service.saveGeneralExamination(validReq(100L)));
        }

        @Test @DisplayName("UTCID08 (A) - Chặn sửa khi EmrRecord đã SIGNED")
        void utcid08_blockWhenEmrSigned() {
            Visit v = activeVisit();
            v.setEmrRecord(EmrRecordVO.builder().status(EmrRecordStatus.SIGNED).build());
            v.syncEmrStatus();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            assertThrows(IllegalStateException.class, () -> service.saveGeneralExamination(validReq(100L)));
        }

        @Test @DisplayName("UTCID09 (B) - SummaryAssessment toàn khoảng trắng được chuẩn hóa thành null")
        void utcid09_blankSummaryNormalizedToNull() {
            Visit v = activeVisit();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            GeneralExaminationRequestDTO req = validReq(100L);
            req.setSummaryAssessment("    ");
            service.saveGeneralExamination(req);
            assertNull(v.getClinicalExam().getSummaryAssessment());
        }

        @Test @DisplayName("UTCID10 (B) - InitialSymptoms có khoảng trắng đầu cuối được trim sạch")
        void utcid10_initialSymptomsTrimmed() {
            Visit v = activeVisit();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            GeneralExaminationRequestDTO req = validReq(100L);
            req.setInitialSymptoms("  Đau răng khôn  ");
            service.saveGeneralExamination(req);
            assertEquals("Đau răng khôn", v.getInitialSymptoms());
        }
    }

    // -------------------------------------------------------------------------
    // 2. CompleteExam — DiagnosisServiceImpl.completeClinicalExamination
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("CompleteExam")
    class CompleteExam {

        @Mock ExaminationDiagnosisRepository diagnosisRepository;
        @Mock VisitRepository visitRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock VisitPrescriptionStore prescriptionRepository;
        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock AppointmentRepository appointmentRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock InvoiceRepository invoiceRepository;
        @Mock ClinicalExaminationBootstrapService examinations;

        private DiagnosisServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new DiagnosisServiceImpl(
                    diagnosisRepository, visitRepository, staffProfileRepository,
                    performedServiceRepository, prescriptionRepository, treatmentPlanRepository,
                    appointmentRepository, patientProfileRepository, invoiceRepository, examinations);
        }

        private Visit inExamVisit() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            return visit(100L, b, p, doc, VisitStatus.IN_EXAM);
        }

        private ExaminationDiagnosis mainDiag(Visit v) {
            ExaminationDiagnosis d = new ExaminationDiagnosis();
            d.setDiagnosisId(1L);
            d.setVisit(v);
            d.setDiagnosisText("Sâu ngà răng 36");
            d.setDiagnosisType(DiagnosisType.MAIN);
            d.setToothNumbers("36");
            return d;
        }

        @Test @DisplayName("UTCID01 (N) - Hoàn tất khám không phát sinh chi phí chuyển COMPLETED")
        void utcid01_completeNoFeeToCompleted() {
            Visit v = inExamVisit();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of());
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Visit res = service.completeClinicalExamination(100L, "Ổn định");
            assertEquals(VisitStatus.COMPLETED, res.getStatus());
        }

        @Test @DisplayName("UTCID02 (N) - Hoàn tất khám có thủ thuật thu phí chuyển WAITING_PAYMENT")
        void utcid02_completeWithFeeToWaitingPayment() {
            Visit v = inExamVisit();
            PerformedService ps = new PerformedService();
            ps.setPerformedId(10L);
            ps.setVisit(v);
            ps.setStatus(PerformedServiceStatus.COMPLETED);
            ps.setFinalPrice(new BigDecimal("500000"));
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of(ps));
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Visit res = service.completeClinicalExamination(100L, "Đã trám");
            assertEquals(VisitStatus.WAITING_PAYMENT, res.getStatus());
        }

        @Test @DisplayName("UTCID03 (N) - Hoàn tất khám có đơn thuốc chuyển WAITING_PAYMENT")
        void utcid03_completeWithPrescriptionToWaitingPayment() {
            Visit v = inExamVisit();
            PrescriptionItemVO item = new PrescriptionItemVO();
            item.setQuantity(BigDecimal.TEN);
            item.setUnitPrice(new BigDecimal("5000"));
            PrescriptionEntryVO rx = new PrescriptionEntryVO();
            rx.setStatus(PrescriptionStatus.PRESCRIBED);
            rx.setItems(List.of(item));

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of());
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of(rx));
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Visit res = service.completeClinicalExamination(100L, "Kê đơn");
            assertEquals(VisitStatus.WAITING_PAYMENT, res.getStatus());
        }

        @Test @DisplayName("UTCID04 (N) - Tự động lưu doctorNotes vào summaryAssessment khi hoàn tất")
        void utcid04_saveDoctorNotesIntoExamSummary() {
            Visit v = inExamVisit();
            VisitClinicalExamVO exam = new VisitClinicalExamVO();
            exam.setExamInitialized(true);
            v.setClinicalExam(exam);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of());
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.completeClinicalExamination(100L, "Theo dõi thêm 7 ngày");
            assertEquals("Theo dõi thêm 7 ngày", v.getClinicalExam().getSummaryAssessment());
        }

        @Test @DisplayName("UTCID05 (A) - Chặn hoàn tất khi ca khám đã ở trạng thái WAITING_PAYMENT")
        void utcid05_blockIfAlreadyWaitingPayment() {
            Visit v = inExamVisit();
            v.setStatus(VisitStatus.WAITING_PAYMENT);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            assertThrows(IllegalStateException.class, () -> service.completeClinicalExamination(100L, "Notes"));
        }

        @Test @DisplayName("UTCID06 (A) - Từ chối khi không tìm thấy ca khám")
        void utcid06_rejectVisitNotFound() {
            when(visitRepository.findById(999L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class, () -> service.completeClinicalExamination(999L, "Notes"));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn hoàn tất khi Visit đã CANCELLED")
        void utcid07_blockIfVisitCancelled() {
            Visit v = inExamVisit();
            v.setStatus(VisitStatus.CANCELLED);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            assertThrows(IllegalStateException.class, () -> service.completeClinicalExamination(100L, "Notes"));
        }

        @Test @DisplayName("UTCID08 (A) - Chặn hoàn tất khi EmrRecord đã khóa chờ ký")
        void utcid08_blockIfEmrLocked() {
            Visit v = inExamVisit();
            v.setEmrRecord(EmrRecordVO.builder().status(EmrRecordStatus.DOCTOR_SIGNATURE_PENDING).build());
            v.syncEmrStatus();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of());
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            assertThrows(IllegalStateException.class, () -> service.completeClinicalExamination(100L, "Notes"));
        }

        @Test @DisplayName("UTCID09 (B) - Chỉ có dịch vụ thuộc KHDT trả góp không tạo hóa đơn lẻ -> COMPLETED")
        void utcid09_installmentPlanServiceOnlyToCompleted() {
            Visit v = inExamVisit();
            TreatmentPlan plan = new TreatmentPlan();
            plan.setIsInstallment(true);
            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setTreatmentPlan(plan);
            PerformedService ps = new PerformedService();
            ps.setPerformedId(10L);
            ps.setVisit(v);
            ps.setPlanItem(item);
            ps.setStatus(PerformedServiceStatus.COMPLETED);
            ps.setFinalPrice(new BigDecimal("2000000"));

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of(ps));
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            Visit res = service.completeClinicalExamination(100L, null);
            assertEquals(VisitStatus.COMPLETED, res.getStatus());
        }

        @Test @DisplayName("UTCID10 (B) - doctorNotes null vẫn tự tổng hợp summaryAssessment từ chẩn đoán")
        void utcid10_autoSummaryFromDiagnosesWhenNotesNull() {
            Visit v = inExamVisit();
            VisitClinicalExamVO exam = new VisitClinicalExamVO();
            exam.setExamInitialized(true);
            v.setClinicalExam(exam);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(diagnosisRepository.findByVisitVisitId(100L)).thenReturn(List.of(mainDiag(v)));
            when(performedServiceRepository.findByVisitIdWithDetails(100L)).thenReturn(List.of());
            when(prescriptionRepository.findByVisitId(100L)).thenReturn(List.of());
            when(visitRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.completeClinicalExamination(100L, null);
            assertNotNull(v.getClinicalExam().getSummaryAssessment());
            assertTrue(v.getClinicalExam().getSummaryAssessment().contains("Sâu ngà răng 36"));
        }
    }

    // -------------------------------------------------------------------------
    // 3. CreatePerformedSvc — PerformedServiceServiceImpl.createPerformedService
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("CreatePerformedSvc")
    class CreatePerformedSvc {

        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock ServiceRepository serviceRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock VisitRepository visitRepository;
        @Mock TreatmentPlanItemRepository treatmentPlanItemRepository;
        @Mock TreatmentPlanStore treatmentPlanStore;
        @Mock TreatmentPlanRepository treatmentPlanRepository;

        private PerformedServiceServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new PerformedServiceServiceImpl(
                    performedServiceRepository, serviceRepository, staffProfileRepository,
                    visitRepository, treatmentPlanItemRepository, treatmentPlanStore, treatmentPlanRepository);
        }

        private PerformedServiceRequestDTO req(Long visitId, Long svcId, Long docId) {
            PerformedServiceRequestDTO dto = new PerformedServiceRequestDTO();
            dto.setVisitId(visitId);
            dto.setServiceId(svcId);
            dto.setDoctorId(docId);
            dto.setQuantity(BigDecimal.ONE);
            dto.setToothNumbers("36");
            return dto;
        }

        @Test @DisplayName("UTCID01 (N) - Tạo dịch vụ thực hiện hợp lệ, tính đúng finalPrice = qty*unit - discount")
        void utcid01_createValidPerformedService() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám răng Composite", new BigDecimal("500000"));

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceRequestDTO dto = req(100L, 1L, 2L);
            dto.setQuantity(new BigDecimal("2"));
            dto.setUnitPrice(new BigDecimal("500000"));
            dto.setDiscountAmount(new BigDecimal("100000"));

            PerformedServiceResponseDTO res = service.createPerformedService(dto);
            assertEquals(0, new BigDecimal("900000").compareTo(res.getFinalPrice()));
        }

        @Test @DisplayName("UTCID02 (N) - Liên kết planItemId tự động cập nhật trạng thái COMPLETED cho bước")
        void utcid02_linkPlanItemMarksCompleted() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));

            TreatmentPlan plan = new TreatmentPlan();
            plan.setPlanId(50L);
            plan.setPatientProfile(p);
            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setPlanItemId(500L);
            item.setTreatmentPlan(plan);
            item.setStatus(TreatmentPlanItemStatus.PLANNED);

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanItemRepository.findById(500L)).thenReturn(Optional.of(item));
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceRequestDTO dto = req(100L, 1L, 2L);
            dto.setPlanItemId(500L);
            service.createPerformedService(dto);

            assertEquals(TreatmentPlanItemStatus.COMPLETED, item.getStatus());
            verify(treatmentPlanItemRepository).save(item);
        }

        @Test @DisplayName("UTCID03 (N) - Tự lấy basePrice khi unitPrice không truyền")
        void utcid03_fallbackToServiceBasePrice() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Cạo vôi", new BigDecimal("300000"));

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceResponseDTO res = service.createPerformedService(req(100L, 1L, 2L));
            assertEquals(0, new BigDecimal("300000").compareTo(res.getUnitPrice()));
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi không tìm thấy ca khám")
        void utcid04_rejectVisitNotFound() {
            when(visitRepository.lockById(999L)).thenReturn(Optional.empty());
            when(visitRepository.findById(999L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class, () -> service.createPerformedService(req(999L, 1L, 2L)));
        }

        @Test @DisplayName("UTCID05 (A) - Chặn thêm dịch vụ khi Visit đang WAITING_PAYMENT")
        void utcid05_blockWhenWaitingPayment() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.WAITING_PAYMENT);
            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            assertThrows(IllegalStateException.class, () -> service.createPerformedService(req(100L, 1L, 2L)));
        }

        @Test @DisplayName("UTCID06 (A) - Chặn chỉ định dịch vụ đang INACTIVE")
        void utcid06_blockInactiveService() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Ngưng dùng", BigDecimal.TEN);
            s.setStatus(ServiceStatus.INACTIVE);
            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            assertThrows(IllegalStateException.class, () -> service.createPerformedService(req(100L, 1L, 2L)));
        }

        @Test @DisplayName("UTCID07 (A) - Từ chối khi bác sĩ thực hiện đang INACTIVE")
        void utcid07_blockInactiveDoctor() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            doc.setStatus(StaffStatus.INACTIVE);
            Visit v = visit(100L, b, patient(1L, b), doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám", new BigDecimal("500000"));
            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            assertThrows(IllegalArgumentException.class, () -> service.createPerformedService(req(100L, 1L, 2L)));
        }

        @Test @DisplayName("UTCID08 (B) - Discount lớn hơn tổng tiền tự giới hạn finalPrice >= 0")
        void utcid08_discountClampedToZero() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, patient(1L, b), doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám", new BigDecimal("500000"));

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceRequestDTO dto = req(100L, 1L, 2L);
            dto.setDiscountAmount(new BigDecimal("9999999"));
            PerformedServiceResponseDTO res = service.createPerformedService(dto);
            assertEquals(0, BigDecimal.ZERO.compareTo(res.getFinalPrice()));
        }

        @Test @DisplayName("UTCID09 (B) - Quantity null hoặc <= 0 tự chuẩn hóa về 1")
        void utcid09_nullQuantityNormalizedToOne() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, patient(1L, b), doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám", new BigDecimal("500000"));

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceRequestDTO dto = req(100L, 1L, 2L);
            dto.setQuantity(null);
            PerformedServiceResponseDTO res = service.createPerformedService(dto);
            assertEquals(0, BigDecimal.ONE.compareTo(res.getQuantity()));
        }

        @Test @DisplayName("UTCID10 (B) - AssistantId không tồn tại vẫn tạo dịch vụ bình thường (assistant = null)")
        void utcid10_missingAssistantIgnoredSafely() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, patient(1L, b), doc, VisitStatus.IN_EXAM);
            Service s = dentalService(1L, "Trám", new BigDecimal("500000"));

            when(visitRepository.lockById(100L)).thenReturn(Optional.of(v));
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(s));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(staffProfileRepository.findById(999L)).thenReturn(Optional.empty());
            when(performedServiceRepository.save(any())).thenAnswer(inv -> {
                PerformedService ps = inv.getArgument(0);
                ps.setPerformedId(10L);
                return ps;
            });

            PerformedServiceRequestDTO dto = req(100L, 1L, 2L);
            dto.setAssistantId(999L);
            PerformedServiceResponseDTO res = service.createPerformedService(dto);
            assertNotNull(res);
            assertNull(res.getAssistantId());
        }
    }

    // -------------------------------------------------------------------------
    // 4. CreatePlan — TreatmentPlanServiceImpl.createPlan
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("CreatePlan")
    class CreatePlan {

        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock TreatmentPlanItemRepository treatmentPlanItemRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock BranchRepository branchRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock ServiceRepository serviceRepository;
        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock InvoiceItemRepository invoiceItemRepository;
        @Mock TreatmentPlanStore treatmentPlanStore;

        private TreatmentPlanServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new TreatmentPlanServiceImpl(
                    treatmentPlanRepository, treatmentPlanItemRepository, patientProfileRepository,
                    branchRepository, staffProfileRepository, serviceRepository,
                    performedServiceRepository, invoiceItemRepository, treatmentPlanStore);
            lenient().when(treatmentPlanStore.nextStageId()).thenReturn(1001L, 1002L, 1003L);
            lenient().when(treatmentPlanStore.nextInstallmentId()).thenReturn(2001L, 2002L);
        }

        private TreatmentPlanRequestDTO validPlanReq() {
            TreatmentPlanItemRequestDTO item = new TreatmentPlanItemRequestDTO();
            item.setStepName("Trám răng Composite");
            item.setQuantity(BigDecimal.ONE);
            item.setEstimatedPrice(new BigDecimal("500000"));
            item.setDiscountAmount(BigDecimal.ZERO);

            TreatmentPlanStageRequestDTO stage = new TreatmentPlanStageRequestDTO();
            stage.setStageName("Giai đoạn 1");
            stage.setStageOrder(1);
            stage.setItems(List.of(item));

            TreatmentPlanRequestDTO req = new TreatmentPlanRequestDTO();
            req.setPatientId(1L);
            req.setBranchId(1L);
            req.setDoctorId(2L);
            req.setPlanName("Kế hoạch điều trị tổng quát");
            req.setStatus("PROPOSED");
            req.setStages(List.of(stage));
            return req;
        }

        @Test @DisplayName("UTCID01 (N) - Tạo kế hoạch điều trị hợp lệ kèm giai đoạn và chi phí")
        void utcid01_createValidPlan() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanResponseDTO res = service.createPlan(validPlanReq());
            assertEquals("Kế hoạch điều trị tổng quát", res.getPlanName());
            assertEquals(0, new BigDecimal("500000").compareTo(res.getFinalEstimatedCost()));
        }

        @Test @DisplayName("UTCID02 (N) - Tự dùng preferredBranch của bệnh nhân khi branchId null")
        void utcid02_fallbackToPreferredBranch() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setBranchId(null);
            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertEquals(1L, res.getBranchId());
        }

        @Test @DisplayName("UTCID03 (N) - Lưu kế hoạch trả góp với danh sách đợt installments")
        void utcid03_createInstallmentPlan() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanInstallmentRequestDTO inst = new TreatmentPlanInstallmentRequestDTO();
            inst.setInstallmentOrder(1);
            inst.setInstallmentName("Đợt 1");
            inst.setAmount(new BigDecimal("500000"));
            inst.setDueDate(LocalDate.now().plusDays(7).toString());

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setIsInstallment(true);
            req.setInstallments(List.of(inst));

            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertTrue(Boolean.TRUE.equals(res.getIsInstallment()));
            assertFalse(res.getInstallments().isEmpty());
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi patientId null")
        void utcid04_rejectNullPatientId() {
            TreatmentPlanRequestDTO req = validPlanReq();
            req.setPatientId(null);
            assertThrows(IllegalArgumentException.class, () -> service.createPlan(req));
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi không tìm thấy hồ sơ bệnh nhân")
        void utcid05_rejectPatientNotFound() {
            when(patientProfileRepository.findById(999L)).thenReturn(Optional.empty());
            TreatmentPlanRequestDTO req = validPlanReq();
            req.setPatientId(999L);
            assertThrows(IllegalArgumentException.class, () -> service.createPlan(req));
        }

        @Test @DisplayName("UTCID06 (A) - Từ chối khi hệ thống chưa có chi nhánh nào")
        void utcid06_rejectWhenNoBranchAvailable() {
            PatientProfile p = patient(1L, null);
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findAll()).thenReturn(List.of());
            TreatmentPlanRequestDTO req = validPlanReq();
            req.setBranchId(null);
            assertThrows(IllegalStateException.class, () -> service.createPlan(req));
        }

        @Test @DisplayName("UTCID07 (B) - Tên kế hoạch rỗng tự gán tên mặc định")
        void utcid07_blankPlanNameDefaults() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setPlanName("   ");
            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertNotNull(res.getPlanName());
            assertFalse(res.getPlanName().isBlank());
        }

        @Test @DisplayName("UTCID08 (B) - Status không hợp lệ tự fallback về PROPOSED")
        void utcid08_invalidStatusFallbacksToProposed() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setStatus("UNKNOWN_XYZ");
            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertEquals("PROPOSED", res.getStatus());
        }

        @Test @DisplayName("UTCID09 (B) - Ngày expectedEndDate sai định dạng tự fallback +7 ngày")
        void utcid09_invalidExpectedDateFallbacks() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setExpectedEndDate("invalid-date");
            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertNotNull(res.getExpectedEndDate());
        }

        @Test @DisplayName("UTCID10 (B) - Kế hoạch không có giai đoạn nào vẫn tạo thành công với tổng 0")
        void utcid10_emptyStagesCreatesZeroTotalPlan() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(p));
            when(branchRepository.findById(1L)).thenReturn(Optional.of(b));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> {
                TreatmentPlan tp = inv.getArgument(0);
                tp.setPlanId(100L);
                return tp;
            });

            TreatmentPlanRequestDTO req = validPlanReq();
            req.setStages(List.of());
            TreatmentPlanResponseDTO res = service.createPlan(req);
            assertEquals(0, BigDecimal.ZERO.compareTo(res.getFinalEstimatedCost()));
        }
    }

    // -------------------------------------------------------------------------
    // 5. CancelPerformedSvc — PerformedServiceServiceImpl.cancelPerformedService
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("CancelPerformedSvc")
    class CancelPerformedSvc {

        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock ServiceRepository serviceRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock VisitRepository visitRepository;
        @Mock TreatmentPlanItemRepository treatmentPlanItemRepository;
        @Mock TreatmentPlanStore treatmentPlanStore;
        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock InvoiceItemRepository invoiceItemRepository;

        private PerformedServiceServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new PerformedServiceServiceImpl(
                    performedServiceRepository, serviceRepository, staffProfileRepository,
                    visitRepository, treatmentPlanItemRepository, treatmentPlanStore, treatmentPlanRepository);
            org.springframework.test.util.ReflectionTestUtils.setField(service, "invoiceItemRepository", invoiceItemRepository);
        }

        private PerformedService activePs(Long psId, Visit v) {
            PerformedService ps = new PerformedService();
            ps.setPerformedId(psId);
            ps.setVisit(v);
            ps.setStatus(PerformedServiceStatus.COMPLETED);
            ps.setFinalPrice(new BigDecimal("300000"));
            return ps;
        }

        @Test @DisplayName("UTCID01 (N) - Hủy dịch vụ hợp lệ chưa có hóa đơn/hoa hồng sẽ xóa bản ghi")
        void utcid01_cancelValidService() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));
            when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(10L)).thenReturn(false);

            service.cancelPerformedService(10L);
            verify(performedServiceRepository).delete(ps);
        }

        @Test @DisplayName("UTCID02 (N) - Hủy dịch vụ đã CANCELLED trước đó trả về idempotent")
        void utcid02_cancelAlreadyCancelledIsIdempotent() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            PerformedService ps = activePs(10L, v);
            ps.setStatus(PerformedServiceStatus.CANCELLED);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));

            service.cancelPerformedService(10L);
            verify(performedServiceRepository, never()).save(any());
        }

        @Test @DisplayName("UTCID03 (N) - Hủy dịch vụ gắn planItem hoàn tác item về PLANNED")
        void utcid03_cancelRevertsLinkedPlanItem() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setPlanItemId(500L);
            item.setStatus(TreatmentPlanItemStatus.COMPLETED);
            PerformedService ps = activePs(10L, v);
            ps.setPlanItem(item);

            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));
            when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(10L)).thenReturn(false);
            when(performedServiceRepository.findByPlanItem_PlanItemIdAndStatusNot(500L, PerformedServiceStatus.CANCELLED))
                    .thenReturn(List.of(ps));

            service.cancelPerformedService(10L);
            assertEquals(TreatmentPlanItemStatus.PLANNED, item.getStatus());
            verify(treatmentPlanItemRepository).save(item);
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi không tìm thấy performedId")
        void utcid04_rejectNotFound() {
            when(performedServiceRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());
            when(performedServiceRepository.findById(999L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class, () -> service.cancelPerformedService(999L));
        }

        @Test @DisplayName("UTCID05 (A) - Chặn hủy khi Visit đã WAITING_PAYMENT")
        void utcid05_blockWhenVisitWaitingPayment() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.WAITING_PAYMENT);
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));
            assertThrows(IllegalStateException.class, () -> service.cancelPerformedService(10L));
        }

        @Test @DisplayName("UTCID06 (A) - Chặn hủy khi dịch vụ đã xuất hóa đơn còn hiệu lực")
        void utcid06_blockWhenInvoiced() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));
            when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(10L)).thenReturn(true);
            assertThrows(IllegalStateException.class, () -> service.cancelPerformedService(10L));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn hủy khi EMR đã khóa SIGNED")
        void utcid07_blockWhenEmrSigned() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            v.setEmrRecord(EmrRecordVO.builder().status(EmrRecordStatus.SIGNED).build());
            v.syncEmrStatus();
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));
            assertThrows(IllegalStateException.class, () -> service.cancelPerformedService(10L));
        }

        @Test @DisplayName("UTCID08 (B) - Còn dịch vụ khác đang active trên cùng planItem thì không hoàn tác planItem")
        void utcid08_keepPlanItemWhenOtherActiveExists() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setPlanItemId(500L);
            item.setStatus(TreatmentPlanItemStatus.COMPLETED);
            PerformedService ps1 = activePs(10L, v);
            ps1.setPlanItem(item);
            PerformedService ps2 = activePs(11L, v);
            ps2.setPlanItem(item);

            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps1));
            when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(10L)).thenReturn(false);
            when(performedServiceRepository.findByPlanItem_PlanItemIdAndStatusNot(500L, PerformedServiceStatus.CANCELLED))
                    .thenReturn(List.of(ps1, ps2));

            service.cancelPerformedService(10L);
            assertEquals(TreatmentPlanItemStatus.COMPLETED, item.getStatus());
        }

        @Test @DisplayName("UTCID09 (B) - Fallback sang findById khi findByIdForUpdate trả rỗng")
        void utcid09_fallbackToFindById() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.empty());
            when(performedServiceRepository.findById(10L)).thenReturn(Optional.of(ps));
            when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(10L)).thenReturn(false);

            service.cancelPerformedService(10L);
            verify(performedServiceRepository).delete(ps);
        }

        @Test @DisplayName("UTCID10 (B) - Hủy khi invoiceItemRepository null vẫn hoàn thành bình thường")
        void utcid10_cancelWithoutInvoiceRepo() {
            org.springframework.test.util.ReflectionTestUtils.setField(service, "invoiceItemRepository", null);
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            PerformedService ps = activePs(10L, v);
            when(performedServiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(ps));

            service.cancelPerformedService(10L);
            verify(performedServiceRepository).delete(ps);
        }
    }

    // -------------------------------------------------------------------------
    // 6. UpdateStageStatus — TreatmentPlanServiceImpl.updateStageStatus
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("UpdateStageStatus")
    class UpdateStageStatus {

        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock TreatmentPlanItemRepository treatmentPlanItemRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock BranchRepository branchRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock ServiceRepository serviceRepository;
        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock InvoiceItemRepository invoiceItemRepository;
        @Mock TreatmentPlanStore treatmentPlanStore;

        private TreatmentPlanServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new TreatmentPlanServiceImpl(
                    treatmentPlanRepository, treatmentPlanItemRepository, patientProfileRepository,
                    branchRepository, staffProfileRepository, serviceRepository,
                    performedServiceRepository, invoiceItemRepository, treatmentPlanStore);
        }

        private TreatmentPlanStageVO buildStage(Long stageId, TreatmentPlanStageStatus st) {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");

            TreatmentPlan plan = new TreatmentPlan();
            plan.setPlanId(100L);
            plan.setPlanCode("KH-01");
            plan.setPatientProfile(p);
            plan.setBranch(b);
            plan.setDoctor(doc);
            plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);

            TreatmentPlanStageVO stage = new TreatmentPlanStageVO();
            stage.setStageId(stageId);
            stage.setStageOrder(1);
            stage.setStageName("Giai đoạn 1");
            stage.setStatus(st);
            stage.setPlan(plan);
            plan.setStagesMeta(List.of(stage));
            return stage;
        }

        @Test @DisplayName("UTCID01 (N) - Chuyển giai đoạn sang COMPLETED cập nhật completedAt")
        void utcid01_completeStageSetsTimestamp() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.IN_PROGRESS);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            TreatmentPlanResponseDTO res = service.updateStageStatus(200L, "COMPLETED");
            assertEquals(TreatmentPlanStageStatus.COMPLETED, stage.getStatus());
            assertNotNull(stage.getCompletedAt());
            assertNotNull(res);
        }

        @Test @DisplayName("UTCID02 (N) - Chuyển giai đoạn sang IN_PROGRESS")
        void utcid02_markInProgress() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.PENDING);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.updateStageStatus(200L, "IN_PROGRESS");
            assertEquals(TreatmentPlanStageStatus.IN_PROGRESS, stage.getStatus());
        }

        @Test @DisplayName("UTCID03 (N) - Chuyển giai đoạn về PENDING xóa completedAt")
        void utcid03_revertToPendingClearsCompletedAt() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.COMPLETED);
            stage.setCompletedAt(LocalDateTime.now());
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.updateStageStatus(200L, "PENDING");
            assertEquals(TreatmentPlanStageStatus.PENDING, stage.getStatus());
            assertNull(stage.getCompletedAt());
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi không tìm thấy stageId")
        void utcid04_rejectMissingStage() {
            when(treatmentPlanStore.findStageById(999L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class, () -> service.updateStageStatus(999L, "COMPLETED"));
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi status không hợp lệ")
        void utcid05_rejectInvalidStatus() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.PENDING);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            assertThrows(IllegalArgumentException.class, () -> service.updateStageStatus(200L, "BAD_STATUS"));
        }

        @Test @DisplayName("UTCID06 (A) - Chặn cập nhật khi kế hoạch đã CANCELLED")
        void utcid06_blockCancelledPlan() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.PENDING);
            stage.getPlan().setStatus(TreatmentPlanStatus.CANCELLED);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            assertThrows(IllegalStateException.class, () -> service.updateStageStatus(200L, "COMPLETED"));
        }

        @Test @DisplayName("UTCID07 (A) - Từ chối khi statusStr null hoặc rỗng")
        void utcid07_rejectNullStatus() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.PENDING);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            assertThrows(IllegalArgumentException.class, () -> service.updateStageStatus(200L, null));
        }

        @Test @DisplayName("UTCID08 (B) - Status chữ thường có khoảng trắng vẫn parse hợp lệ")
        void utcid08_lowercaseStatusTrimmed() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.PENDING);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.updateStageStatus(200L, "  completed ");
            assertEquals(TreatmentPlanStageStatus.COMPLETED, stage.getStatus());
        }

        @Test @DisplayName("UTCID09 (B) - Tất cả giai đoạn COMPLETED tự chuyển kế hoạch sang COMPLETED")
        void utcid09_allStagesCompletedCompletesPlan() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.IN_PROGRESS);
            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.updateStageStatus(200L, "COMPLETED");
            assertEquals(TreatmentPlanStatus.COMPLETED, stage.getPlan().getStatus());
        }

        @Test @DisplayName("UTCID10 (B) - Giai đoạn có item con PLANNED được đồng bộ COMPLETED khi hoàn thành giai đoạn")
        void utcid10_completingStageCompletesChildItems() {
            TreatmentPlanStageVO stage = buildStage(200L, TreatmentPlanStageStatus.IN_PROGRESS);
            TreatmentPlanItem item = new TreatmentPlanItem();
            item.setPlanItemId(500L);
            item.setTreatmentPlan(stage.getPlan());
            item.setStatus(TreatmentPlanItemStatus.PLANNED);
            stage.setItems(List.of(item));

            when(treatmentPlanStore.findStageById(200L)).thenReturn(Optional.of(stage));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.updateStageStatus(200L, "COMPLETED");
            assertEquals(TreatmentPlanItemStatus.COMPLETED, item.getStatus());
        }
    }

    // -------------------------------------------------------------------------
    // 7. RecordInstallment — TreatmentPlanServiceImpl.recordInstallmentPayment
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("RecordInstallment")
    class RecordInstallment {

        @Mock TreatmentPlanRepository treatmentPlanRepository;
        @Mock TreatmentPlanItemRepository treatmentPlanItemRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock BranchRepository branchRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock ServiceRepository serviceRepository;
        @Mock PerformedServiceRepository performedServiceRepository;
        @Mock InvoiceItemRepository invoiceItemRepository;
        @Mock TreatmentPlanStore treatmentPlanStore;

        private TreatmentPlanServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new TreatmentPlanServiceImpl(
                    treatmentPlanRepository, treatmentPlanItemRepository, patientProfileRepository,
                    branchRepository, staffProfileRepository, serviceRepository,
                    performedServiceRepository, invoiceItemRepository, treatmentPlanStore);
        }

        private TreatmentPlan installmentPlan(BigDecimal total, BigDecimal paid) {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");

            TreatmentPlanInstallmentVO inst1 = new TreatmentPlanInstallmentVO();
            inst1.setInstallmentId(1L);
            inst1.setInstallmentOrder(1);
            inst1.setInstallmentName("Đợt 1");
            inst1.setAmount(new BigDecimal("1000000"));
            inst1.setPaidAmount(BigDecimal.ZERO);
            inst1.setStatus(TreatmentPlanInstallmentStatus.PENDING);

            TreatmentPlanInstallmentVO inst2 = new TreatmentPlanInstallmentVO();
            inst2.setInstallmentId(2L);
            inst2.setInstallmentOrder(2);
            inst2.setInstallmentName("Đợt 2");
            inst2.setAmount(new BigDecimal("1000000"));
            inst2.setPaidAmount(BigDecimal.ZERO);
            inst2.setStatus(TreatmentPlanInstallmentStatus.PENDING);

            TreatmentPlan plan = new TreatmentPlan();
            plan.setPlanId(100L);
            plan.setPlanCode("KH-100");
            plan.setPatientProfile(p);
            plan.setBranch(b);
            plan.setDoctor(doc);
            plan.setIsInstallment(true);
            plan.setFinalEstimatedCost(total);
            plan.setTotalPaidAmount(paid);
            plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
            plan.setInstallmentsSchedule(List.of(inst1, inst2));
            return plan;
        }

        @Test @DisplayName("UTCID01 (N) - Thu đủ 1 đợt chuyển trạng thái đợt sang PAID")
        void utcid01_payFullFirstInstallment() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            TreatmentPlanResponseDTO res = service.recordInstallmentPayment(100L, new BigDecimal("1000000"), null);
            assertEquals(0, new BigDecimal("1000000").compareTo(res.getTotalPaidAmount()));
            assertEquals(TreatmentPlanInstallmentStatus.PAID, plan.getInstallments().get(0).getStatus());
        }

        @Test @DisplayName("UTCID02 (N) - Thu vượt 1 đợt tự phân bổ phần dư sang đợt kế tiếp")
        void utcid02_overpayAllocatesToNextInstallment() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.recordInstallmentPayment(100L, new BigDecimal("1500000"), null);
            assertEquals(TreatmentPlanInstallmentStatus.PAID, plan.getInstallments().get(0).getStatus());
            assertEquals(TreatmentPlanInstallmentStatus.PARTIAL, plan.getInstallments().get(1).getStatus());
        }

        @Test @DisplayName("UTCID03 (N) - Thu ít hơn mức đợt đặt trạng thái PARTIAL")
        void utcid03_partialPaymentSetsPartialStatus() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.recordInstallmentPayment(100L, new BigDecimal("400000"), null);
            assertEquals(TreatmentPlanInstallmentStatus.PARTIAL, plan.getInstallments().get(0).getStatus());
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi không tìm thấy kế hoạch")
        void utcid04_rejectPlanNotFound() {
            when(treatmentPlanRepository.findById(999L)).thenReturn(Optional.empty());
            assertThrows(IllegalArgumentException.class,
                    () -> service.recordInstallmentPayment(999L, new BigDecimal("500000"), null));
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi số tiền thu <= 0")
        void utcid05_rejectNonPositiveAmount() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            lenient().when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            assertThrows(IllegalArgumentException.class,
                    () -> service.recordInstallmentPayment(100L, BigDecimal.ZERO, null));
        }

        @Test @DisplayName("UTCID06 (A) - Chặn thu tiền khi kế hoạch đã CANCELLED")
        void utcid06_blockCancelledPlan() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            plan.setStatus(TreatmentPlanStatus.CANCELLED);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            assertThrows(IllegalStateException.class,
                    () -> service.recordInstallmentPayment(100L, new BigDecimal("500000"), null));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn thu tiền vượt quá số dư còn lại của kế hoạch")
        void utcid07_blockOverRemainingBalance() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), new BigDecimal("1500000"));
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            assertThrows(IllegalArgumentException.class,
                    () -> service.recordInstallmentPayment(100L, new BigDecimal("600000"), null));
        }

        @Test @DisplayName("UTCID08 (B) - Thu đúng bằng số dư còn lại hoàn tất thanh toán kế hoạch")
        void utcid08_exactRemainingAmountPaidInFull() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), new BigDecimal("1000000"));
            plan.getInstallments().get(0).setPaidAmount(new BigDecimal("1000000"));
            plan.getInstallments().get(0).setStatus(TreatmentPlanInstallmentStatus.PAID);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            TreatmentPlanResponseDTO res = service.recordInstallmentPayment(100L, new BigDecimal("1000000"), null);
            assertEquals(0, new BigDecimal("2000000").compareTo(res.getTotalPaidAmount()));
        }

        @Test @DisplayName("UTCID09 (B) - Kế hoạch chưa có lịch trả góp vẫn cộng được totalPaidAmount")
        void utcid09_planWithoutScheduleStillTracksTotalPaid() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            plan.setInstallmentsSchedule(List.of());
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            TreatmentPlanResponseDTO res = service.recordInstallmentPayment(100L, new BigDecimal("500000"), null);
            assertEquals(0, new BigDecimal("500000").compareTo(res.getTotalPaidAmount()));
        }

        @Test @DisplayName("UTCID10 (B) - Kế hoạch đang PROPOSED khi thu tiền tự chuyển IN_PROGRESS")
        void utcid10_proposedPlanMovesToInProgressOnPayment() {
            TreatmentPlan plan = installmentPlan(new BigDecimal("2000000"), BigDecimal.ZERO);
            plan.setStatus(TreatmentPlanStatus.PROPOSED);
            when(treatmentPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
            when(treatmentPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.recordInstallmentPayment(100L, new BigDecimal("500000"), null);
            assertEquals(TreatmentPlanStatus.IN_PROGRESS, plan.getStatus());
        }
    }

    // -------------------------------------------------------------------------
    // 8. CreatePrescription — PrescriptionServiceImpl.createPrescription
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("CreatePrescription")
    class CreatePrescription {

        @Mock VisitPrescriptionStore visitPrescriptionStore;
        @Mock InventoryItemRepository inventoryItemRepository;
        @Mock VisitRepository visitRepository;
        @Mock StaffProfileRepository staffProfileRepository;
        @Mock PatientProfileRepository patientProfileRepository;
        @Mock InventoryBatchRepository inventoryBatchRepository;
        @Mock StockMovementRepository stockMovementRepository;

        private PrescriptionServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new PrescriptionServiceImpl(
                    visitPrescriptionStore, inventoryItemRepository, visitRepository,
                    staffProfileRepository, patientProfileRepository,
                    inventoryBatchRepository, stockMovementRepository);
            lenient().when(visitPrescriptionStore.nextPrescriptionId()).thenReturn(301L);
            lenient().when(visitPrescriptionStore.nextItemId()).thenReturn(401L, 402L);
        }

        private PrescriptionRequestDTO validRxReq(Long visitId, Long medId, BigDecimal qty) {
            PrescriptionItemRequestDTO item = new PrescriptionItemRequestDTO();
            item.setMedicationId(medId);
            item.setQuantity(qty);
            item.setDosage("1 viên x 2 lần/ngày");
            item.setDurationDays(5);

            PrescriptionRequestDTO req = new PrescriptionRequestDTO();
            req.setVisitId(visitId);
            req.setPatientId(1L);
            req.setDoctorId(2L);
            req.setDiagnosisText("Viêm nha chu");
            req.setItems(List.of(item));
            return req;
        }

        @Test @DisplayName("UTCID01 (N) - Kê đơn thuốc hợp lệ lưu vào VisitPrescriptionStore")
        void utcid01_createValidPrescription() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Augmentin 625mg", new BigDecimal("5000"), true);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));
            when(inventoryBatchRepository.findByBranch_BranchIdAndInventoryItem_ItemIdAndStatusAndQtyOnHandGreaterThanOrderByExpiryDateAsc(
                    anyLong(), anyLong(), any(), any())).thenReturn(List.of());
            when(visitPrescriptionStore.saveEntry(eq(100L), any())).thenAnswer(inv -> inv.getArgument(1));

            PrescriptionResponseDTO res = service.createPrescription(validRxReq(100L, 10L, BigDecimal.TEN));
            assertNotNull(res);
            assertEquals(1, res.getItems().size());
        }

        @Test @DisplayName("UTCID02 (N) - Trùng clientRequestId trả về đơn thuốc đã lưu (idempotent)")
        void utcid02_idempotentClientRequestId() {
            PrescriptionEntryVO existing = new PrescriptionEntryVO();
            existing.setPrescriptionId(301L);
            existing.setPrescriptionCode("DT-301");
            when(visitPrescriptionStore.findByClientRequestId("REQ-123")).thenReturn(Optional.of(existing));

            PrescriptionRequestDTO req = validRxReq(100L, 10L, BigDecimal.TEN);
            req.setClientRequestId("REQ-123");
            PrescriptionResponseDTO res = service.createPrescription(req);
            assertEquals("DT-301", res.getPrescriptionCode());
            verify(visitPrescriptionStore, never()).saveEntry(anyLong(), any());
        }

        @Test @DisplayName("UTCID03 (N) - Không truyền doctorId tự lấy primaryDoctor của ca khám")
        void utcid03_fallbackToVisitPrimaryDoctor() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Efferalgan 500mg", new BigDecimal("3000"), true);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));
            when(inventoryBatchRepository.findByBranch_BranchIdAndInventoryItem_ItemIdAndStatusAndQtyOnHandGreaterThanOrderByExpiryDateAsc(
                    anyLong(), anyLong(), any(), any())).thenReturn(List.of());
            when(visitPrescriptionStore.saveEntry(eq(100L), any())).thenAnswer(inv -> inv.getArgument(1));

            PrescriptionRequestDTO req = validRxReq(100L, 10L, BigDecimal.TEN);
            req.setDoctorId(null);
            PrescriptionResponseDTO res = service.createPrescription(req);
            assertNotNull(res);
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi danh sách thuốc items rỗng")
        void utcid04_rejectEmptyItems() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));

            PrescriptionRequestDTO req = validRxReq(100L, 10L, BigDecimal.TEN);
            req.setItems(List.of());
            assertThrows(IllegalArgumentException.class, () -> service.createPrescription(req));
        }

        @Test @DisplayName("UTCID05 (A) - Chặn kê thuốc đang ngừng hoạt động (isActive=false)")
        void utcid05_rejectInactiveMedication() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Thuốc ngưng", new BigDecimal("5000"), false);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));

            assertThrows(IllegalStateException.class, () -> service.createPrescription(validRxReq(100L, 10L, BigDecimal.TEN)));
        }

        @Test @DisplayName("UTCID06 (A) - Từ chối khi số lượng thuốc <= 0")
        void utcid06_rejectNonPositiveQuantity() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Augmentin", new BigDecimal("5000"), true);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));

            assertThrows(IllegalArgumentException.class, () -> service.createPrescription(validRxReq(100L, 10L, BigDecimal.ZERO)));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn kê đơn khi EMR đã khóa/ký xác thực")
        void utcid07_blockWhenEmrLocked() {
            Branch b = branch(1L);
            Visit v = visit(100L, b, patient(1L, b), doctor(2L, 10L, b, "CCHN"), VisitStatus.IN_EXAM);
            v.setEmrRecord(EmrRecordVO.builder().status(EmrRecordStatus.SIGNED).build());
            v.syncEmrStatus();
            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));

            assertThrows(IllegalStateException.class, () -> service.createPrescription(validRxReq(100L, 10L, BigDecimal.TEN)));
        }

        @Test @DisplayName("UTCID08 (A) - Chặn kê đơn khi bệnh nhân có cảnh báo dị ứng nhưng chưa xác nhận")
        void utcid08_blockUnconfirmedAllergyWarning() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            p.setHasAllergies(true);
            p.setAllergyDetails("Penicillin");
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));

            PrescriptionRequestDTO req = validRxReq(100L, 10L, BigDecimal.TEN);
            req.setConfirmAllergyWarning(false);
            assertThrows(IllegalStateException.class, () -> service.createPrescription(req));
        }

        @Test @DisplayName("UTCID09 (B) - Xác nhận confirmAllergyWarning=true cho phép kê đơn dù có ghi chú dị ứng")
        void utcid09_allowWithAllergyConfirmation() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            p.setHasAllergies(true);
            p.setAllergyDetails("Penicillin");
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Efferalgan", new BigDecimal("3000"), true);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));
            when(inventoryBatchRepository.findByBranch_BranchIdAndInventoryItem_ItemIdAndStatusAndQtyOnHandGreaterThanOrderByExpiryDateAsc(
                    anyLong(), anyLong(), any(), any())).thenReturn(List.of());
            when(visitPrescriptionStore.saveEntry(eq(100L), any())).thenAnswer(inv -> inv.getArgument(1));

            PrescriptionRequestDTO req = validRxReq(100L, 10L, BigDecimal.TEN);
            req.setConfirmAllergyWarning(true);
            PrescriptionResponseDTO res = service.createPrescription(req);
            assertNotNull(res);
        }

        @Test @DisplayName("UTCID10 (B) - quantity null tự chuẩn hóa về 1 viên")
        void utcid10_nullQuantityNormalizedToOne() {
            Branch b = branch(1L);
            PatientProfile p = patient(1L, b);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN");
            Visit v = visit(100L, b, p, doc, VisitStatus.IN_EXAM);
            InventoryItem med = medicationItem(10L, "Efferalgan", new BigDecimal("3000"), true);

            when(visitRepository.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(doc));
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(med));
            when(inventoryBatchRepository.findByBranch_BranchIdAndInventoryItem_ItemIdAndStatusAndQtyOnHandGreaterThanOrderByExpiryDateAsc(
                    anyLong(), anyLong(), any(), any())).thenReturn(List.of());
            when(visitPrescriptionStore.saveEntry(eq(100L), any())).thenAnswer(inv -> inv.getArgument(1));

            PrescriptionResponseDTO res = service.createPrescription(validRxReq(100L, 10L, null));
            assertEquals(0, BigDecimal.ONE.compareTo(res.getItems().get(0).getQuantity()));
        }
    }

    // -------------------------------------------------------------------------
    // 9. SaveWorkflowTemplate — ClinicalWorkflowServiceImpl.saveTemplate
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("SaveWorkflowTemplate")
    class SaveWorkflowTemplate {

        @Mock PerformedWorkflowStore executionRepo;
        @Mock ServiceRepository serviceRepo;
        @Mock BranchRepository branchRepo;
        @Mock VisitRepository visitRepo;
        @Mock StaffProfileRepository staffProfileRepo;
        @Mock GeminiAiService geminiAiService;
        @Mock UserRepository userRepo;
        @Mock PerformedServiceRepository performedServiceRepo;
        @Mock PerformedParaclinicalStore paraclinicalItemRepo;
        @Mock SystemAuditLogRepository auditRepo;
        @Mock SystemAuditLogService auditService;

        private ClinicalWorkflowServiceImpl service;

        @BeforeEach
        void setUp() {
            service = new ClinicalWorkflowServiceImpl(
                    executionRepo, serviceRepo, branchRepo, visitRepo,
                    staffProfileRepo, geminiAiService, userRepo,
                    performedServiceRepo, paraclinicalItemRepo, auditRepo, auditService);
        }

        private WorkflowTemplateRequestDTO validTemplateDto(Long templateId, Long serviceId) {
            WorkflowStepDTO step = new WorkflowStepDTO();
            step.setStepOrder(1);
            step.setStepName("Khám & chụp phim");
            step.setStepType("CLINICAL");

            WorkflowTemplateRequestDTO dto = new WorkflowTemplateRequestDTO();
            dto.setTemplateId(templateId);
            dto.setTemplateCode("QT-TRAM-01");
            dto.setTemplateName("Quy trình Trám răng");
            dto.setServiceId(serviceId);
            dto.setStatus("ACTIVE");
            dto.setSteps(List.of(step));
            return dto;
        }

        @Test @DisplayName("UTCID01 (N) - Tạo mới template gắn vào Service và lưu các bước")
        void utcid01_createNewTemplateOnService() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateResponseDTO res = service.saveTemplate(validTemplateDto(null, 1L), 10L);
            assertEquals("QT-TRAM-01", res.getTemplateCode());
            assertEquals(1, res.getSteps().size());
        }

        @Test @DisplayName("UTCID02 (N) - Cập nhật template đang có tăng version")
        void utcid02_updateExistingTemplate() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            WorkflowDefinitionVO existing = new WorkflowDefinitionVO();
            existing.setTemplateId(1L);
            existing.setTemplateCode("QT-TRAM-01");
            existing.setTemplateName("Old");
            existing.setStatus("ACTIVE");
            s.setWorkflowDefinition(existing);

            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateResponseDTO res = service.saveTemplate(validTemplateDto(1L, 1L), 10L);
            assertEquals("Quy trình Trám răng", res.getTemplateName());
        }

        @Test @DisplayName("UTCID03 (N) - Gắn Service mới khi tạo template")
        void utcid03_attachServiceOnCreate() {
            Service s = dentalService(2L, "Nhổ răng", new BigDecimal("1000000"));
            when(serviceRepo.findById(2L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateResponseDTO res = service.saveTemplate(validTemplateDto(null, 2L), 10L);
            assertEquals(2L, res.getServiceId());
        }

        @Test @DisplayName("UTCID04 (N) - Cập nhật template đang DRAFT giữ nguyên trạng thái DRAFT")
        void utcid04_updateDraftTemplate() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            WorkflowDefinitionVO existing = new WorkflowDefinitionVO();
            existing.setTemplateId(1L);
            existing.setTemplateCode("QT-TRAM-01");
            existing.setStatus("DRAFT");
            s.setWorkflowDefinition(existing);

            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(1L, 1L);
            dto.setStatus("DRAFT");
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertEquals("DRAFT", res.getStatus());
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi templateId không tồn tại")
        void utcid05_rejectMissingTemplateId() {
            when(serviceRepo.findAll()).thenReturn(List.of());
            assertThrows(IllegalArgumentException.class,
                    () -> service.saveTemplate(validTemplateDto(999L, 1L), 10L));
        }

        @Test @DisplayName("UTCID06 (B) - templateCode rỗng tự sinh mã QTKT-...")
        void utcid06_blankCodeAutoGenerated() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(null, 1L);
            dto.setTemplateCode("   ");
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertTrue(res.getTemplateCode().startsWith("QTKT-"));
        }

        @Test @DisplayName("UTCID07 (B) - templateCode chữ thường tự chuẩn hóa viết hoa")
        void utcid07_lowercaseCodeUppercased() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(null, 1L);
            dto.setTemplateCode("qt-nho-01");
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertEquals("QT-NHO-01", res.getTemplateCode());
        }

        @Test @DisplayName("UTCID08 (B) - status không hợp lệ tự fallback về ACTIVE")
        void utcid08_invalidStatusFallbacksToActive() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(null, 1L);
            dto.setStatus("UNKNOWN_ST");
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertEquals("ACTIVE", res.getStatus());
        }

        @Test @DisplayName("UTCID09 (B) - stepType không hợp lệ tự fallback về CLINICAL")
        void utcid09_invalidStepTypeFallbacksToClinical() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(null, 1L);
            dto.getSteps().get(0).setStepType("BAD_TYPE");
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertEquals("CLINICAL", res.getSteps().get(0).getStepType());
        }

        @Test @DisplayName("UTCID10 (B) - steps null vẫn lưu template thành công với danh sách bước rỗng")
        void utcid10_nullStepsHandledSafely() {
            Service s = dentalService(1L, "Trám răng", new BigDecimal("500000"));
            when(serviceRepo.findById(1L)).thenReturn(Optional.of(s));
            when(serviceRepo.findAll()).thenReturn(List.of(s));
            when(serviceRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

            WorkflowTemplateRequestDTO dto = validTemplateDto(null, 1L);
            dto.setSteps(null);
            WorkflowTemplateResponseDTO res = service.saveTemplate(dto, 10L);
            assertNotNull(res);
            assertTrue(res.getSteps().isEmpty());
        }
    }

    // -------------------------------------------------------------------------
    // 10. SignEmrRecord — EmrModuleService.doctorSign
    // -------------------------------------------------------------------------
    @Nested
    @DisplayName("SignEmrRecord")
    class SignEmrRecord {

        @Mock EmrAccess access;
        @Mock SystemAuditLogRepository audits;
        @Mock VisitRepository visits;
        @Mock ExaminationDiagnosisRepository diagnoses;
        @Mock PerformedServiceRepository performedServices;
        @Mock VisitPrescriptionStore prescriptions;
        @Mock LaboOrderRepository laboOrders;
        @Mock TreatmentPlanRepository treatmentPlans;
        @Mock MedicalAttachmentRepository attachments;
        @Mock EmrAttachmentStorage attachmentStorage;
        @Mock StaffProfileRepository staffProfiles;
        @Mock PatientProfileRepository patientProfiles;

        private EmrModuleService service;

        @BeforeEach
        void setUp() {
            service = new EmrModuleService(
                    access, audits, visits, diagnoses, performedServices,
                    prescriptions, laboOrders, treatmentPlans, attachments,
                    attachmentStorage, staffProfiles, patientProfiles, new ObjectMapper());
        }

        private EmrAccess.Scope scopeFor(User u) {
            return new EmrAccess.Scope(u, Set.of(1L), true, false);
        }

        private Visit pendingSignVisit(Long id, Branch b, StaffProfile primaryDoc, EmrRecordStatus st) {
            Visit v = visit(id, b, patient(1L, b), primaryDoc, VisitStatus.WAITING_PAYMENT);
            EmrVersionVO ver1 = EmrVersionVO.builder()
                    .versionId(1L)
                    .versionNumber(1)
                    .status(EmrVersionStatus.LOCKED)
                    .contentHash("abc")
                    .documents(new ArrayList<>())
                    .signatures(new ArrayList<>())
                    .build();
            EmrRecordVO rec = EmrRecordVO.builder()
                    .recordCode("EMR-001")
                    .status(st)
                    .currentVersionNumber(1)
                    .versions(new ArrayList<>(List.of(ver1)))
                    .build();
            v.setEmrRecord(rec);
            v.syncEmrStatus();
            return v;
        }

        @Test @DisplayName("UTCID01 (N) - Bác sĩ phụ trách có CCHN ký số thành công chuyển SIGNED")
        void utcid01_primaryDoctorSignsSuccessfully() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = pendingSignVisit(100L, b, doc, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(10L)).thenReturn(Optional.of(doc));

            service.doctorSign(session, 100L, true);
            assertEquals(EmrRecordStatus.SIGNED, v.getEmrRecord().getStatus());
            assertEquals(EmrVersionStatus.SIGNED, v.getEmrRecord().getVersions().get(0).getStatus());
            verify(visits).save(v);
        }

        @Test @DisplayName("UTCID02 (N) - Bác sĩ được ủy quyền CoverGrantVO có CCHN ký số thành công")
        void utcid02_coverDoctorSignsSuccessfully() {
            Branch b = branch(1L);
            StaffProfile primaryDoc = doctor(2L, 10L, b, "CCHN-01");
            StaffProfile coverDoc = doctor(3L, 11L, b, "CCHN-02");
            Visit v = pendingSignVisit(100L, b, primaryDoc, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);

            CoverGrantVO grant = new CoverGrantVO();
            grant.setCoveringDoctorId(3L);
            grant.setExpiresAt(LocalDateTime.now().plusHours(2));
            VisitClinicalExamVO exam = new VisitClinicalExamVO();
            exam.setCoverGrants(List.of(grant));
            v.setClinicalExam(exam);

            HttpSession session = new MockHttpSession();
            when(access.require(session)).thenReturn(scopeFor(coverDoc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(11L)).thenReturn(Optional.of(coverDoc));

            service.doctorSign(session, 100L, true);
            assertEquals(EmrRecordStatus.SIGNED, v.getEmrRecord().getStatus());
        }

        @Test @DisplayName("UTCID03 (N) - Ký bản sửa đổi v2 tự động đánh dấu v1 cũ thành SUPERSEDED")
        void utcid03_amendmentSignSupersedesPreviousVersion() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = pendingSignVisit(100L, b, doc, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);
            v.getEmrRecord().getVersions().get(0).setStatus(EmrVersionStatus.SIGNED);
            EmrVersionVO ver2 = EmrVersionVO.builder()
                    .versionId(2L).versionNumber(2).status(EmrVersionStatus.LOCKED)
                    .documents(new ArrayList<>()).signatures(new ArrayList<>()).build();
            v.getEmrRecord().getVersions().add(ver2);
            v.getEmrRecord().setCurrentVersionNumber(2);

            HttpSession session = new MockHttpSession();
            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(10L)).thenReturn(Optional.of(doc));

            service.doctorSign(session, 100L, true);
            assertEquals(EmrVersionStatus.SUPERSEDED, v.getEmrRecord().getVersions().get(0).getStatus());
            assertEquals(EmrVersionStatus.SIGNED, ver2.getStatus());
        }

        @Test @DisplayName("UTCID04 (A) - Từ chối khi confirmed = false (chưa tích xác nhận)")
        void utcid04_rejectUnconfirmed() {
            HttpSession session = new MockHttpSession();
            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, false));
        }

        @Test @DisplayName("UTCID05 (A) - Từ chối khi bệnh án chưa ở bước chờ bác sĩ ký (DRAFT)")
        void utcid05_rejectDraftStatus() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = pendingSignVisit(100L, b, doc, EmrRecordStatus.DRAFT);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, true));
        }

        @Test @DisplayName("UTCID06 (A) - Chặn bác sĩ khác không có ủy quyền ký thay hồ sơ")
        void utcid06_blockUnauthorizedDoctor() {
            Branch b = branch(1L);
            StaffProfile primaryDoc = doctor(2L, 10L, b, "CCHN-01");
            StaffProfile otherDoc = doctor(3L, 11L, b, "CCHN-02");
            Visit v = pendingSignVisit(100L, b, primaryDoc, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(otherDoc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(11L)).thenReturn(Optional.of(otherDoc));

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, true));
        }

        @Test @DisplayName("UTCID07 (A) - Chặn ký khi bác sĩ chưa có số giấy phép hành nghề (CCHN)")
        void utcid07_blockDoctorWithoutLicense() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, null);
            Visit v = pendingSignVisit(100L, b, doc, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(10L)).thenReturn(Optional.of(doc));

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, true));
        }

        @Test @DisplayName("UTCID08 (A) - Chặn thao tác khi không tìm thấy hồ sơ bệnh án")
        void utcid08_rejectMissingVisit() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            HttpSession session = new MockHttpSession();
            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(999L)).thenReturn(Optional.empty());

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 999L, true));
        }

        @Test @DisplayName("UTCID09 (B) - Hồ sơ đã SIGNED không cho ký đè lại")
        void utcid09_blockAlreadySigned() {
            Branch b = branch(1L);
            StaffProfile doc = doctor(2L, 10L, b, "CCHN-01");
            Visit v = pendingSignVisit(100L, b, doc, EmrRecordStatus.SIGNED);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(doc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, true));
        }

        @Test @DisplayName("UTCID10 (B) - Ca khám chưa gắn primaryDoctor chỉ cho phép bác sĩ có CoverGrantVO ký")
        void utcid10_nullPrimaryDoctorRequiresCoverGrant() {
            Branch b = branch(1L);
            StaffProfile otherDoc = doctor(3L, 11L, b, "CCHN-02");
            Visit v = pendingSignVisit(100L, b, null, EmrRecordStatus.DOCTOR_SIGNATURE_PENDING);
            HttpSession session = new MockHttpSession();

            when(access.require(session)).thenReturn(scopeFor(otherDoc.getUser()));
            when(visits.findById(100L)).thenReturn(Optional.of(v));
            when(staffProfiles.findByUser_UserId(11L)).thenReturn(Optional.of(otherDoc));

            assertThrows(ResponseStatusException.class, () -> service.doctorSign(session, 100L, true));
        }
    }
}
