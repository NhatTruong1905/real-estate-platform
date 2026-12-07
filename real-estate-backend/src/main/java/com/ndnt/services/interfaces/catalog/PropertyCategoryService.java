package com.ndnt.services.interfaces.catalog;

import com.ndnt.model.dto.PropertyCategoryDTO;

import java.util.List;

public interface PropertyCategoryService {
    List<PropertyCategoryDTO> getPropertyCategories();

    PropertyCategoryDTO findById(int id);

    void createOrUpdatePropertyCategory(PropertyCategoryDTO propertyCategoryDTO);

    void deletePropertyCategory(int id);
}
