package com.cvdcms.service.impl;

import com.cvdcms.DTO.ClinicalPhotoResponseDTO;
import com.cvdcms.entity.MedicalAttachment;
import com.cvdcms.entity.ParaclinicalOrderItem;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.AttachmentOwnerType;
import com.cvdcms.entity.enums.PhotoCategory;
import com.cvdcms.entity.enums.PhotoStage;
import com.cvdcms.entity.vo.MedicalAttachmentMetaVO;
import com.cvdcms.repository.MedicalAttachmentRepository;
import com.cvdcms.repository.ParaclinicalOrderItemRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.service.ClinicalPhotoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClinicalPhotoServiceImpl implements ClinicalPhotoService {

    private final MedicalAttachmentRepository medicalAttachmentRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final VisitRepository visitRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ParaclinicalOrderItemRepository paraclinicalOrderItemRepository;

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    @Transactional(readOnly = true)
    public List<ClinicalPhotoResponseDTO> getPhotosByProfile(Long profileId) {
        if (profileId == null) return Collections.emptyList();
        List<MedicalAttachment> list = medicalAttachmentRepository
                .findByOwnerTypeAndPatientProfile_ProfileIdOrderByCreatedAtDesc(
                        AttachmentOwnerType.CLINICAL_PHOTO, profileId);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream()
                .map(ClinicalPhotoResponseDTO::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClinicalPhotoResponseDTO> getPhotosByVisit(Long visitId) {
        if (visitId == null) return Collections.emptyList();
        return medicalAttachmentRepository
                .findByOwnerTypeAndVisit_VisitIdOrderByCreatedAtDesc(
                        AttachmentOwnerType.CLINICAL_PHOTO, visitId)
                .stream()
                .map(ClinicalPhotoResponseDTO::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ClinicalPhotoResponseDTO uploadPhoto(Long profileId, Long visitId, PhotoStage stage, PhotoCategory category, String caption, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn file hình ảnh.");
        }

        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("Dung lượng ảnh không được vượt quá 10MB.");
        }

        PatientProfile profile = patientProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + profileId));

        Visit visit = null;
        if (visitId != null) {
            visit = visitRepository.findById(visitId).orElse(null);
            com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                    visit,
                    "Hồ sơ bệnh án đã khóa hoặc đã hủy. Không thể tải lên ảnh lâm sàng");
        }

        String contentType = file.getContentType();
        String extension = ".jpg";
        if (MediaType.IMAGE_PNG_VALUE.equalsIgnoreCase(contentType)) {
            extension = ".png";
        } else if ("image/webp".equalsIgnoreCase(contentType)) {
            extension = ".webp";
        } else if (MediaType.IMAGE_JPEG_VALUE.equalsIgnoreCase(contentType)) {
            extension = ".jpg";
        }

        Path directory = Paths.get(uploadDir, "clinical_photos").toAbsolutePath().normalize();
        Files.createDirectories(directory);

        String fileName = "cp_" + UUID.randomUUID() + extension;
        Path destination = directory.resolve(fileName).normalize();

        Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

        String fileUrl = "/uploads/clinical_photos/" + fileName;
        PhotoStage safeStage = stage != null ? stage : PhotoStage.BEFORE;
        PhotoCategory safeCategory = category != null ? category : PhotoCategory.INTRAORAL;
        String safeCaption = caption != null && !caption.trim().isEmpty() ? caption.trim() : "Ảnh chụp lâm sàng";
        LocalDateTime now = LocalDateTime.now();

        MedicalAttachment photo = new MedicalAttachment();
        photo.setOwnerType(AttachmentOwnerType.CLINICAL_PHOTO);
        photo.setOwnerId(visit != null && visit.getVisitId() != null ? visit.getVisitId() : profileId);
        photo.setPatientProfile(profile);
        photo.setVisit(visit);
        photo.setCategoryTag(safeCategory.name());
        photo.setFileName(fileName);
        photo.setFileUrl(fileUrl);
        photo.setFileMeta(MedicalAttachmentMetaVO.builder()
                .photoStage(safeStage.name())
                .photoCategory(safeCategory.name())
                .caption(safeCaption)
                .mimeType(contentType)
                .byteSize(file.getSize())
                .capturedAt(now)
                .build());

        MedicalAttachment saved = medicalAttachmentRepository.save(photo);
        log.info("Uploaded clinical photo ID {} for patient {}", saved.getAttachmentId(), profileId);

        return ClinicalPhotoResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public ClinicalPhotoResponseDTO registerPhotoForOrderItem(Long orderItemId, PhotoStage stage, PhotoCategory category, String caption, String imageUrl) {
        if (orderItemId == null || imageUrl == null || imageUrl.isBlank() || paraclinicalOrderItemRepository == null) {
            return null;
        }
        Optional<ParaclinicalOrderItem> optItem = paraclinicalOrderItemRepository.findById(orderItemId);
        if (optItem.isEmpty() || optItem.get().getOrder() == null) {
            return null;
        }
        ParaclinicalOrderItem item = optItem.get();
        Visit visit = item.getOrder().getVisit();
        PatientProfile profile = visit != null && visit.getPatientProfile() != null
                ? visit.getPatientProfile()
                : item.getOrder().getPatientProfile();
        if (profile == null) {
            return null;
        }

        String normalizedUrl = imageUrl.trim();
        if (visit != null && visit.getVisitId() != null) {
            for (MedicalAttachment existing : medicalAttachmentRepository
                    .findByOwnerTypeAndVisit_VisitIdOrderByCreatedAtDesc(AttachmentOwnerType.CLINICAL_PHOTO, visit.getVisitId())) {
                if (normalizedUrl.equals(existing.getFileUrl())) {
                    return ClinicalPhotoResponseDTO.fromEntity(existing);
                }
            }
        }

        String defaultCaption = item.getService() != null ? item.getService().getServiceName() : "Ảnh cận lâm sàng";
        if (item.getToothNumbers() != null && !item.getToothNumbers().isBlank()) {
            defaultCaption += " (" + item.getToothNumbers().trim() + ")";
        }

        PhotoStage safeStage = stage != null ? stage : PhotoStage.BEFORE;
        PhotoCategory safeCategory = category != null ? category : PhotoCategory.OTHER;
        String safeCaption = caption != null && !caption.trim().isEmpty() ? caption.trim() : defaultCaption;
        String fileName = normalizedUrl.contains("/") ? normalizedUrl.substring(normalizedUrl.lastIndexOf('/') + 1) : normalizedUrl;

        MedicalAttachment photo = new MedicalAttachment();
        photo.setOwnerType(AttachmentOwnerType.CLINICAL_PHOTO);
        photo.setOwnerId(visit != null && visit.getVisitId() != null ? visit.getVisitId() : profile.getProfileId());
        photo.setPatientProfile(profile);
        photo.setVisit(visit);
        photo.setCategoryTag(safeCategory.name());
        photo.setToothNumbers(item.getToothNumbers());
        photo.setFileName(fileName);
        photo.setFileUrl(normalizedUrl);
        photo.setFileMeta(MedicalAttachmentMetaVO.builder()
                .photoStage(safeStage.name())
                .photoCategory(safeCategory.name())
                .caption(safeCaption)
                .capturedAt(LocalDateTime.now())
                .build());

        MedicalAttachment saved = medicalAttachmentRepository.save(photo);
        log.info("Synced paraclinical image to medical_attachments ID {} for orderItem {}", saved.getAttachmentId(), orderItemId);
        return ClinicalPhotoResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public void deletePhoto(Long photoId) throws IOException {
        MedicalAttachment photo = medicalAttachmentRepository.findById(photoId)
                .filter(a -> a.getOwnerType() == AttachmentOwnerType.CLINICAL_PHOTO)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ảnh ID: " + photoId));
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                photo.getVisit(),
                "Hồ sơ bệnh án đã khóa hoặc đã hủy. Không thể xóa ảnh lâm sàng");

        try {
            String imageUrl = photo.getFileUrl();
            if (imageUrl != null && imageUrl.startsWith("/uploads/clinical_photos/")) {
                String fileName = imageUrl.substring("/uploads/clinical_photos/".length());
                Path filePath = Paths.get(uploadDir, "clinical_photos", fileName).toAbsolutePath().normalize();
                Files.deleteIfExists(filePath);
            }
        } catch (Exception e) {
            log.warn("Could not delete physical file for photo {}: {}", photoId, e.getMessage());
        }

        medicalAttachmentRepository.delete(photo);
        log.info("Deleted clinical photo ID {}", photoId);
    }

    @Override
    @Transactional
    public ClinicalPhotoResponseDTO updatePhoto(Long photoId, String caption, PhotoStage stage, PhotoCategory category) {
        MedicalAttachment photo = medicalAttachmentRepository.findById(photoId)
                .filter(a -> a.getOwnerType() == AttachmentOwnerType.CLINICAL_PHOTO)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ảnh ID: " + photoId));
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                photo.getVisit(),
                "Hồ sơ bệnh án đã khóa hoặc đã hủy. Không thể cập nhật ảnh lâm sàng");

        MedicalAttachmentMetaVO meta = photo.getOrCreateMeta();
        if (caption != null) {
            meta.setCaption(caption.trim());
        }
        if (stage != null) {
            meta.setPhotoStage(stage.name());
        }
        if (category != null) {
            meta.setPhotoCategory(category.name());
            photo.setCategoryTag(category.name());
        }

        MedicalAttachment updated = medicalAttachmentRepository.save(photo);
        return ClinicalPhotoResponseDTO.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getPhotoStatistics(Long profileId) {
        Map<String, Object> stats = new HashMap<>();
        List<MedicalAttachment> list = medicalAttachmentRepository
                .findByOwnerTypeAndPatientProfile_ProfileIdOrderByCreatedAtDesc(
                        AttachmentOwnerType.CLINICAL_PHOTO, profileId);
        long total = list.size();
        long before = 0L;
        long during = 0L;
        long after = 0L;
        for (MedicalAttachment att : list) {
            String stage = att.getFileMeta() != null ? att.getFileMeta().getPhotoStage() : null;
            if (PhotoStage.BEFORE.name().equalsIgnoreCase(stage)) before++;
            else if (PhotoStage.DURING.name().equalsIgnoreCase(stage)) during++;
            else if (PhotoStage.AFTER.name().equalsIgnoreCase(stage)) after++;
        }

        stats.put("total", total);
        stats.put("before", before);
        stats.put("during", during);
        stats.put("after", after);
        return stats;
    }
}
