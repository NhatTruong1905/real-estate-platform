package com.ndnt.controllers.api.property;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.model.dto.PropertyDTO;
import com.ndnt.model.dto.request.PropertyRequestDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.model.enums.StatusProperty;
import com.ndnt.services.interfaces.property.PropertyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PublicPropertyApiController {
    private final PropertyService propertyService;

    @GetMapping("/properties")
    public ResponseEntity<?> getProperties(@ModelAttribute PropertyRequestDTO propertyRequestDTO,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "6") int limit) {
        Pageable pageable = PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "id"));

        propertyRequestDTO.setStatus(StatusProperty.PUBLISHED.getStatus());
        Page<PropertyDTO> propertyPage = this.propertyService.getProperties(propertyRequestDTO, pageable);

        Map<String, Object> pageData = new HashMap<>();
        pageData.put("content", propertyPage.getContent());
        pageData.put("currentPage", propertyPage.getNumber() + 1);
        pageData.put("totalItems", propertyPage.getTotalElements());
        pageData.put("totalPages", propertyPage.getTotalPages());

        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        responseDTO.setData(pageData);

        return ResponseEntity.ok(responseDTO);
    }

    @GetMapping("/secure/properties/{id}")
    public ResponseEntity<?> getDetailProperty(@PathVariable Integer id) {
        PropertyDTO propertyDTO = this.propertyService.findById(id);

        ResponseDTO responseDTO = new ResponseDTO();
        if (propertyDTO == null) {
            responseDTO.setMessage("Fail");
            throw new ApiValidationException(responseDTO, "Fail");
        }

        responseDTO.setMessage("Success");
        responseDTO.setData(propertyDTO);
        return ResponseEntity.ok(responseDTO);
    }
}
