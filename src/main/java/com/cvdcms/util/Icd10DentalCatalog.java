package com.cvdcms.util;

import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Danh mục ICD-10 Răng Hàm Mặt tĩnh (read-only resource từ data/icd10_dental.json),
 * thay thế bảng icd10_diseases theo schema chuẩn 33 bảng (Wave 6B).
 */
@Slf4j
public final class Icd10DentalCatalog {

    private static final List<Icd10DiseaseDTO> ENTRIES = new CopyOnWriteArrayList<>();
    private static final AtomicLong ID_SEQ = new AtomicLong(100L);

    static {
        loadFromClasspath();
    }

    private Icd10DentalCatalog() {
    }

    private static void loadFromClasspath() {
        try {
            ClassPathResource resource = new ClassPathResource("data/icd10_dental.json");
            if (resource.exists()) {
                ObjectMapper mapper = new ObjectMapper();
                try (InputStream in = resource.getInputStream()) {
                    List<Icd10DiseaseDTO> loaded = mapper.readValue(in, new TypeReference<List<Icd10DiseaseDTO>>() {});
                    if (loaded != null) {
                        ENTRIES.clear();
                        long maxId = 0L;
                        for (Icd10DiseaseDTO dto : loaded) {
                            if (dto.getIcd10Id() != null && dto.getIcd10Id() > maxId) {
                                maxId = dto.getIcd10Id();
                            }
                            if (dto.getIsActive() == null) dto.setIsActive(true);
                            if (dto.getIsDentalCommon() == null) dto.setIsDentalCommon(false);
                            ENTRIES.add(dto);
                        }
                        ID_SEQ.set(Math.max(100L, maxId + 1));
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Không thể tải danh mục ICD-10 từ data/icd10_dental.json: {}", ex.getMessage());
        }
    }

    public static List<Icd10DiseaseDTO> findAllOrdered() {
        return ENTRIES.stream()
                .sorted(Comparator.comparing(Icd10DiseaseDTO::getIcd10Code, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(Icd10DentalCatalog::copy)
                .toList();
    }

    public static List<Icd10DiseaseDTO> findCommonActive() {
        return ENTRIES.stream()
                .filter(d -> Boolean.TRUE.equals(d.getIsActive()) && Boolean.TRUE.equals(d.getIsDentalCommon()))
                .sorted(Comparator.comparing(Icd10DiseaseDTO::getIcd10Code, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(Icd10DentalCatalog::copy)
                .toList();
    }

    public static Optional<Icd10DiseaseDTO> findByCode(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        String trimmed = code.trim();
        return ENTRIES.stream()
                .filter(d -> d.getIcd10Code() != null && d.getIcd10Code().equalsIgnoreCase(trimmed))
                .findFirst()
                .map(Icd10DentalCatalog::copy);
    }

    public static Optional<Icd10DiseaseDTO> findById(Long id) {
        if (id == null) return Optional.empty();
        return ENTRIES.stream()
                .filter(d -> Objects.equals(d.getIcd10Id(), id))
                .findFirst()
                .map(Icd10DentalCatalog::copy);
    }

    public static List<Icd10DiseaseDTO> searchActive(String keyword, int limit) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        int max = (limit <= 0 || limit > 50) ? 20 : limit;
        return ENTRIES.stream()
                .filter(d -> Boolean.TRUE.equals(d.getIsActive()))
                .filter(d -> matches(d, kw))
                .sorted(Comparator
                        .comparing((Icd10DiseaseDTO d) -> !Boolean.TRUE.equals(d.getIsDentalCommon()))
                        .thenComparing(Icd10DiseaseDTO::getIcd10Code, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(max)
                .map(Icd10DentalCatalog::copy)
                .toList();
    }

    public static List<Icd10DiseaseDTO> adminSearch(String keyword) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return ENTRIES.stream()
                .filter(d -> matches(d, kw))
                .sorted(Comparator.comparing(Icd10DiseaseDTO::getIcd10Code, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(Icd10DentalCatalog::copy)
                .toList();
    }

    public static boolean existsByCode(String code) {
        return findByCode(code).isPresent();
    }

    public static boolean existsByCodeAndIdNot(String code, Long excludeId) {
        if (code == null || code.isBlank()) return false;
        String trimmed = code.trim();
        return ENTRIES.stream()
                .anyMatch(d -> d.getIcd10Code() != null
                        && d.getIcd10Code().equalsIgnoreCase(trimmed)
                        && !Objects.equals(d.getIcd10Id(), excludeId));
    }

    public static Icd10DiseaseDTO add(Icd10DiseaseDTO dto) {
        Icd10DiseaseDTO created = copy(dto);
        if (created.getIcd10Id() == null) {
            created.setIcd10Id(ID_SEQ.getAndIncrement());
        }
        ENTRIES.add(created);
        return copy(created);
    }

    public static Icd10DiseaseDTO update(Long id, Icd10DiseaseDTO dto) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            Icd10DiseaseDTO existing = ENTRIES.get(i);
            if (Objects.equals(existing.getIcd10Id(), id)) {
                Icd10DiseaseDTO updated = copy(existing);
                updated.setIcd10Code(dto.getIcd10Code());
                updated.setDiseaseNameVi(dto.getDiseaseNameVi());
                updated.setDiseaseNameEn(dto.getDiseaseNameEn());
                updated.setIsDentalCommon(dto.getIsDentalCommon());
                if (dto.getIsActive() != null) {
                    updated.setIsActive(dto.getIsActive());
                }
                ENTRIES.set(i, updated);
                return copy(updated);
            }
        }
        throw new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id);
    }

    public static void toggleStatus(Long id) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            Icd10DiseaseDTO existing = ENTRIES.get(i);
            if (Objects.equals(existing.getIcd10Id(), id)) {
                Icd10DiseaseDTO updated = copy(existing);
                updated.setIsActive(!Boolean.TRUE.equals(existing.getIsActive()));
                ENTRIES.set(i, updated);
                return;
            }
        }
        throw new IllegalArgumentException("Không tìm thấy mã ICD-10 với ID: " + id);
    }

    public static void remove(Long id) {
        ENTRIES.removeIf(d -> Objects.equals(d.getIcd10Id(), id));
    }

    public static String resolveNameVi(String code) {
        return findByCode(code).map(Icd10DiseaseDTO::getDiseaseNameVi).orElse(null);
    }

    public static String resolveNameEn(String code) {
        return findByCode(code).map(Icd10DiseaseDTO::getDiseaseNameEn).orElse(null);
    }

    private static boolean matches(Icd10DiseaseDTO d, String kw) {
        if (kw.isEmpty()) return true;
        return (d.getIcd10Code() != null && d.getIcd10Code().toLowerCase(Locale.ROOT).contains(kw))
                || (d.getDiseaseNameVi() != null && d.getDiseaseNameVi().toLowerCase(Locale.ROOT).contains(kw))
                || (d.getDiseaseNameEn() != null && d.getDiseaseNameEn().toLowerCase(Locale.ROOT).contains(kw));
    }

    private static Icd10DiseaseDTO copy(Icd10DiseaseDTO s) {
        if (s == null) return null;
        return Icd10DiseaseDTO.builder()
                .icd10Id(s.getIcd10Id())
                .icd10Code(s.getIcd10Code())
                .diseaseNameVi(s.getDiseaseNameVi())
                .diseaseNameEn(s.getDiseaseNameEn())
                .isDentalCommon(Boolean.TRUE.equals(s.getIsDentalCommon()))
                .isActive(s.getIsActive() != null ? s.getIsActive() : true)
                .build();
    }
}
