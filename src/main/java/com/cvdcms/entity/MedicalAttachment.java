package com.cvdcms.entity;

import com.cvdcms.entity.enums.AttachmentOwnerType;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "medical_attachments",
        indexes = {
                @Index(name = "idx_med_att_owner", columnList = "owner_type, owner_id"),
                @Index(name = "idx_med_att_patient_visit", columnList = "patient_id, visit_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class MedicalAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attachment_id")
    private Long attachmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 30)
    private AttachmentOwnerType ownerType;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "category_tag", length = 60)
    private String categoryTag;

    @Column(name = "tooth_numbers", length = 100)
    private String toothNumbers;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "file_meta_json", columnDefinition = "json")
    private MedicalAttachmentMetaVO fileMeta = new MedicalAttachmentMetaVO();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by_user_id")
    private User uploadedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MedicalAttachmentMetaVO getOrCreateMeta() {
        if (this.fileMeta == null) {
            this.fileMeta = new MedicalAttachmentMetaVO();
        }
        return this.fileMeta;
    }
}
