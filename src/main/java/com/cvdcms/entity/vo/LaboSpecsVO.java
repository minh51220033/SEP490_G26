package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.LabExternalStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Value Object lưu trữ trong cột labo_orders.labo_specs_json (Wave 6B):
 * gom chi tiết kỹ thuật phục hình Labo + phiếu gửi xét nghiệm bên ngoài (LabExternalOrder).
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LaboSpecsVO implements Serializable {

    private String materialType;
    private String shadeColor;
    private LocalDate sentDate;
    private LocalDate tryInDate;
    private String tryInTime;
    private String bridgeInfo;
    private String crownInfo;
    private String imageUrl;

    // External Labo / Paraclinical external fields (gom từ LabExternalOrder)
    private Long performedServiceId;
    private String labPartnerName;
    private String sampleCode;
    private String sampleType;
    private LocalDateTime sentAt;
    private LocalDateTime expectedResultDate;
    private LocalDateTime receivedResultAt;
    private LabExternalStatus labStatus;
    private String resultFileUrl;
}
