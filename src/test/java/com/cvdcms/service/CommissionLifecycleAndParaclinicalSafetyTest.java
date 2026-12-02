package com.cvdcms.service;

import com.cvdcms.DTO.CommissionPolicyView;
import com.cvdcms.DTO.ServiceCommissionView;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.impl.ParaclinicalOrderServiceImpl;
import com.cvdcms.service.impl.PerformedServiceServiceImpl;
import com.cvdcms.service.impl.ServiceCommissionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommissionLifecycleAndParaclinicalSafety")
class CommissionLifecycleAndParaclinicalSafetyTest {

    @Mock
    private CommissionPolicyService commissionPolicyService;
    @Mock
    private InvoiceItemRepository invoiceItemRepository;
    @Mock
    private PayrollRepository payrollRepository;
    @Mock
    private PayrollService payrollService;

    @Mock
    private ParaclinicalOrderRepository paraclinicalOrderRepository;
    @Mock
    private ParaclinicalOrderItemRepository paraclinicalOrderItemRepository;
    @Mock
    private VisitRepository visitRepository;
    @Mock
    private ServiceRepository serviceRepository;
    @Mock
    private StaffProfileRepository staffProfileRepository;
    @Mock
    private PerformedServiceRepository performedServiceRepository;
    @Mock
    private TreatmentPlanItemRepository treatmentPlanItemRepository;
    @Mock
    private TreatmentPlanStageRepository treatmentPlanStageRepository;
    @Mock
    private TreatmentPlanRepository treatmentPlanRepository;

    @InjectMocks
    private PerformedServiceServiceImpl performedServiceService;

    @Test
    @DisplayName("DB10-02: Đổi dịch vụ khi hoa hồng đang gắn DRAFT giữ đúng kỳ lương và tính lại bảng lương sau khi lưu hoa hồng mới")
    void recalculateCommissions_RebindsDraftItemBeforeRecalculate() {
        ServiceCommissionServiceImpl svc = new ServiceCommissionServiceImpl(
                commissionPolicyService, invoiceItemRepository
        );
        svc.setPayrollRepository(payrollRepository);
        svc.setPayrollService(payrollService);

        Branch branch = new Branch();
        branch.setBranchId(1L);

        StaffProfile doctor = new StaffProfile();
        doctor.setStaffId(10L);

        com.cvdcms.entity.Service newService = new com.cvdcms.entity.Service();
        newService.setServiceId(20L);
        newService.setBasePrice(new BigDecimal("1500000"));

        PerformedService ps = new PerformedService();
        ps.setPerformedId(100L);
        ps.setBranch(branch);
        ps.setDoctor(doctor);
        ps.setService(newService);
        ps.setFinalPrice(new BigDecimal("1000000"));
        ps.setStatus(PerformedServiceStatus.COMPLETED);
        ps.setCompletedAt(LocalDateTime.of(2026, 11, 15, 10, 0));

        Payroll draftPayroll = new Payroll();
        draftPayroll.setPayrollId(50L);
        draftPayroll.setBranch(branch);
        draftPayroll.setStaff(doctor);
        draftPayroll.setPeriodCode("2026-11");
        draftPayroll.setPeriodStatus(PayrollPeriodStatus.DRAFT);

        CommissionPolicyView policy = new CommissionPolicyView();
        policy.setPolicyId(9L);
        policy.setIsActive(true);
        policy.setCommissionType(CommissionType.PERCENTAGE);
        policy.setCommissionValue(new BigDecimal("10.00"));
        policy.setStaff(doctor);
        policy.setService(newService);

        when(commissionPolicyService.getAllPolicies()).thenReturn(List.of(policy));
        when(payrollRepository.findByPeriodCodeAndStaff_StaffId("2026-11", 10L)).thenReturn(Optional.of(draftPayroll));

        svc.calculateCommissionsForPerformedService(ps);
        ps.setFinalPrice(new BigDecimal("1500000"));
        svc.recalculateCommissionsForPerformedService(ps);

        List<ServiceCommissionView> stored = svc.findPendingUnboundCommissionsForStaffInPeriod(10L, null, null);
        assertEquals(1, stored.size());
        ServiceCommissionView finalSaved = stored.get(0);
        assertEquals(0, new BigDecimal("150000.00").compareTo(finalSaved.getCommissionAmount()));
        assertEquals("2026-11", Payroll.formatPeriodCode(finalSaved.getCalculatedAt().getYear(), finalSaved.getCalculatedAt().getMonthValue()));

        verify(payrollService, times(1)).recalculateDraftItemAfterCommissionChange(50L);
    }

