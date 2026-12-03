package com.cvdcms.service;

import com.cvdcms.DTO.CommissionPolicyView;
import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.cvdcms.DTO.ServiceCommissionView;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.impl.Icd10DiseaseServiceImpl;
import com.cvdcms.service.impl.ServiceCommissionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DbBackedCatalogAndCommissionUnitTest")
class DbBackedCatalogAndCommissionUnitTest {

    @Mock private CommissionPolicyService commissionPolicyService;
    @Mock private InvoiceItemRepository invoiceItemRepository;
    @Mock private ServiceCommissionRepository serviceCommissionRepository;
    @Mock private PayrollRepository payrollRepository;
    @Mock private PayrollService payrollService;

    @Mock private StaffShiftRepository staffShiftRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private WorkShiftRepository workShiftRepository;

    @Mock private ExaminationDiagnosisRepository examinationDiagnosisRepository;
    @Mock private Icd10DiseaseRepository icd10DiseaseRepository;

    @Test
    @DisplayName("ServiceCommission persists to ServiceCommissionRepository and recalculates DRAFT payroll")
    void serviceCommission_PersistsAndRecalculatesDraftPayroll() {
        ServiceCommissionServiceImpl svc = new ServiceCommissionServiceImpl(commissionPolicyService, invoiceItemRepository);
        svc.setServiceCommissionRepository(serviceCommissionRepository);
        svc.setPayrollRepository(payrollRepository);
        svc.setPayrollService(payrollService);

        Branch branch = new Branch();
        branch.setBranchId(1L);
        StaffProfile doctor = new StaffProfile();
        doctor.setStaffId(10L);
        com.cvdcms.entity.Service service = new com.cvdcms.entity.Service();
        service.setServiceId(20L);

        PerformedService ps = new PerformedService();
        ps.setPerformedId(100L);
        ps.setBranch(branch);
        ps.setDoctor(doctor);
        ps.setService(service);
        ps.setFinalPrice(new BigDecimal("1500000"));
        ps.setStatus(PerformedServiceStatus.COMPLETED);
        ps.setCompletedAt(LocalDateTime.of(2026, 12, 1, 10, 0));

        CommissionPolicyView policy = new CommissionPolicyView();
        policy.setPolicyId(1L);
        policy.setIsActive(true);
        policy.setCommissionType(CommissionType.PERCENTAGE);
        policy.setCommissionValue(new BigDecimal("10.00"));
        policy.setStaff(doctor);
        policy.setService(service);

        ServiceCommission existing = new ServiceCommission();
        existing.setCommissionId(5L);
        existing.setPerformedService(ps);
        existing.setStaff(doctor);
        existing.setRoleType(CommissionRoleType.MAIN_DOCTOR);
        existing.setCommissionAmount(new BigDecimal("100000.00"));
        existing.setStatus(CommissionStatus.PENDING);
        existing.setCalculatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));

        Payroll draftPayroll = new Payroll();
        draftPayroll.setPayrollId(50L);
        draftPayroll.setPeriodCode("2026-12");
        draftPayroll.setPeriodStatus(PayrollPeriodStatus.DRAFT);

        when(serviceCommissionRepository.findByPerformedService_PerformedIdForUpdate(100L)).thenReturn(List.of(existing));
        when(payrollRepository.findByPeriodCodeAndStaff_StaffId("2026-12", 10L)).thenReturn(Optional.of(draftPayroll));
        when(serviceCommissionRepository.existsByPerformedService_PerformedIdAndStaff_StaffIdAndRoleType(
                100L, 10L, CommissionRoleType.MAIN_DOCTOR)).thenReturn(false);
        when(commissionPolicyService.getAllPolicies()).thenReturn(List.of(policy));
        when(serviceCommissionRepository.save(any(ServiceCommission.class))).thenAnswer(inv -> {
            ServiceCommission e = inv.getArgument(0);
            e.setCommissionId(6L);
            return e;
        });

        svc.recalculateCommissionsForPerformedService(ps);

        InOrder order = inOrder(serviceCommissionRepository, payrollService);
        order.verify(serviceCommissionRepository).delete(existing);
        order.verify(serviceCommissionRepository).save(argThat(sc ->
                sc.getCommissionAmount().compareTo(new BigDecimal("150000.00")) == 0
                        && sc.getStatus() == CommissionStatus.PENDING));
        order.verify(payrollService).recalculateDraftItemAfterCommissionChange(50L);

        when(serviceCommissionRepository.findUnboundByStaffIdsAndPeriod(eq(CommissionStatus.PENDING), eq(List.of(10L)), any(), any()))
                .thenReturn(List.of(existing));
        List<ServiceCommissionView> unbound = svc.findPendingUnboundCommissionsForStaffInPeriod(10L, null, null);
        assertEquals(1, unbound.size());

        when(serviceCommissionRepository.findAllById(List.of(5L))).thenReturn(List.of(existing));
        svc.markCommissionsPaid(List.of(5L));
        assertEquals(CommissionStatus.PAID, existing.getStatus());
        verify(serviceCommissionRepository).saveAll(List.of(existing));
    }

    @Test
    @DisplayName("WorkShiftService seeds default shifts, creates custom shift, toggles and deletes in WorkShiftRepository")
    void workShiftService_PersistsCrudInWorkShiftRepository() {
        WorkShiftService svc = new WorkShiftService(staffShiftRepository, branchRepository);
        svc.setWorkShiftRepository(workShiftRepository);

        Branch branch = new Branch();
        branch.setBranchId(1L);
        branch.setOpeningTime(LocalTime.of(7, 0));
        branch.setClosingTime(LocalTime.of(22, 0));

        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
        when(workShiftRepository.findByBranchIdWithBranchOrderByStartTimeAsc(1L)).thenReturn(List.of());
        when(workShiftRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<WorkShiftService.WorkShiftView> seeded = svc.getShiftsByBranch(1L);
        assertEquals(3, seeded.size());
        verify(workShiftRepository).saveAll(argThat(list -> {
            int c = 0;
            for (WorkShift ignored : list) c++;
            return c == 3;
        }));

        WorkShift existingMorning = new WorkShift();
        existingMorning.setWorkShiftId(1L);
        existingMorning.setBranch(branch);
        existingMorning.setShiftCode("MORNING");
        existingMorning.setShiftName("Ca Sáng");
        existingMorning.setStartTime(LocalTime.of(8, 0));
        existingMorning.setEndTime(LocalTime.of(12, 0));
        existingMorning.setIsActive(true);

        when(workShiftRepository.findByBranchIdWithBranchOrderByStartTimeAsc(1L)).thenReturn(List.of(existingMorning));
        when(workShiftRepository.existsByBranch_BranchIdAndShiftCodeIgnoreCase(1L, "EXTRA_SHIFT")).thenReturn(false);
        when(workShiftRepository.save(any(WorkShift.class))).thenAnswer(inv -> {
            WorkShift ws = inv.getArgument(0);
            if (ws.getWorkShiftId() == null) ws.setWorkShiftId(10L);
            return ws;
        });

        WorkShiftService.WorkShiftView created = svc.create(
                1L, "EXTRA_SHIFT", "Ca Tăng Cường", LocalTime.of(17, 30), LocalTime.of(20, 30));
        assertEquals(10L, created.getShiftId());
        assertEquals("EXTRA_SHIFT", created.getShiftCode());

        when(workShiftRepository.existsByBranch_BranchIdAndShiftCodeIgnoreCase(1L, "MORNING")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () ->
                svc.create(1L, "MORNING", "Trùng mã", LocalTime.of(8, 0), LocalTime.of(12, 0)));

        when(workShiftRepository.findByIdWithBranch(1L)).thenReturn(Optional.of(existingMorning));
        WorkShiftService.WorkShiftView toggled = svc.toggleActive(1L);
        assertFalse(toggled.getIsActive());

        svc.delete(1L);
        verify(workShiftRepository).delete(existingMorning);
    }

    @Test
    @DisplayName("Icd10DiseaseServiceImpl manages ICD-10 catalog via Icd10DiseaseRepository")
    void icd10Service_PersistsCrudInRepository() {
        Icd10DiseaseServiceImpl svc = new Icd10DiseaseServiceImpl(examinationDiagnosisRepository, icd10DiseaseRepository);

        Icd10Disease entity = new Icd10Disease();
        entity.setIcd10Id(1L);
        entity.setIcd10Code("K08.1");
        entity.setDiseaseNameVi("Mất răng do tai nạn hoặc nhổ răng");
        entity.setDiseaseNameEn("Loss of teeth");
        entity.setIsDentalCommon(true);
        entity.setIsActive(true);

        when(icd10DiseaseRepository.existsByIcd10CodeIgnoreCase("K08.1")).thenReturn(false);
        when(icd10DiseaseRepository.save(any(Icd10Disease.class))).thenAnswer(inv -> {
            Icd10Disease d = inv.getArgument(0);
            d.setIcd10Id(1L);
            return d;
        });

        Icd10DiseaseDTO created = svc.createDisease(Icd10DiseaseDTO.builder()
                .icd10Code("k08.1")
                .diseaseNameVi("Mất răng do tai nạn hoặc nhổ răng")
                .diseaseNameEn("Loss of teeth")
                .isDentalCommon(true)
                .build());
        assertEquals("K08.1", created.getIcd10Code());

        when(icd10DiseaseRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(examinationDiagnosisRepository.existsByIcd10CodeIgnoreCase("K08.1")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> svc.deleteDisease(1L));

        when(examinationDiagnosisRepository.existsByIcd10CodeIgnoreCase("K08.1")).thenReturn(false);
        svc.deleteDisease(1L);
        verify(icd10DiseaseRepository).delete(entity);
    }
}
