package com.cvdcms.service.impl;

import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.cvdcms.repository.ExaminationDiagnosisRepository;
import com.cvdcms.service.Icd10DiseaseService;
import com.cvdcms.util.Icd10DentalCatalog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Danh mục ICD-10 Răng Hàm Mặt sử dụng static JSON resource (data/icd10_dental.json),
 * không cần bảng icd10_diseases trong DB 33 bảng (Wave 6B).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Icd10DiseaseServiceImpl implements Icd10DiseaseService {

    private final ExaminationDiagnosisRepository examinationDiagnosisRepository;

    @Override
    public List<Icd10DiseaseDTO> searchDiseases(String keyword, int limit) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getCommonDentalDiseases();
        }
        return Icd10DentalCatalog.searchActive(keyword.trim(), limit);
    }

    @Override
    public List<Icd10DiseaseDTO> getCommonDentalDiseases() {
        return Icd10DentalCatalog.findCommonActive();
    }

    @Override
    public Icd10DiseaseDTO getByCode(String icd10Code) {
        if (icd10Code == null || icd10Code.trim().isEmpty()) {
            return null;
        }
        return Icd10DentalCatalog.findByCode(icd10Code.trim()).orElse(null);
    }

    @Override
    public List<Icd10DiseaseDTO> getAllDiseases() {
        return Icd10DentalCatalog.findAllOrdered();
    }

    @Override
    public Icd10DiseaseDTO getDiseaseById(Long id) {
        return Icd10DentalCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
    }

    @Override
    public Icd10DiseaseDTO createDisease(Icd10DiseaseDTO dto) {
        validateDTO(dto);
        String code = dto.getIcd10Code().trim().toUpperCase();
        if (Icd10DentalCatalog.existsByCode(code)) {
            throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã tồn tại trong hệ thống.");
        }
        Icd10DiseaseDTO toAdd = Icd10DiseaseDTO.builder()
                .icd10Code(code)
                .diseaseNameVi(dto.getDiseaseNameVi().trim())
                .diseaseNameEn(dto.getDiseaseNameEn() != null ? dto.getDiseaseNameEn().trim() : null)
                .isDentalCommon(Boolean.TRUE.equals(dto.getIsDentalCommon()))
                .isActive(dto.getIsActive() != null ? dto.getIsActive() : true)
                .build();
        return Icd10DentalCatalog.add(toAdd);
    }

    @Override
    public Icd10DiseaseDTO updateDisease(Long id, Icd10DiseaseDTO dto) {
        validateDTO(dto);
        Icd10DentalCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id));
        String code = dto.getIcd10Code().trim().toUpperCase();
        if (Icd10DentalCatalog.existsByCodeAndIdNot(code, id)) {
            throw new IllegalArgumentException("Mã ICD-10 '" + code + "' đã được sử dụng bởi bản ghi khác.");
        }
        Icd10DiseaseDTO toUpdate = Icd10DiseaseDTO.builder()
                .icd10Id(id)
                .icd10Code(code)
                .diseaseNameVi(dto.getDiseaseNameVi().trim())
                .diseaseNameEn(dto.getDiseaseNameEn() != null ? dto.getDiseaseNameEn().trim() : null)
                .isDentalCommon(Boolean.TRUE.equals(dto.getIsDentalCommon()))
                .isActive(dto.getIsActive())
                .build();
        return Icd10DentalCatalog.update(id, toUpdate);
    }

    @Override
    public void toggleDiseaseStatus(Long id) {
        Icd10DentalCatalog.toggleStatus(id);
    }

    @Override
    public void deleteDisease(Long id) {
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
        return Icd10DentalCatalog.adminSearch(keyword.trim());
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
