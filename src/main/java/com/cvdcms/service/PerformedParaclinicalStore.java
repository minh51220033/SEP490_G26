package com.cvdcms.service;

import com.cvdcms.entity.PerformedService;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.ParaclinicalOrderItemStatus;
import com.cvdcms.entity.vo.PerformedExecutionResultVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.ParaclinicalMetaVO;
import com.cvdcms.repository.PerformedServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Store đọc/ghi chỉ định Cận lâm sàng, NanoPix và Lab gửi mẫu ngoài trực tiếp
 * trên bảng performed_services (nanopix_study_uid + execution_and_result_json),
 * thay thế hoàn toàn paraclinical_orders, paraclinical_order_items và lab_external_orders (Wave 6B).
 */
@Component
public class PerformedParaclinicalStore {

    private final PerformedServiceRepository performedServices;

    @Autowired(required = false)
    private StaffProfileRepository staffProfiles;

    @Autowired
    public PerformedParaclinicalStore(PerformedServiceRepository performedServices) {
        this.performedServices = performedServices;
    }

    public PerformedParaclinicalStore(PerformedServiceRepository performedServices,
                                      StaffProfileRepository staffProfiles) {
        this.performedServices = performedServices;
        this.staffProfiles = staffProfiles;
    }

    public List<PerformedService> findByVisitId(Long visitId) {
        if (visitId == null || performedServices == null) return List.of();
        return performedServices.findAllByVisitIdWithDetails(visitId).stream()
                .filter(PerformedService::isParaclinicalRecord)
                .map(this::hydrate)
                .toList();
    }

    public List<PerformedService> findByPatientId(Long profileId) {
        if (profileId == null || performedServices == null) return List.of();
        return performedServices.findAllByProfileIdWithDetails(profileId).stream()
                .filter(PerformedService::isParaclinicalRecord)
                .map(this::hydrate)
                .toList();
    }

    public Optional<PerformedService> findById(Long orderItemId) {
        if (orderItemId == null || performedServices == null) return Optional.empty();
        return performedServices.findByIdWithDetails(orderItemId)
                .filter(PerformedService::isParaclinicalRecord)
                .map(this::hydrate);
    }

    public Optional<PerformedService> findByIdForUpdate(Long orderItemId) {
        if (orderItemId == null || performedServices == null) return Optional.empty();
        return performedServices.findByIdForUpdate(orderItemId)
                .filter(PerformedService::isParaclinicalRecord)
                .map(this::hydrate);
    }

    public Optional<PerformedService> findByExternalRefIdIgnoreCase(String externalRefId) {
        if (externalRefId == null || externalRefId.isBlank() || performedServices == null) return Optional.empty();
        return performedServices.findByNanopixStudyUidIgnoreCase(externalRefId.trim())
                .filter(PerformedService::isParaclinicalRecord)
                .map(this::hydrate);
    }

    public List<PerformedService> findByOrderCodeIgnoreCase(String orderCode) {
        if (orderCode == null || orderCode.isBlank() || performedServices == null) return List.of();
        String norm = orderCode.trim();
        return performedServices.findAllWithVisitDetails().stream()
                .filter(PerformedService::isParaclinicalRecord)
                .filter(ps -> ps.getExecutionAndResult().getParaclinical() != null
                        && norm.equalsIgnoreCase(ps.getExecutionAndResult().getParaclinical().getOrderCode()))
                .map(this::hydrate)
                .toList();
    }

    public long countByVisitIdAndItemStatus(Long visitId, ParaclinicalOrderItemStatus status) {
        if (visitId == null || status == null) return 0L;
        return findByVisitId(visitId).stream()
                .filter(ps -> ps.getExecutionAndResult().getParaclinical() != null
                        && ps.getExecutionAndResult().getParaclinical().getItemStatus() == status)
                .count();
    }

    public List<Long> findCompletedIdsMissingBillingSync() {
        if (performedServices == null) return List.of();
        return performedServices.findAllWithVisitDetails().stream()
                .filter(PerformedService::isParaclinicalRecord)
                .filter(ps -> {
                    ParaclinicalMetaVO meta = ps.getExecutionAndResult().getParaclinical();
                    return meta != null
                            && meta.getItemStatus() == ParaclinicalOrderItemStatus.COMPLETED
                            && (!Boolean.TRUE.equals(meta.getSyncedToBilling())
                                || ps.getStatus() != com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED);
                })
                .map(PerformedService::getPerformedId)
                .sorted()
                .toList();
    }

    public boolean isParaclinicalPerformedService(Long performedId) {
        if (performedId == null || performedServices == null) return false;
        return performedServices.findById(performedId)
                .map(PerformedService::isParaclinicalRecord)
                .orElse(false);
    }

    @Transactional
    public PerformedService save(PerformedService ps) {
        if (ps == null) return null;
        PerformedExecutionResultVO vo = ps.executionAndResultOrCreate();
        vo.setRecordType(PerformedExecutionResultVO.TYPE_PARACLINICAL);
        ParaclinicalMetaVO meta = vo.paraclinicalOrCreate();
        if (meta.getTechnician() != null) {
            meta.setTechnicianId(meta.getTechnician().getStaffId());
            meta.setTechnicianName(meta.getTechnician().getFullName());
        }
        PerformedService saved = performedServices.saveAndFlush(ps);
        if (meta.getOrderId() == null && saved.getPerformedId() != null) {
            meta.setOrderId(saved.getPerformedId());
            saved = performedServices.saveAndFlush(saved);
        }
        return hydrate(saved);
    }

    @Transactional
    public void delete(PerformedService ps) {
        if (ps != null && performedServices != null) {
            performedServices.delete(ps);
        }
    }

    private PerformedService hydrate(PerformedService ps) {
        if (ps == null || ps.getExecutionAndResult() == null) return ps;
        ParaclinicalMetaVO meta = ps.getExecutionAndResult().getParaclinical();
        if (meta != null && meta.getTechnician() == null && meta.getTechnicianId() != null && staffProfiles != null) {
            staffProfiles.findById(meta.getTechnicianId()).ifPresent(meta::setTechnician);
        }
        return ps;
    }
}
