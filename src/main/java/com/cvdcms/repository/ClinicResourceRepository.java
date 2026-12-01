package com.cvdcms.repository;

import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ClinicResourceType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClinicResourceRepository extends JpaRepository<ClinicResource, Long> {

    List<ClinicResource> findByResourceType(ClinicResourceType resourceType);

    List<ClinicResource> findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
            Long branchId, ClinicResourceType resourceType);

    List<ClinicResource> findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
            Long branchId, ClinicResourceType resourceType, String status);

    List<ClinicResource> findByParentResourceResourceIdAndResourceTypeOrderByResourceCodeAsc(
            Long parentResourceId, ClinicResourceType resourceType);

    long countByParentResourceResourceIdAndResourceType(
            Long parentResourceId, ClinicResourceType resourceType);

    long countByBranchBranchIdAndResourceTypeAndStatus(
            Long branchId, ClinicResourceType resourceType, String status);

    boolean existsByBranchBranchIdAndResourceCode(Long branchId, String resourceCode);

    boolean existsByBranchBranchIdAndResourceCodeAndResourceIdNot(
            Long branchId, String resourceCode, Long resourceId);

    Optional<ClinicResource> findByResourceIdAndResourceType(Long resourceId, ClinicResourceType resourceType);

    List<ClinicResource> findByResourceIdInAndResourceType(
            Collection<Long> resourceIds, ClinicResourceType resourceType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM ClinicResource r
            WHERE r.resourceId IN :resourceIds
              AND r.resourceType = :resourceType
            ORDER BY r.resourceId ASC
            """)
    List<ClinicResource> findByIdInAndTypeForUpdateOrderByResourceIdAsc(
            @Param("resourceIds") Collection<Long> resourceIds,
            @Param("resourceType") ClinicResourceType resourceType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM ClinicResource r
            WHERE r.parentResource.resourceId IN :parentRoomIds
              AND r.resourceType = :resourceType
              AND r.status NOT IN :excludedStatuses
            ORDER BY r.resourceId ASC
            """)
    List<ClinicResource> findChildrenByParentIdsForUpdateOrderByResourceIdAsc(
            @Param("parentRoomIds") Collection<Long> parentRoomIds,
            @Param("resourceType") ClinicResourceType resourceType,
            @Param("excludedStatuses") Collection<String> excludedStatuses);
}
