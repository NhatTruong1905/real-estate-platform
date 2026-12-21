package com.ndnt.services.impl.catalog;

import com.ndnt.controlleradvices.exceptions.LocationCatalogProblem;
import com.ndnt.model.dto.LocationOptionDTO;
import com.ndnt.repositories.DistrictRepository;
import com.ndnt.repositories.WardRepository;
import com.ndnt.services.interfaces.catalog.LocationCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LocationCatalogServiceImpl implements LocationCatalogService {
    private final DistrictRepository districts;
    private final WardRepository wards;

    @Override
    public List<LocationOptionDTO> districts() {
        return districts.findAll(Sort.by("name", "id")).stream()
                .map(d -> new LocationOptionDTO(d.getId(), d.getName())).toList();
    }

    @Override
    public List<LocationOptionDTO> wards(Integer districtId) {
        if (districtId == null || districtId < 1)
            throw new LocationCatalogProblem(422, "INVALID_DISTRICT", "Mã quận/huyện phải là số nguyên dương.");
        if (!districts.existsById(districtId))
            throw new LocationCatalogProblem(404, "DISTRICT_NOT_FOUND", "Quận/huyện không còn tồn tại. Vui lòng chọn lại.");
        return wards.findByDistrictIdOrderByNameAscIdAsc(districtId).stream()
                .map(w -> new LocationOptionDTO(w.getId(), w.getName())).toList();
    }
}
