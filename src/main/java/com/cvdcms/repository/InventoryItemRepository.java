package com.cvdcms.repository;

import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.enums.InventoryItemType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    boolean existsByItemCodeIgnoreCase(String itemCode);

    boolean existsByItemCodeIgnoreCaseAndItemIdNot(String itemCode, Long itemId);

    Optional<InventoryItem> findByItemCodeIgnoreCase(String itemCode);

    List<InventoryItem> findByIsActiveTrueOrderByItemNameAsc();

    List<InventoryItem> findByItemTypeOrderByItemNameAsc(InventoryItemType itemType);

    List<InventoryItem> findByItemTypeAndIsActiveTrueOrderByItemNameAsc(InventoryItemType itemType);

    List<InventoryItem> findByItemTypeAndItemNameContainingIgnoreCaseAndIsActiveTrue(InventoryItemType itemType, String keyword);

    @Query("""
        SELECT m
        FROM InventoryItem m
        WHERE (:keyword IS NULL
               OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(m.categoryName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(m.baseUnit) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:category IS NULL OR LOWER(COALESCE(m.categoryName, '')) = LOWER(:category))
          AND (:active IS NULL OR m.isActive = :active)
        """)
    Page<InventoryItem> searchMaterials(
            @Param("keyword") String keyword,
            @Param("category") String category,
            @Param("active") Boolean active,
            Pageable pageable
    );

    @Query("""
        SELECT m
        FROM InventoryItem m
        WHERE m.itemType = com.cvdcms.entity.enums.InventoryItemType.MEDICATION
          AND (:kw IS NULL OR :kw = ''
               OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :kw, '%'))
               OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :kw, '%')))
        ORDER BY m.itemName ASC
        """)
    List<InventoryItem> searchMedicationsByKeyword(@Param("kw") String kw);

    @Query(
            value = """
                SELECT m
                FROM InventoryItem m
                WHERE m.itemType = com.cvdcms.entity.enums.InventoryItemType.MEDICATION
                  AND (:kw IS NULL OR :kw = ''
                       OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :kw, '%'))
                       OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :kw, '%')))
                  AND (:active IS NULL OR m.isActive = :active)
                """,
            countQuery = """
                SELECT COUNT(m)
                FROM InventoryItem m
                WHERE m.itemType = com.cvdcms.entity.enums.InventoryItemType.MEDICATION
                  AND (:kw IS NULL OR :kw = ''
                       OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :kw, '%'))
                       OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :kw, '%')))
                  AND (:active IS NULL OR m.isActive = :active)
                """
    )
    Page<InventoryItem> searchMedicationsPage(
            @Param("kw") String kw,
            @Param("active") Boolean active,
            Pageable pageable
    );

    @Query("""
        SELECT DISTINCT m.categoryName
        FROM InventoryItem m
        WHERE m.categoryName IS NOT NULL
          AND TRIM(m.categoryName) <> ''
        ORDER BY m.categoryName ASC
        """)
    List<String> findAllDistinctCategories();

    @Query("""
        SELECT m.categoryName, COUNT(m), SUM(CASE WHEN m.isActive = TRUE THEN 1 ELSE 0 END)
        FROM InventoryItem m
        WHERE m.categoryName IS NOT NULL AND TRIM(m.categoryName) <> ''
        GROUP BY m.categoryName
        ORDER BY m.categoryName ASC
        """)
    List<Object[]> countMaterialsByCategory();

    long countByCategoryNameIgnoreCase(String categoryName);

    @Query("SELECT COUNT(b) FROM InventoryBatch b WHERE b.item.itemId = :itemId")
    long countBatches(@Param("itemId") Long itemId);

    @Query("SELECT COUNT(m) FROM StockMovement m WHERE m.item.itemId = :itemId")
    long countMovements(@Param("itemId") Long itemId);
}
