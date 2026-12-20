package com.cvdcms.repository;

import com.cvdcms.DTO.ServiceCategoryDTO;
import com.cvdcms.entity.Service;
import com.cvdcms.entity.enums.ServiceStatus;
import com.cvdcms.entity.enums.ServiceType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Repository
public interface ServiceRepository extends JpaRepository<Service, Long> {

    // =========================================================================
    // Derived & JPQL Queries on v2 `services` columns
    // =========================================================================

    Optional<Service> findByServiceCode(String serviceCode);

    boolean existsByServiceCodeIgnoreCase(String serviceCode);

    List<Service> findAllByOrderByServiceNameAsc();

    List<Service> findByIsActiveOrderByServiceNameAsc(Boolean isActive);

    List<Service> findByIsParaclinicalTrueAndIsActive(Boolean isActive);

    List<Service> findByServiceTypeInAndIsActive(List<ServiceType> types, Boolean isActive);

    List<Service> findByCategoryCodeOrderByServiceNameAsc(String categoryCode);

    boolean existsByCategoryCode(String categoryCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT item FROM Service item WHERE item.serviceId = :id")
    Optional<Service> findForDeletion(@Param("id") Long id);

    @Query(value = """
        SELECT CASE WHEN
            EXISTS (SELECT 1 FROM appointments WHERE service_id = :serviceId)
            OR EXISTS (SELECT 1 FROM treatment_plan_items WHERE service_id = :serviceId)
            OR EXISTS (SELECT 1 FROM performed_services WHERE service_id = :serviceId)
            OR EXISTS (SELECT 1 FROM invoice_items WHERE service_id = :serviceId)
            OR EXISTS (
                SELECT 1 FROM promotions
                WHERE conditions_json IS NOT NULL
                  AND (
                      JSON_EXTRACT(conditions_json, '$.applicableServiceId') = :serviceId
                      OR (
                          JSON_EXTRACT(conditions_json, '$.applicableServiceIds') IS NOT NULL
                          AND JSON_CONTAINS(JSON_EXTRACT(conditions_json, '$.applicableServiceIds'), CAST(:serviceId AS JSON))
                      )
                  )
            )
        THEN 1 ELSE 0 END
        """, nativeQuery = true)
    int hasUsageReferences(@Param("serviceId") Long serviceId);

    // =========================================================================
    // Compatibility Default Methods (preserving legacy signatures)
    // =========================================================================

    default List<Service> findByStatusOrderByCategory_DisplayOrderAscServiceNameAsc(ServiceStatus status) {
        boolean active = (status == null || status == ServiceStatus.ACTIVE);
        return findByIsActiveOrderByServiceNameAsc(active).stream()
                .sorted(Comparator
                        .comparingInt((Service s) -> s.getCategory() != null && s.getCategory().getDisplayOrder() != null
                                ? s.getCategory().getDisplayOrder() : 0)
                        .thenComparing(Service::getServiceName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    default List<Service> findAllActiveWithCategory(ServiceStatus status) {
        return findByStatusOrderByCategory_DisplayOrderAscServiceNameAsc(status);
    }

    default List<Service> findByIsParaclinicalTrueAndStatus(ServiceStatus status) {
        return findByIsParaclinicalTrueAndIsActive(status == null || status == ServiceStatus.ACTIVE);
    }

    default List<Service> findByServiceTypeInAndStatus(List<ServiceType> types, ServiceStatus status) {
        return findByServiceTypeInAndIsActive(types, status == null || status == ServiceStatus.ACTIVE);
    }

    default boolean existsByImageUrlAndServiceIdNot(String imageUrl, Long serviceId) {
        if (imageUrl == null) return false;
        return findAll().stream()
                .anyMatch(s -> !Objects.equals(s.getServiceId(), serviceId) && imageUrl.equals(s.getImageUrl()));
    }

    default boolean existsByImageUrl(String imageUrl) {
        if (imageUrl == null) return false;
        return findAll().stream().anyMatch(s -> imageUrl.equals(s.getImageUrl()));
    }

    default Optional<Service> findWithCategoryByServiceId(Long serviceId) {
        return findById(serviceId);
    }

    default String resolveCategoryCodeById(List<Service> services, Long categoryId) {
        if (categoryId == null) return null;
        return services.stream()
                .filter(s -> s.getCategory() != null && Objects.equals(categoryId, s.getCategory().getCategoryId()))
                .map(Service::getCategoryCode)
                .filter(code -> code != null && !code.isBlank())
                .findFirst()
                .orElse(null);
    }

    default boolean matchesCategoryFilter(Service s, Long categoryId, String targetCategoryCode) {
        if (categoryId == null) return true;
        if (s.getCategory() != null && Objects.equals(categoryId, s.getCategory().getCategoryId())) {
            return true;
        }
        return targetCategoryCode != null
                && s.getCategoryCode() != null
                && s.getCategoryCode().equalsIgnoreCase(targetCategoryCode);
    }

    default List<Service> findByCategory_CategoryIdOrderByServiceNameAsc(Long categoryId) {
        if (categoryId == null) return List.of();
        List<Service> all = findAllByOrderByServiceNameAsc();
        String targetCode = resolveCategoryCodeById(all, categoryId);
        return all.stream()
                .filter(s -> matchesCategoryFilter(s, categoryId, targetCode))
                .toList();
    }

    default List<Service> findByStatusAndCategory_IsActiveTrueOrderByServiceNameAsc(ServiceStatus status) {
        boolean active = (status == null || status == ServiceStatus.ACTIVE);
        return findByIsActiveOrderByServiceNameAsc(active).stream()
                .filter(s -> s.getCategory() == null || Boolean.TRUE.equals(s.getCategory().getIsActive()))
                .toList();
    }

    default boolean existsByCategory_CategoryId(Long categoryId) {
        if (categoryId == null) return false;
        return findAll().stream()
                .anyMatch(s -> s.getCategory() != null && Objects.equals(categoryId, s.getCategory().getCategoryId()));
    }

    default List<Service> findPublicServices(ServiceStatus status, Long categoryId, ServiceType serviceType) {
        return searchPublicServices(status, categoryId, serviceType, "");
    }

    default boolean matchesServiceTypeFilter(Service s, ServiceType serviceType) {
        if (serviceType == null) return true;
        if (serviceType == ServiceType.PARACLINICAL) {
            return s.getServiceType() == ServiceType.PARACLINICAL
                    || s.getServiceType() == ServiceType.XRAY
                    || s.getServiceType() == ServiceType.LAB
                    || Boolean.TRUE.equals(s.getIsParaclinical());
        }
        return s.getServiceType() == serviceType;
    }

    default List<Service> searchPublicServices(
            ServiceStatus status,
            Long categoryId,
            ServiceType serviceType,
            String keyword
    ) {
        boolean active = (status == null || status == ServiceStatus.ACTIVE);
        String kw = keyword == null ? "" : keyword.replace("!!", "!").replace("!%", "%").replace("!_", "_").trim().toLowerCase(Locale.ROOT);
        List<Service> allActive = findByIsActiveOrderByServiceNameAsc(active);
        String targetCode = resolveCategoryCodeById(allActive, categoryId);
        return allActive.stream()
                .filter(s -> {
                    ServiceCategoryDTO cat = s.getCategory();
                    if (cat != null && !Boolean.TRUE.equals(cat.getIsActive())) return false;
                    if (!matchesCategoryFilter(s, categoryId, targetCode)) return false;
                    if (!matchesServiceTypeFilter(s, serviceType)) return false;
                    if (!kw.isEmpty()) {
                        String name = s.getServiceName() != null ? s.getServiceName().toLowerCase(Locale.ROOT) : "";
                        String code = s.getServiceCode() != null ? s.getServiceCode().toLowerCase(Locale.ROOT) : "";
                        return name.contains(kw) || code.contains(kw);
                    }
                    return true;
                })
                .sorted(Comparator
                        .comparingInt((Service s) -> s.getCategory() != null && s.getCategory().getDisplayOrder() != null
                                ? s.getCategory().getDisplayOrder() : 0)
                        .thenComparing(s -> s.getCategory() != null && s.getCategory().getCategoryName() != null
                                ? s.getCategory().getCategoryName() : "", String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Service::getServiceName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    default List<Service> searchAdminServices(String keyword, Long categoryId, ServiceStatus status) {
        return searchAdminServicesWithFilters(keyword, categoryId, status, null, null);
    }

    default Page<Service> searchAdminServices(
            String keyword,
            Long categoryId,
            ServiceStatus status,
            Pageable pageable
    ) {
        List<Service> all = searchAdminServices(keyword, categoryId, status);
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(all);
        }
        int start = (int) pageable.getOffset();
        if (start >= all.size()) {
            return new PageImpl<>(List.of(), pageable, all.size());
        }
        int end = Math.min(start + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(start, end), pageable, all.size());
    }

    default List<Service> searchAdminServicesWithFilters(
            String keyword,
            Long categoryId,
            ServiceStatus status,
            ServiceType serviceType,
            String itemKind
    ) {
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<Service> all = findAllByOrderByServiceNameAsc();
        String targetCode = resolveCategoryCodeById(all, categoryId);
        return all.stream()
                .filter(s -> matchesCategoryFilter(s, categoryId, targetCode))
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> matchesServiceTypeFilter(s, serviceType))
                .filter(s -> {
                    if (itemKind == null || itemKind.isBlank()) return true;
                    if ("PRODUCT".equalsIgnoreCase(itemKind)) return s.getServiceType() == ServiceType.PRODUCT;
                    if ("SERVICE".equalsIgnoreCase(itemKind)) return s.getServiceType() != ServiceType.PRODUCT;
                    return true;
                })
                .filter(s -> {
                    if (kw.isEmpty()) return true;
                    String name = s.getServiceName() != null ? s.getServiceName().toLowerCase(Locale.ROOT) : "";
                    String code = s.getServiceCode() != null ? s.getServiceCode().toLowerCase(Locale.ROOT) : "";
                    return name.contains(kw) || code.contains(kw);
                })
                .toList();
    }
}