    @Test
    @DisplayName("DB10-02: Chặn sửa hoa hồng khi kỳ lương đang CONFIRMED/LOCKED")
    void recalculateCommissions_BlockedWhenPeriodSubmitted() {
        ServiceCommissionServiceImpl svc = new ServiceCommissionServiceImpl(
                commissionPolicyService, invoiceItemRepository
        );
        svc.setPayrollRepository(payrollRepository);
        svc.setPayrollService(payrollService);

        StaffProfile doctor = new StaffProfile();
        doctor.setStaffId(10L);

        com.cvdcms.entity.Service service = new com.cvdcms.entity.Service();
        service.setServiceId(20L);
        service.setBasePrice(new BigDecimal("1000000"));

        Payroll confirmedPayroll = new Payroll();
        confirmedPayroll.setPayrollId(51L);
        confirmedPayroll.setStaff(doctor);
        confirmedPayroll.setPeriodCode("2026-11");
        confirmedPayroll.setPeriodStatus(PayrollPeriodStatus.CONFIRMED);

        CommissionPolicyView policy = new CommissionPolicyView();
        policy.setPolicyId(9L);
        policy.setIsActive(true);
        policy.setCommissionType(CommissionType.PERCENTAGE);
        policy.setCommissionValue(new BigDecimal("10.00"));
        policy.setStaff(doctor);
        policy.setService(service);

        PerformedService ps = new PerformedService();
        ps.setPerformedId(101L);
        ps.setDoctor(doctor);
        ps.setService(service);
        ps.setFinalPrice(new BigDecimal("1000000"));
        ps.setCompletedAt(LocalDateTime.of(2026, 11, 15, 10, 0));

        when(commissionPolicyService.getAllPolicies()).thenReturn(List.of(policy));
        svc.calculateCommissionsForPerformedService(ps);

        when(payrollRepository.findByPeriodCodeAndStaff_StaffId("2026-11", 10L)).thenReturn(Optional.of(confirmedPayroll));

        assertThrows(IllegalStateException.class, () -> svc.recalculateCommissionsForPerformedService(ps));
        verify(payrollService, never()).recalculateDraftItemAfterCommissionChange(any());
    }

    @Test
    @DisplayName("DB10-03: Hủy chỉ định WAITING có externalRefId nhưng chưa có ảnh vẫn hủy mềm giữ nguyên mã/ID")
    void deleteOrder_SoftCancelsWhenWaitingHasExternalRefId() {
        ParaclinicalOrderServiceImpl paraSvc = new ParaclinicalOrderServiceImpl(
                paraclinicalOrderRepository,
                paraclinicalOrderItemRepository,
                visitRepository,
                serviceRepository,
                staffProfileRepository,
                performedServiceRepository,
                invoiceItemRepository
        );

        Visit visit = new Visit();
        visit.setStatus(VisitStatus.IN_EXAM);

        ParaclinicalOrder order = new ParaclinicalOrder();
        order.setVisit(visit);

        ParaclinicalOrderItem item = new ParaclinicalOrderItem();
        item.setOrderItemId(77L);
        item.setOrder(order);
        item.setStatus(ParaclinicalOrderItemStatus.WAITING);
        item.setExternalRefId("XQ900123");

        when(paraclinicalOrderItemRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(item));

        paraSvc.deleteOrder(77L);

        assertEquals(ParaclinicalOrderItemStatus.CANCELLED, item.getStatus());
        assertEquals("XQ900123", item.getExternalRefId());
        verify(paraclinicalOrderItemRepository).save(item);
        verify(paraclinicalOrderItemRepository, never()).delete(any());
    }

    @Test
    @DisplayName("DB10-03: Hủy dịch vụ từng có commission PENDING phải kiểm tra dấu vết trước khi hủy để không hard-delete mất lịch sử")
    void cancelPerformedService_SoftCancelsWhenHadPendingCommissionBeforeCancel() {
        ServiceCommissionService mockCommissionSvc = mock(ServiceCommissionService.class);
        ReflectionTestUtils.setField(performedServiceService, "serviceCommissionService", mockCommissionSvc);
        ReflectionTestUtils.setField(performedServiceService, "invoiceItemRepository", invoiceItemRepository);
        ReflectionTestUtils.setField(performedServiceService, "paraclinicalOrderItemRepository", paraclinicalOrderItemRepository);

        Visit visit = new Visit();
        visit.setStatus(VisitStatus.IN_EXAM);

        PerformedService ps = new PerformedService();
        ps.setPerformedId(88L);
        ps.setVisit(visit);
        ps.setStatus(PerformedServiceStatus.COMPLETED);

        when(performedServiceRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(ps));
        when(mockCommissionSvc.hasCommissionsForPerformedService(88L)).thenReturn(true, false);

        performedServiceService.cancelPerformedService(88L);

        verify(mockCommissionSvc).cancelPendingCommissionsForPerformedService(88L);

        assertEquals(PerformedServiceStatus.CANCELLED, ps.getStatus());
        verify(performedServiceRepository).save(ps);
        verify(performedServiceRepository, never()).delete(any());
    }
}
