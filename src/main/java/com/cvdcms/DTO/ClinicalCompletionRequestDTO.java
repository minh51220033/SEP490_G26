package com.cvdcms.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClinicalCompletionRequestDTO {
    private String doctorNotes;
    /** Bác sĩ chủ động chọn có cần CSKH chăm sóc sau khám hay không (mặc định false). */
    private Boolean requirePostExamCare;
}
