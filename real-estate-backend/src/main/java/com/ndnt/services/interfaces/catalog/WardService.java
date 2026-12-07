package com.ndnt.services.interfaces.catalog;

import com.ndnt.model.dto.WardDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface WardService {
    Page<WardDTO> getWards(Pageable pageable);

    List<WardDTO> getWards();

    WardDTO findById(Integer id);

    void createOrUpdateWard(WardDTO wardDTO);

    void deleteWard(Integer id);
}
