package com.cvdcms.service;

import com.cvdcms.DTO.MaterialCategoryDTO;
import com.cvdcms.DTO.MaterialCreateDTO;
import com.cvdcms.DTO.MaterialUpdateDTO;
import com.cvdcms.entity.InventoryItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface MaterialService {

    Page<InventoryItem> search(
            String keyword,
            String category,
            Boolean active,
            Pageable pageable
    );

    List<InventoryItem> listActive();

    List<MaterialCategoryDTO> getCategories();

    int renameCategory(String oldCategory, String newCategory);

    InventoryItem getById(Long id);

    InventoryItem create(MaterialCreateDTO dto);

    InventoryItem update(Long id, MaterialUpdateDTO dto);

    InventoryItem deactivate(Long id);

    InventoryItem activate(Long id);
}
