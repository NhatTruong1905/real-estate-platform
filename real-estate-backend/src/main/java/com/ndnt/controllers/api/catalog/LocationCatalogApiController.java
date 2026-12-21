package com.ndnt.controllers.api.catalog;

import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.catalog.LocationCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/secure/locations")
@RequiredArgsConstructor
public class LocationCatalogApiController {
    private final LocationCatalogService locations;

    @GetMapping("/districts")
    public ResponseDTO districts() {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(locations.districts());
        return response;
    }

    @GetMapping("/districts/{districtId}/wards")
    public ResponseDTO wards(@PathVariable Integer districtId) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(locations.wards(districtId));
        return response;
    }
}
