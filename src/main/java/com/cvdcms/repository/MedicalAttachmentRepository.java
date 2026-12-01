package com.cvdcms.repository;

import com.cvdcms.entity.MedicalAttachment;
import com.cvdcms.entity.enums.AttachmentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface MedicalAttachmentRepository extends JpaRepository<MedicalAttachment, Long> {

    List<MedicalAttachment> findByOwnerTypeAndOwnerIdOrderByAttachmentIdAsc(AttachmentOwnerType ownerType, Long ownerId);

    List<MedicalAttachment> findByOwnerTypeAndOwnerIdOrderByCreatedAtDesc(AttachmentOwnerType ownerType, Long ownerId);

    List<MedicalAttachment> findByOwnerTypeAndOwnerIdInOrderByAttachmentIdAsc(AttachmentOwnerType ownerType, Collection<Long> ownerIds);

    List<MedicalAttachment> findByOwnerTypeAndPatientProfile_ProfileIdOrderByCreatedAtDesc(AttachmentOwnerType ownerType, Long profileId);

    List<MedicalAttachment> findByOwnerTypeAndPatientProfile_ProfileIdAndCategoryTagOrderByCreatedAtDesc(
            AttachmentOwnerType ownerType, Long profileId, String categoryTag);

    List<MedicalAttachment> findByOwnerTypeAndVisit_VisitIdOrderByCreatedAtDesc(AttachmentOwnerType ownerType, Long visitId);

    Optional<MedicalAttachment> findByAttachmentIdAndOwnerTypeAndPatientProfile_ProfileId(
            Long attachmentId, AttachmentOwnerType ownerType, Long profileId);

    Optional<MedicalAttachment> findFirstByOwnerTypeAndFileUrlOrderByCreatedAtDesc(AttachmentOwnerType ownerType, String fileUrl);

    long countByOwnerTypeAndPatientProfile_ProfileId(AttachmentOwnerType ownerType, Long profileId);

    long countByOwnerTypeAndPatientProfile_ProfileIdAndCategoryTag(
            AttachmentOwnerType ownerType, Long profileId, String categoryTag);

    void deleteByOwnerTypeAndOwnerId(AttachmentOwnerType ownerType, Long ownerId);
}
