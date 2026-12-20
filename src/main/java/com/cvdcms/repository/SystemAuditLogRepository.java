package com.cvdcms.repository;

import com.cvdcms.entity.SystemAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface SystemAuditLogRepository extends JpaRepository<SystemAuditLog, Long> {

    List<SystemAuditLog> findByEntityTableAndEntityIdOrderByCreatedAtDesc(String entityTable, Long entityId);

    List<SystemAuditLog> findByEntityTableAndEntityIdOrderByCreatedAtAscLogIdAsc(String entityTable, Long entityId);

    List<SystemAuditLog> findByEntityTableAndEntityIdOrderByCreatedAtDescLogIdDesc(String entityTable, Long entityId);

    List<SystemAuditLog> findByEntityTableOrderByCreatedAtDescLogIdDesc(String entityTable);

    List<SystemAuditLog> findByEntityTableAndActionOrderByCreatedAtDescLogIdDesc(String entityTable, String action);

    boolean existsByEntityTableAndEntityIdAndAction(String entityTable, Long entityId, String action);

    long countByEntityTable(String entityTable);

    long countByEntityTableAndAction(String entityTable, String action);

    @Query(
        value = """
            SELECT l FROM SystemAuditLog l
            LEFT JOIN FETCH l.user u
            LEFT JOIN FETCH l.branch b
            WHERE (:branchId IS NULL OR (b IS NOT NULL AND b.branchId = :branchId))
              AND (:userId IS NULL OR (u IS NOT NULL AND u.userId = :userId))
              AND (
                  :action IS NULL OR :action = ''
                  OR (:action = '__GROUP_UPDATE__' AND (l.action LIKE 'UPDATE%' OR l.action LIKE '%EDIT%' OR l.action LIKE '%CHANGE%'))
                  OR (:action = '__GROUP_SENSITIVE__' AND (l.action LIKE 'DELETE%' OR l.action LIKE '%CANCEL%' OR l.action LIKE '%REFUND%' OR l.action LIKE '%BAN%' OR l.action LIKE '%REJECT%'))
                  OR (:action <> '__GROUP_UPDATE__' AND :action <> '__GROUP_SENSITIVE__' AND l.action = :action)
              )
              AND (:entityTable IS NULL OR :entityTable = '' OR l.entityTable = :entityTable)
              AND (:startDate IS NULL OR l.createdAt >= :startDate)
              AND (:endDate IS NULL OR l.createdAt <= :endDate)
              AND (
                  :keyword IS NULL OR :keyword = ''
                  OR LOWER(l.action) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR LOWER(l.entityTable) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR (l.ipAddress IS NOT NULL AND LOWER(l.ipAddress) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  OR (u IS NOT NULL AND LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')))
              )
            ORDER BY l.createdAt DESC
        """,
        countQuery = """
            SELECT COUNT(l) FROM SystemAuditLog l
            LEFT JOIN l.user u
            LEFT JOIN l.branch b
            WHERE (:branchId IS NULL OR (b IS NOT NULL AND b.branchId = :branchId))
              AND (:userId IS NULL OR (u IS NOT NULL AND u.userId = :userId))
              AND (
                  :action IS NULL OR :action = ''
                  OR (:action = '__GROUP_UPDATE__' AND (l.action LIKE 'UPDATE%' OR l.action LIKE '%EDIT%' OR l.action LIKE '%CHANGE%'))
                  OR (:action = '__GROUP_SENSITIVE__' AND (l.action LIKE 'DELETE%' OR l.action LIKE '%CANCEL%' OR l.action LIKE '%REFUND%' OR l.action LIKE '%BAN%' OR l.action LIKE '%REJECT%'))
                  OR (:action <> '__GROUP_UPDATE__' AND :action <> '__GROUP_SENSITIVE__' AND l.action = :action)
              )
              AND (:entityTable IS NULL OR :entityTable = '' OR l.entityTable = :entityTable)
              AND (:startDate IS NULL OR l.createdAt >= :startDate)
              AND (:endDate IS NULL OR l.createdAt <= :endDate)
              AND (
                  :keyword IS NULL OR :keyword = ''
                  OR LOWER(l.action) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR LOWER(l.entityTable) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR (l.ipAddress IS NOT NULL AND LOWER(l.ipAddress) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  OR (u IS NOT NULL AND LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')))
              )
        """
    )
    Page<SystemAuditLog> findFilteredLogs(
            @Param("branchId") Long branchId,
            @Param("userId") Long userId,
            @Param("action") String action,
            @Param("entityTable") String entityTable,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("SELECT DISTINCT l.action FROM SystemAuditLog l WHERE l.action IS NOT NULL AND l.action <> '' ORDER BY l.action ASC")
    List<String> findDistinctActions();

    @Query("SELECT DISTINCT l.entityTable FROM SystemAuditLog l WHERE l.entityTable IS NOT NULL AND l.entityTable <> '' ORDER BY l.entityTable ASC")
    List<String> findDistinctEntityTables();

    long countByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("SELECT COUNT(l) FROM SystemAuditLog l WHERE l.action LIKE 'CREATE%' OR l.action LIKE '%INSERT%' OR l.action LIKE '%ADD%'")
    long countCreateActions();

    @Query("SELECT COUNT(l) FROM SystemAuditLog l WHERE l.action LIKE 'UPDATE%' OR l.action LIKE '%EDIT%' OR l.action LIKE '%CHANGE%'")
    long countUpdateActions();

    @Query("SELECT COUNT(l) FROM SystemAuditLog l WHERE l.action LIKE 'DELETE%' OR l.action LIKE '%CANCEL%' OR l.action LIKE '%REFUND%' OR l.action LIKE '%BAN%' OR l.action LIKE '%REJECT%'")
    long countSensitiveActions();

    @Query("""
        SELECT l FROM SystemAuditLog l
        LEFT JOIN FETCH l.user u
        WHERE l.branch.branchId = :branchId
          AND l.action = :action
          AND l.createdAt >= :since
        ORDER BY l.createdAt DESC, l.logId DESC
    """)
    List<SystemAuditLog> findRecentBranchActions(@Param("branchId") Long branchId,
                                                 @Param("action") String action,
                                                 @Param("since") LocalDateTime since);

    @Query("""
        SELECT l FROM SystemAuditLog l
        LEFT JOIN FETCH l.user u
        WHERE l.entityTable = :entityTable
          AND l.entityId IN :entityIds
          AND l.action = :action
        ORDER BY l.createdAt DESC, l.logId DESC
    """)
    List<SystemAuditLog> findLatestForEntities(@Param("entityTable") String entityTable,
                                               @Param("entityIds") Collection<Long> entityIds,
                                               @Param("action") String action);

    @Query("""
        SELECT l FROM SystemAuditLog l
        LEFT JOIN FETCH l.user u
        LEFT JOIN FETCH l.branch b
        WHERE l.entityTable = :entityTable
          AND (:branchId IS NULL OR (b IS NOT NULL AND b.branchId = :branchId))
          AND l.createdAt BETWEEN :fromDateTime AND :toDateTime
        ORDER BY l.createdAt DESC, l.logId DESC
    """)
    List<SystemAuditLog> findByEntityTableAndBranchAndCreatedAtBetween(
            @Param("entityTable") String entityTable,
            @Param("branchId") Long branchId,
            @Param("fromDateTime") LocalDateTime fromDateTime,
            @Param("toDateTime") LocalDateTime toDateTime);
}
