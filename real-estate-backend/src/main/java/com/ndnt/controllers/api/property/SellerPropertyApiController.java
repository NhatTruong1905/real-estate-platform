package com.ndnt.controllers.api.property;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.PropertyDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.catalog.PropertyCategoryService;
import com.ndnt.services.interfaces.catalog.PropertyTypeService;
import com.ndnt.services.interfaces.catalog.WardService;
import com.ndnt.services.interfaces.property.PropertyService;
import com.ndnt.services.interfaces.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/secure")
@RequiredArgsConstructor
public class SellerPropertyApiController {
    private final PropertyService propertyService;
    private final UserService userService;
    private final PropertyTypeService propertyTypes;
    private final PropertyCategoryService propertyCategories;
    private final WardService wards;

    public record Option(Integer id, String name) {
    }

    public record WardOption(Integer id, String name, String districtName) {
    }

    @GetMapping("/property-options")
    public ResponseEntity<?> options(@RequestParam(defaultValue = "true") boolean includeWards) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(Map.of(
                "types", propertyTypes.getPropertyTypes().stream().map(t -> new Option(t.getId(), t.getName())).toList(),
                "categories", propertyCategories.getPropertyCategories().stream().map(c -> new Option(c.getId(), c.getName())).toList(),
                "wards", includeWards ? wards.getWards().stream().map(w -> new WardOption(w.getId(), w.getName(), w.getDistrictName())).toList() : java.util.List.of()));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/properties")
    public ResponseEntity<?> getPropertyOfUser(Principal principal,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer limit) {
        ApiValidationException.checkPageBounds(page, limit);
        UserDTO currentUser = this.userService.findByUsername(principal.getName());
        if (currentUser == null) {
            throw PropertyProblem.forbidden();
        }
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        if (page == null && limit == null) {
            responseDTO.setData(this.propertyService.getPropertyOfUser(currentUser.getId()));
        } else {
            Pageable pageable = PageRequest.of((page == null ? 1 : page) - 1, limit == null ? 6 : limit);
            Page<PropertyDTO> propertyPage = this.propertyService.getPropertyOfUser(currentUser.getId(), pageable);
            responseDTO.setData(Map.of(
                    "content", propertyPage.getContent(),
                    "currentPage", propertyPage.getNumber() + 1,
                    "totalItems", propertyPage.getTotalElements(),
                    "totalPages", propertyPage.getTotalPages()));
        }
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping(path = "/properties", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> updateOrCreateProperty(@Valid @ModelAttribute PropertyDTO propertyDTO,
                                                    BindingResult bindingResult,
                                                    @RequestParam(defaultValue = "false") boolean rejectedDraft,
                                                    Principal principal) {
        ApiValidationException.checkPropertyForm(bindingResult);

        UserDTO currentUser = this.userService.findByUsername(principal.getName());
        if (currentUser == null) {
            throw PropertyProblem.forbidden();
        }
        propertyDTO.setUserId(currentUser.getId());
        ResponseDTO responseDTO = new ResponseDTO();
        propertyDTO = rejectedDraft ? this.propertyService.saveRejectedDraft(propertyDTO)
                : this.propertyService.saveOwnedProperty(propertyDTO);
        responseDTO.setMessage("Success");
        responseDTO.setData(propertyDTO);
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/properties/{id}/resubmit")
    public ResponseEntity<ResponseDTO> resubmit(@PathVariable Integer id) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Đã gửi lại tin để xét duyệt.");
        response.setData(propertyService.resubmitOwnedProperty(id));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/properties/{id}/mine")
    public ResponseEntity<ResponseDTO> getOwnedProperty(@PathVariable Integer id) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(propertyService.findOwnedById(id));
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/properties/{id}")
    public ResponseEntity<?> deleteProperty(@PathVariable Integer id) {
        if (id == null) {
            ResponseDTO errorDto = new ResponseDTO();
            errorDto.setMessage("Error");
            throw new ApiValidationException(errorDto, "Error");
        }
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        this.propertyService.deleteOwnedProperty(id);
        return ResponseEntity.ok(responseDTO);
    }
}
