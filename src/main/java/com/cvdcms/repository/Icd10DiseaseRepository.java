package com.cvdcms.repository;

import com.cvdcms.entity.Icd10Disease;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface Icd10DiseaseRepository extends JpaRepository<Icd10Disease, Long> {

    List<Icd10Disease> findAllByOrderByIcd10CodeAsc();

    List<Icd10Disease> findByIsActiveTrueAndIsDentalCommonTrueOrderByIcd10CodeAsc();

    Optional<Icd10Disease> findByIcd10CodeIgnoreCase(String icd10Code);

    boolean existsByIcd10CodeIgnoreCase(String icd10Code);

    boolean existsByIcd10CodeIgnoreCaseAndIcd10IdNot(String icd10Code, Long excludeId);

    @Query("""
            SELECT d FROM Icd10Disease d
            WHERE d.isActive = true
              AND (
                  LOWER(d.icd10Code) LIKE LOWER(CONCAT('%', :kw, '%'))
                  OR LOWER(d.diseaseNameVi) LIKE LOWER(CONCAT('%', :kw, '%'))
                  OR LOWER(COALESCE(d.diseaseNameEn, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
              )
            ORDER BY CASE WHEN d.isDentalCommon = true THEN 0 ELSE 1 END, d.icd10Code ASC
            """)
    List<Icd10Disease> searchActive(@Param("kw") String keyword, Pageable pageable);

    @Query("""
            SELECT d FROM Icd10Disease d
            WHERE LOWER(d.icd10Code) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(d.diseaseNameVi) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(COALESCE(d.diseaseNameEn, '')) LIKE LOWER(CONCAT('%', :kw, '%'))
            ORDER BY d.icd10Code ASC
            """)
    List<Icd10Disease> adminSearch(@Param("kw") String keyword);
}
