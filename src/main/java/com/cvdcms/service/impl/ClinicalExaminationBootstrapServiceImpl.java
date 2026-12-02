package com.cvdcms.service.impl;

import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.repository.ExaminationDiagnosisRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.service.ClinicalExaminationBootstrapService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
public class ClinicalExaminationBootstrapServiceImpl implements ClinicalExaminationBootstrapService {
    private static final String DEFAULT_COMPLAINT = "Đến khám nha khoa theo phân công";

    private final VisitRepository visits;
    private final ExaminationDiagnosisRepository diagnoses;

    public ClinicalExaminationBootstrapServiceImpl(VisitRepository visits,
            ExaminationDiagnosisRepository diagnoses) {
        this.visits = visits;
        this.diagnoses = diagnoses;
    }

    @Override
    public VisitClinicalExamVO ensureForAssignedVisit(Long visitId) {
        if (visitId == null) {
            throw new IllegalArgumentException("Mã lượt khám không hợp lệ.");
        }
        Visit visit = visits.lockById(visitId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt khám."));
        VisitClinicalExamVO exam = visit.clinicalExamOrCreate();
        if (Boolean.TRUE.equals(exam.getExamInitialized())) {
            return exam;
        }
        return initialize(visit);
    }

    @Override
    public void syncDoctorOnQueueTransfer(Long visitId, StaffProfile newDoctor) {
        if (newDoctor == null || newDoctor.getStaffId() == null) {
            throw new IllegalArgumentException("Bác sĩ điều phối không hợp lệ.");
        }
        Visit visit = visits.lockById(visitId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt khám."));
        if (visit.getStatus() != VisitStatus.WAITING || visit.getPrimaryDoctor() == null
                || !newDoctor.getStaffId().equals(visit.getPrimaryDoctor().getStaffId())) {
            throw new IllegalStateException("Chỉ đồng bộ hồ sơ khi lượt khám đang chờ và đã được phân công bác sĩ.");
        }
        VisitClinicalExamVO exam = Boolean.TRUE.equals(visit.clinicalExamOrCreate().getExamInitialized())
                ? visit.clinicalExamOrCreate()
                : initialize(visit);
        exam.setExamDoctorId(newDoctor.getStaffId());
        visits.save(visit);
    }

    @Override
    public boolean cleanupOnRevertCheckIn(Long visitId) {
        if (visitId == null) {
            return false;
        }
        Visit visit = visits.findById(visitId).orElse(null);
        if (visit == null || visit.getClinicalExam() == null
                || !Boolean.TRUE.equals(visit.getClinicalExam().getExamInitialized())
                || !isEmpty(visitId, visit.getClinicalExam())) {
            return false;
        }
        VisitClinicalExamVO exam = visit.getClinicalExam();
        exam.setExamInitialized(false);
        exam.setExamDoctorId(null);
        exam.setChiefComplaint(null);
        exam.setExamTime(null);
        visits.save(visit);
        return true;
    }

    private VisitClinicalExamVO initialize(Visit visit) {
        if (visit.getPatientProfile() == null) {
            throw new IllegalStateException("Lượt khám chưa có hồ sơ bệnh nhân. Không thể tạo hồ sơ lâm sàng.");
        }
        if (visit.getPrimaryDoctor() == null) {
            throw new IllegalStateException("Lượt khám chưa được phân công bác sĩ. Không thể tạo hồ sơ lâm sàng.");
        }
        VisitClinicalExamVO exam = visit.clinicalExamOrCreate();
        exam.setExamInitialized(true);
        exam.setExamDoctorId(visit.getPrimaryDoctor().getStaffId());
        exam.setChiefComplaint(textOrDefault(visit.getInitialSymptoms(), DEFAULT_COMPLAINT));
        if (exam.getExamTime() == null) {
            exam.setExamTime(LocalDateTime.now());
        }
        visits.saveAndFlush(visit);
        return exam;
    }

    private boolean isEmpty(Long visitId, VisitClinicalExamVO examination) {
        return diagnoses.countByVisit_VisitId(visitId) == 0
                && isBlank(examination.getHistoryIllness())
                && isBlank(examination.getVitalSignsJson())
                && isBlank(examination.getExtraoralExam())
                && isBlank(examination.getIntraoralExam())
                && isBlank(examination.getPeriodontalStatus())
                && isBlank(examination.getOdontogramChartJson())
                && isBlank(examination.getSummaryAssessment());
    }

    private String textOrDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
