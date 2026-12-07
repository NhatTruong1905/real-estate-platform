package com.ndnt.controllers.api.user;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.model.dto.ProfileUpdateDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.user.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/secure")
@RequiredArgsConstructor
public class UserProfileApiController {
    private final UserProfileService userProfileService;

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile(Principal principal) {
        UserDTO user = this.userProfileService.getProfileByUsername(principal.getName());

        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        responseDTO.setData(user);
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping(path = "/update/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> addOrUpdateUser(@Valid @ModelAttribute ProfileUpdateDTO infoDTO,
                                             BindingResult bindingResult,
                                             Principal principal) {
        ApiValidationException.checkFieldMap(bindingResult);

        this.userProfileService.updateProfile(principal.getName(), infoDTO);
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        return ResponseEntity.ok(responseDTO);
    }
}
