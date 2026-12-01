package com.cvdcms.DTO;

import com.cvdcms.entity.MedicalAttachment;
import com.cvdcms.entity.enums.DocumentType;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;

import java.time.LocalDateTime;

public record PatientDocumentView(Long id, DocumentType type, String name,
                                  String fileType, LocalDateTime uploadedAt) {
    public static PatientDocumentView from(MedicalAttachment document) {
        MedicalAttachmentMetaVO meta = document.getFileMeta();
        DocumentType docType = null;
        if (meta != null && meta.getDocumentType() != null && !meta.getDocumentType().isBlank()) {
            try {
                docType = DocumentType.valueOf(meta.getDocumentType());
            } catch (IllegalArgumentException ignored) {
            }
        }
        String fType = meta != null && meta.getFileType() != null ? meta.getFileType() : "PDF";
        return new PatientDocumentView(
                document.getAttachmentId(),
                docType,
                document.getFileName(),
                fType,
                document.getCreatedAt()
        );
    }
}
