package com.cvdcms.service;

import com.cvdcms.DTO.ClinicalCompletionCheckDTO;
import com.cvdcms.DTO.DiagnosisRequestDTO;
import com.cvdcms.DTO.DiagnosisResponseDTO;
import com.cvdcms.DTO.GeneralExaminationRequestDTO;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.vo.VisitClinicalExamVO;

import java.util.List;

public interface DiagnosisService {

    List<DiagnosisResponseDTO> getDiagnosesByVisitId(Long visitId);

    DiagnosisResponseDTO addDiagnosis(DiagnosisRequestDTO request);

    void deleteDiagnosis(Long diagnosisId);

    Visit getVisitOrThrow(Long visitId);

    List<Visit> getAvailableVisitsForDiagnosis();

    List<Visit> getAvailableVisitsForDiagnosis(Long branchId);

    ClinicalCompletionCheckDTO checkClinicalCompletionReadiness(Long visitId);

    Visit completeClinicalExamination(Long visitId, String doctorNotes);

    default Visit completeClinicalExamination(Long visitId, String doctorNotes, boolean requirePostExamCare) {
        return completeClinicalExamination(visitId, doctorNotes);
    }

    Visit reopenClinicalExamination(Long visitId, String reason);

    VisitClinicalExamVO getClinicalExaminationByVisitId(Long visitId);

    GeneralExaminationRequestDTO getGeneralExamination(Long visitId);

    void saveGeneralExamination(GeneralExaminationRequestDTO request);

    void saveDoctorInstructions(Long visitId, String adviceNotes);
}
