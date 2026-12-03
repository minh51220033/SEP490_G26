package com.cvdcms.service.impl;

import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.cvdcms.entity.Icd10Disease;
import com.cvdcms.repository.ExaminationDiagnosisRepository;
import com.cvdcms.repository.Icd10DiseaseRepository;
import com.cvdcms.service.Icd10DiseaseService;
import com.cvdcms.util.Icd10DentalCatalog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Danh mục ICD-10 Răng Hàm Mặt: lưu trữ bền vững trên bảng `icd10_diseases`,
 * tự động seed từ `data/icd10_dental.json` khi bảng trống và hỗ trợ fallback cho unit test.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class Icd10DiseaseServiceImpl implements Icd10DiseaseService {

    private final ExaminationDiagnosisRepository examinationDiagnosisRepository;
    private final Icd10DiseaseRepository icd10DiseaseRepository;

    public Icd10DiseaseServiceImpl(ExaminationDiagnosisRepository examinationDiagnosisRepository) {
        this(examinationDiagnosisRepository, null);
    }

    @Autowired
    public Icd10DiseaseServiceImpl(
            ExaminationDiagnosisRepository examinationDiagnosisRepository,
            @Autowired(required = false) Icd10DiseaseRepository icd10DiseaseRepository
    ) {
        this.examinationDiagnosisRepository = examinationDiagnosisRepository;
        this.icd10DiseaseRepository = icd10DiseaseRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedCatalogIfEmpty() {
        if (icd10DiseaseRepository == null || icd10DiseaseRepository.count() > 0) {
            return;
        }
        List<Icd10Disease> seedList = Icd10DentalCatalog.findAllOrdered().stream()
                .map(dto -> {
                    Icd10Disease entity = new Icd10Disease();
                    entity.setIcd10Code(dto.getIcd10Code());
                    entity.setDiseaseNameVi(dto.getDiseaseNameVi());
                    entity.setDiseaseNameEn(dto.getDiseaseNameEn());
                    entity.setIsDentalCommon(Boolean.TRUE.equals(dto.getIsDentalCommon()));
                    entity.setIsActive(dto.getIsActive() == null || Boolean.TRUE.equals(dto.getIsActive()));
                    return entity;
                })
                .toList();
        if (!seedList.isEmpty()) {
            icd10DiseaseRepository.saveAll(seedList);
            log.info("Đã seed {} mã ICD-10 Răng Hàm Mặt vào bảng icd10_diseases.", seedList.size());
        }
    }

    @Override
    public List<Icd10DiseaseDTO> searchDiseases(String keyword, int limit) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getCommonDentalDiseases();
        }
        if (icd10DiseaseRepository != null) {
            int max = (limit <= 0 || limit > 50) ? 20 : limit;
            return icd10DiseaseRepository.searchActive(keyword.trim(), PageRequest.of(0, max))
                    .stream().map(this::toDto).toList();
        }
        return Icd10DentalCatalog.searchActive(keyword.trim(), limit);
    }

    @Override
    public List<Icd10DiseaseDTO> getCommonDentalDiseases() {
        if (icd10DiseaseRepository != null) {
            return icd10DiseaseRepository.findByIsActiveTrueAndIsDentalCommonTrueOrderByIcd10CodeAsc()
                    .stream().map(this::toDto).toList();
        }
        return Icd10DentalCatalog.findCommonActive();
    }

    @Override
    public Icd10DiseaseDTO getByCode(String icd10Code) {
        if (icd10Code == null || icd10Code.trim().isEmpty()) {
            return null;
        }
        if (icd10DiseaseRepository != null) {
            return icd10DiseaseRepository.findByIcd10CodeIgnoreCase(icd10Code.trim())
                    .map(this::toDto)
                    .orElseGet(() -> Icd10DentalCatalog.findByCode(icd10Code.trim()).orElse(null));
        }
        return Icd10DentalCatalog.findByCode(icd10Code.trim()).orElse(null);
    }

    @Override
    public List<Icd10DiseaseDTO> getAllDiseases() {
        if (icd10DiseaseRepository != null) {
            return icd10DiseaseRepository.findAllByOrderByIcd10CodeAsc()
                    .stream().map(this::toDto).toList();
        }
        return Icd10DentalCatalog.findAllOrdered();
    }

    @Override
    public Icd10DiseaseDTO getDiseaseById(Long id) {
        if (icd10DiseaseRepository != null) {
            return icd10DiseaseRepository.findById(id)
                    .map(this::toDto)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
        }
        return Icd10DentalCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
    }

    @Override
    @Transactional
    public Icd10DiseaseDTO createDisease(Icd10DiseaseDTO dto) {
        validateDTO(dto);
        String code = dto.getIcd10Code().trim().toUpperCase();
        String nameVi = dto.getDiseaseNameVi().trim();
        String nameEn = dto.getDiseaseNameEn() != null ? dto.getDiseaseNameEn().trim() : null;
        boolean dentalCommon = Boolean.TRUE.equals(dto.getIsDentalCommon());
        boolean active = dto.getIsActive() != null ? dto.getIsActive() : true;

        if (icd10DiseaseRepository != null) {
            if (icd10DiseaseRepository.existsByIcd10CodeIgnoreCase(code)) {
                throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã tồn tại trong hệ thống.");
            }
            Icd10Disease entity = new Icd10Disease();
            entity.setIcd10Code(code);
            entity.setDiseaseNameVi(nameVi);
            entity.setDiseaseNameEn(nameEn);
            entity.setIsDentalCommon(dentalCommon);
            entity.setIsActive(active);
            Icd10DiseaseDTO saved = toDto(icd10DiseaseRepository.save(entity));
            syncCatalogMirrorAddOrUpdate(saved);
            return saved;
        }

        if (Icd10DentalCatalog.existsByCode(code)) {
            throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã tồn tại trong hệ thống.");
        }
        Icd10DiseaseDTO toAdd = Icd10DiseaseDTO.builder()
                .icd10Code(code)
                .diseaseNameVi(nameVi)
                .diseaseNameEn(nameEn)
                .isDentalCommon(dentalCommon)
                .isActive(active)
                .build();
        return Icd10DentalCatalog.add(toAdd);
    }

    @Override
    @Transactional
    public Icd10DiseaseDTO updateDisease(Long id, Icd10DiseaseDTO dto) {
        validateDTO(dto);
        String code = dto.getIcd10Code().trim().toUpperCase();
        String nameVi = dto.getDiseaseNameVi().trim();
        String nameEn = dto.getDiseaseNameEn() != null ? dto.getDiseaseNameEn().trim() : null;
        boolean dentalCommon = Boolean.TRUE.equals(dto.getIsDentalCommon());

        if (icd10DiseaseRepository != null) {
            Icd10Disease entity = icd10DiseaseRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
            if (icd10DiseaseRepository.existsByIcd10CodeIgnoreCaseAndIcd10IdNot(code, id)) {
                throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã được sử dụng bởi bản ghi khác.");
            }
            entity.setIcd10Code(code);
            entity.setDiseaseNameVi(nameVi);
            entity.setDiseaseNameEn(nameEn);
            entity.setIsDentalCommon(dentalCommon);
            if (dto.getIsActive() != null) {
                entity.setIsActive(dto.getIsActive());
            }
            Icd10DiseaseDTO saved = toDto(icd10DiseaseRepository.save(entity));
            syncCatalogMirrorAddOrUpdate(saved);
            return saved;
        }

        Icd10DentalCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
        if (Icd10DentalCatalog.existsByCodeAndIdNot(code, id)) {
            throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã được sử dụng bởi bản ghi khác.");
        }
        Icd10DiseaseDTO toUpdate = Icd10DiseaseDTO.builder()
                .icd10Id(id)
                .icd10Code(code)
                .diseaseNameVi(nameVi)
                .diseaseNameEn(nameEn)
                .isDentalCommon(dentalCommon)
                .isActive(dto.getIsActive())
                .build();
        return Icd10DentalCatalog.update(id, toUpdate);
    }

    @Override
    @Transactional
    public void toggleDiseaseStatus(Long id) {
        if (icd10DiseaseRepository != null) {
            Icd10Disease entity = icd10DiseaseRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
            entity.setIsActive(!Boolean.TRUE.equals(entity.getIsActive()));
            Icd10DiseaseDTO saved = toDto(icd10DiseaseRepository.save(entity));
            syncCatalogMirrorAddOrUpdate(saved);
            return;
        }
        Icd10DentalCatalog.toggleStatus(id);
    }

    @Override
    @Transactional
    public void deleteDisease(Long id) {
        if (icd10DiseaseRepository != null) {
            Icd10Disease entity = icd10DiseaseRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
            if (examinationDiagnosisRepository != null
                    && examinationDiagnosisRepository.existsByIcd10CodeIgnoreCase(entity.getIcd10Code())) {
                throw new IllegalArgumentException("Không thể xóa mã ICD-10 '" + entity.getIcd10Code()
                        + "' vì đã được ghi nhận trong hồ sơ khám/chẩn đoán. Bạn có thể chuyển sang trạng thái 'Ngừng dùng'.");
            }
            icd10DiseaseRepository.delete(entity);
            Icd10DentalCatalog.findByCode(entity.getIcd10Code())
                    .ifPresent(d -> {
                        if (d.getIcd10Id() != null) {
                            Icd10DentalCatalog.remove(d.getIcd10Id());
                        }
                    });
            return;
        }
        Icd10DiseaseDTO disease = Icd10DentalCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
        if (examinationDiagnosisRepository != null
                && examinationDiagnosisRepository.existsByIcd10CodeIgnoreCase(disease.getIcd10Code())) {
            throw new IllegalArgumentException("Không thể xóa mã ICD-10 '" + disease.getIcd10Code()
                    + "' vì đã được ghi nhận trong hồ sơ khám/chẩn đoán. Bạn có thể chuyển sang trạng thái 'Ngừng dùng'.");
        }
        Icd10DentalCatalog.remove(id);
    }

    @Override
    public List<Icd10DiseaseDTO> adminSearch(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAllDiseases();
        }
        if (icd10DiseaseRepository != null) {
            return icd10DiseaseRepository.adminSearch(keyword.trim())
                    .stream().map(this::toDto).toList();
        }
        return Icd10DentalCatalog.adminSearch(keyword.trim());
    }

    private Icd10DiseaseDTO toDto(Icd10Disease e) {
        return Icd10DiseaseDTO.builder()
                .icd10Id(e.getIcd10Id())
                .icd10Code(e.getIcd10Code())
                .diseaseNameVi(e.getDiseaseNameVi())
                .diseaseNameEn(e.getDiseaseNameEn())
                .isDentalCommon(Boolean.TRUE.equals(e.getIsDentalCommon()))
                .isActive(Boolean.TRUE.equals(e.getIsActive()))
                .build();
    }

    private void syncCatalogMirrorAddOrUpdate(Icd10DiseaseDTO dto) {
        if (dto == null || dto.getIcd10Code() == null) return;
        Icd10DentalCatalog.findByCode(dto.getIcd10Code()).ifPresentOrElse(
                existing -> {
                    if (existing.getIcd10Id() != null) {
                        Icd10DentalCatalog.update(existing.getIcd10Id(), dto);
                    }
                },
                () -> Icd10DentalCatalog.add(dto)
        );
    }

    private void validateDTO(Icd10DiseaseDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu không được để trống.");
        }
        if (dto.getIcd10Code() == null || dto.getIcd10Code().trim().isEmpty()) {
            throw new IllegalArgumentException("Mã ICD-10 không được để trống.");
        }
        if (dto.getDiseaseNameVi() == null || dto.getDiseaseNameVi().trim().isEmpty()) {
            throw new IllegalArgumentException("Tên bệnh (tiếng Việt) không được để trống.");
        }
    }
}
