package com.ndnt.controllers.api.customer;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.model.dto.InteractionDTO;
import com.ndnt.model.dto.InteractionTypeDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.customer.InteractionService;
import com.ndnt.services.interfaces.customer.InteractionTypeService;
import com.ndnt.services.interfaces.customer.PropertyInquiryService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PropertyInquiryApiController {
    private final PropertyInquiryService propertyInquiryService;
    private final InteractionService interactionService;
    private final InteractionTypeService interactionTypeService;
    private final UserService userService;

    @PostMapping("/secure/properties/{propertyId}/inquiries")
    public ResponseEntity<?> submitInquiry(@PathVariable Integer propertyId,
                                           @RequestBody(required = false) PropertyInquiryService.InquiryRequest request,
                                           Principal principal) {
        InteractionDTO created = propertyInquiryService.submitInquiry(principal.getName(), propertyId, request);
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(created);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/interaction-types")
    public ResponseEntity<?> listInteractionTypes() {
        List<InteractionTypeDTO> interactionTypeDTOS = this.interactionTypeService.getInteractionTypes();
        ResponseDTO responseDTO = new ResponseDTO();
        if (interactionTypeDTOS.isEmpty()) {
            responseDTO.setMessage("Danh sách rỗng");
        } else {
            responseDTO.setMessage("Success");
            responseDTO.setData(interactionTypeDTOS);
        }
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/secure/interactions")
    public ResponseEntity<?> addInteraction(@RequestBody InteractionDTO interactionDTO) {
        this.interactionService.createOrUpdateInteraction(interactionDTO);
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        return ResponseEntity.ok(responseDTO);
    }

    @GetMapping("/secure/interactions/property/{propertyId}")
    public ResponseEntity<?> getInteractionOfSender(@PathVariable Integer propertyId, Principal principal) {
        ResponseDTO responseDTO = new ResponseDTO();
        UserDTO userDTO = this.userService.findByUsername(principal.getName());
        if (userDTO == null) {
            responseDTO.setMessage("Error");
            throw new ApiValidationException(responseDTO, "Error");
        }
        List<InteractionDTO> interactionDTO = this.interactionService.getInteractionOfSender(propertyId, userDTO.getId());
        responseDTO.setMessage("Success");
        responseDTO.setData(interactionDTO);
        return ResponseEntity.ok(responseDTO);
    }
}
