package com.ndnt.services.interfaces.catalog;

import com.ndnt.model.dto.LocationOptionDTO;
import java.util.List;

public interface LocationCatalogService {
    List<LocationOptionDTO> districts();
    List<LocationOptionDTO> wards(Integer districtId);
}
