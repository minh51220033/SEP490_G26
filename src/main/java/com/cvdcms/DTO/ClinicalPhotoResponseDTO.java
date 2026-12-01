package com.cvdcms.DTO;

import com.cvdcms.entity.MedicalAttachment;
import com.cvdcms.entity.enums.PhotoCategory;
import com.cvdcms.entity.enums.PhotoStage;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClinicalPhotoResponseDTO {

    private Long photoId;
    private Long profileId;
    private String patientName;
    private Long visitId;
    private String visitCode;
    private PhotoStage photoStage;
    private String photoStageText;
    private String photoStageBadgeClass;
    private PhotoCategory photoCategory;
    private String photoCategoryText;
    private String imageUrl;
    private String caption;
    private LocalDateTime capturedAt;
    private String capturedAtFormatted;

    public static ClinicalPhotoResponseDTO fromEntity(MedicalAttachment photo) {
        if (photo == null) return null;

        MedicalAttachmentMetaVO meta = photo.getFileMeta();
        PhotoStage stage = parseStage(meta != null ? meta.getPhotoStage() : null);
        PhotoCategory category = parseCategory(meta != null ? meta.getPhotoCategory() : photo.getCategoryTag());

        String stageText = "Trước điều trị";
        String badgeClass = "badge-success";
        if (stage != null) {
            switch (stage) {
                case BEFORE -> {
                    stageText = "Trước điều trị (Before)";
                    badgeClass = "bg-warning text-dark";
                }
                case DURING -> {
                    stageText = "Trong quá trình (During)";
                    badgeClass = "bg-info text-white";
                }
                case AFTER -> {
                    stageText = "Sau điều trị (After)";
                    badgeClass = "bg-success text-white";
                }
            }
        }

        String catText = "Khác";
        if (category != null) {
            catText = switch (category) {
                case SMILE -> "Nụ cười";
                case INTRAORAL -> "Trong miệng";
                case OCCLUSAL -> "Mặt nhai";
                case EXTRAORAL -> "Ngoài mặt / Chân dung";
                case OTHER -> "Phim X-Quang / Panorama / CT";
            };
        }

        LocalDateTime capturedAt = meta != null && meta.getCapturedAt() != null
                ? meta.getCapturedAt()
                : photo.getCreatedAt();
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        String formattedDate = capturedAt != null ? capturedAt.format(dtf) : "";

        return ClinicalPhotoResponseDTO.builder()
                .photoId(photo.getAttachmentId())
                .profileId(photo.getPatientProfile() != null ? photo.getPatientProfile().getProfileId() : null)
                .patientName(photo.getPatientProfile() != null ? photo.getPatientProfile().getFullName() : null)
                .visitId(photo.getVisit() != null ? photo.getVisit().getVisitId() : null)
                .visitCode(photo.getVisit() != null ? photo.getVisit().getVisitCode() : null)
                .photoStage(stage)
                .photoStageText(stageText)
                .photoStageBadgeClass(badgeClass)
                .photoCategory(category)
                .photoCategoryText(catText)
                .imageUrl(photo.getFileUrl())
                .caption(meta != null && meta.getCaption() != null ? meta.getCaption() : photo.getFileName())
                .capturedAt(capturedAt)
                .capturedAtFormatted(formattedDate)
                .build();
    }

    private static PhotoStage parseStage(String raw) {
        if (raw == null || raw.isBlank()) return PhotoStage.BEFORE;
        try {
            return PhotoStage.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return PhotoStage.BEFORE;
        }
    }

    private static PhotoCategory parseCategory(String raw) {
        if (raw == null || raw.isBlank()) return PhotoCategory.INTRAORAL;
        try {
            return PhotoCategory.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return PhotoCategory.INTRAORAL;
        }
    }
}
