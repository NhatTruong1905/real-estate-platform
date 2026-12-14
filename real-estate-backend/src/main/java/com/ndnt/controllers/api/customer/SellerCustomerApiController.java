package com.ndnt.controllers.api.customer;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.model.dto.InteractionDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.customer.InteractionService;
import com.ndnt.services.interfaces.customer.SellerCustomerService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/secure")
@RequiredArgsConstructor
public class SellerCustomerApiController {
    private final SellerCustomerService sellerCustomerService;
    private final InteractionService interactionService;
    private final UserService userService;

    @GetMapping("/seller/customers")
    public ResponseEntity<?> listSellerCustomers(Principal principal,
                                                 @RequestParam(required = false) Integer propertyId,
                                                 @RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int limit) {
        ApiValidationException.checkPageBounds(page, limit);
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(sellerCustomerService.getCustomersOfSeller(
                principal.getName(), propertyId, status, keyword, page, limit));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/seller/customers/{customerId}/activities")
    public ResponseEntity<?> getCustomerActivities(Principal principal,
                                                   @PathVariable Integer customerId,
                                                   @RequestParam(required = false) Integer propertyId) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(sellerCustomerService.getCustomerActivities(principal.getName(), customerId, propertyId));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/seller/customers/completed")
    public ResponseEntity<?> completeCustomerSupport(Principal principal,
                                                     @RequestBody List<InteractionDTO> interactionDTOs) {
        sellerCustomerService.markSupportCompleted(principal.getName(), interactionDTOs);
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/interactions-receiver")
    public ResponseEntity<?> getInteractionsOfReceiver(Principal principal) {
        ResponseDTO responseDTO = new ResponseDTO();
        UserDTO userDTO = this.userService.findByUsername(principal.getName());
        if (userDTO == null) {
            responseDTO.setMessage("Error");
            throw new ApiValidationException(responseDTO, "Error");
        }
        List<InteractionDTO> interactionDTOs = this.interactionService.getInteractionsOfReiver(userDTO.getId());
        responseDTO.setData(interactionDTOs);
        responseDTO.setMessage("Success");
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/interactions/completed")
    public ResponseEntity<?> viewingCompleted(@RequestBody List<InteractionDTO> interactionDTOs, Principal principal) {
        ResponseDTO responseDTO = new ResponseDTO();
        this.sellerCustomerService.markSupportCompleted(principal.getName(), interactionDTOs);
        responseDTO.setMessage("Success");
        return ResponseEntity.ok(responseDTO);
    }
}
