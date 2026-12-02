package com.cvdcms.service;

import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.vo.VisitClinicalExamVO;

public interface ClinicalExaminationBootstrapService {

    VisitClinicalExamVO ensureForAssignedVisit(Long visitId);

    void syncDoctorOnQueueTransfer(Long visitId, StaffProfile newDoctor);

    boolean cleanupOnRevertCheckIn(Long visitId);
}
