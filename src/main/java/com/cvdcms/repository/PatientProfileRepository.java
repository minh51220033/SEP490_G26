package com.cvdcms.repository;

import com.cvdcms.entity.PatientProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public interface PatientProfileRepository extends JpaRepository<PatientProfile, Long> {

    List<PatientProfile> findByOwnerUser_UserIdOrderByProfileIdDesc(Long userId);

    Optional<PatientProfile> findByProfileIdAndOwnerUser_UserId(Long profileId, Long userId);

    boolean existsByOwnerUser_UserId(Long userId);

    List<PatientProfile> findAllByOwnerUser_UserId(Long userId);

    Optional<PatientProfile> findByPatientCode(String patientCode);

    List<PatientProfile> findByPhoneNumber(String phoneNumber);

    Optional<PatientProfile> findByIdCardNumber(String idCardNumber);

    boolean existsByPhoneNumberIn(Collection<String> phoneNumbers);

    // Compatibility default methods (isDefault is stored in contact_guardian_json)
    default boolean existsByUser_UserIdAndIsDefaultTrue(Long userId) {
        return findByOwnerUser_UserIdOrderByProfileIdDesc(userId).stream()
                .anyMatch(p -> Boolean.TRUE.equals(p.getIsDefault()));
    }

    default Optional<PatientProfile> findFirstByUser_UserIdAndIsDefaultTrue(Long userId) {
        return findByOwnerUser_UserIdOrderByProfileIdDesc(userId).stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsDefault()))
                .findFirst();
    }

    default Optional<PatientProfile> findFirstByUser_UserIdAndIsDefaultTrueAndStatus(Long userId, String status) {
        return findByOwnerUser_UserIdOrderByProfileIdDesc(userId).stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsDefault())
                        && (status == null || status.equalsIgnoreCase(p.getStatus())))
                .findFirst();
    }

    default List<PatientProfile> findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(Long userId) {
        return findByOwnerUser_UserIdOrderByProfileIdDesc(userId).stream()
                .sorted(Comparator.comparing((PatientProfile p) -> Boolean.TRUE.equals(p.getIsDefault())).reversed()
                        .thenComparing(PatientProfile::getProfileId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    default Optional<PatientProfile> findByProfileIdAndUser_UserId(Long profileId, Long userId) {
        return findByProfileIdAndOwnerUser_UserId(profileId, userId);
    }

    default boolean existsByUser_UserId(Long userId) {
        return existsByOwnerUser_UserId(userId);
    }

    default List<PatientProfile> findAllByUser_UserId(Long userId) {
        return findAllByOwnerUser_UserId(userId);
    }

    @Query("""
    SELECT p FROM PatientProfile p
    WHERE LOWER(p.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
       OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
       OR p.phoneNumber LIKE CONCAT('%', :keyword, '%')
       OR p.profileId = :profileId
    ORDER BY p.profileId DESC
    """)
    List<PatientProfile> searchPatientsByKeywordAndId(
            @Param("keyword") String keyword,
            @Param("profileId") Long profileId
    );

    default List<PatientProfile> searchPatients(String query) {
        String keyword = query == null ? "" : query.trim();
        Long profileId = null;

        try {
            profileId = Long.valueOf(keyword);
        } catch (NumberFormatException ignored) {
            // Từ khóa không phải ID: vẫn tìm theo tên, mã và số điện thoại.
        }

        return searchPatientsByKeywordAndId(keyword, profileId);
    }

    List<PatientProfile> findTop15ByOrderByProfileIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PatientProfile p WHERE p.profileId = :profileId")
    Optional<PatientProfile> findByIdForUpdate(@Param("profileId") Long profileId);

    @Query("""
        SELECT p FROM PatientProfile p
        LEFT JOIN FETCH p.membershipTier t
        LEFT JOIN FETCH p.preferredBranch b
        WHERE LOWER(p.status) = 'active'
          AND (:branchId IS NULL OR b.branchId = :branchId)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR p.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        ORDER BY p.profileId DESC
    """)
    List<PatientProfile> searchActivePatientsForLoyalty(
            @Param("keyword") String keyword,
            @Param("branchId") Long branchId
    );

    @Query("""
        SELECT COUNT(p) FROM PatientProfile p
        WHERE (:branchIds IS NULL OR p.preferredBranch.branchId IN :branchIds)
          AND (:startDate IS NULL OR p.createdAt >= :startDate)
          AND (:endDate IS NULL OR p.createdAt <= :endDate)
    """)
    long countNewPatientsByBranchesAndPeriod(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") java.time.LocalDateTime startDate,
            @Param("endDate") java.time.LocalDateTime endDate
    );

    @Query(value = """
        SELECT * FROM patients
        WHERE odontogram_state_json IS NOT NULL
          AND JSON_CONTAINS(odontogram_state_json, CONCAT('{"odontogramId":', :odontogramId, '}'), '$.entries')
    """, nativeQuery = true)
    List<PatientProfile> findAllByOdontogramId(@Param("odontogramId") Long odontogramId);

    @Query(value = """
        SELECT COALESCE(MAX(jt.oid), 0)
        FROM patients p,
             JSON_TABLE(p.odontogram_state_json, '$.entries[*]' COLUMNS (oid BIGINT PATH '$.odontogramId')) jt
        WHERE p.odontogram_state_json IS NOT NULL
    """, nativeQuery = true)
    Long findMaxOdontogramId();
}
