package com.ndnt.controllers.api.property;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.FavoritePropertyDTO;
import com.ndnt.model.dto.PropertyDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.property.FavoritePropertyService;
import com.ndnt.services.interfaces.property.PropertyService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/secure")
@RequiredArgsConstructor
public class FavoritePropertyApiController {
    private final PropertyService propertyService;
    private final FavoritePropertyService favoritePropertyService;
    private final UserService userService;

    @GetMapping("/favorite-properties")
    public ResponseEntity<?> getFavoriteProperties(Principal principal) {
        UserDTO currentUser = this.userService.findByUsername(principal.getName());
        if (currentUser == null) throw PropertyProblem.forbidden();
        List<PropertyDTO> propertyDTOS = this.propertyService.getFavoritePropertiesByUser(currentUser.getId());

        ResponseDTO responseDTO = new ResponseDTO();
        if (propertyDTOS.isEmpty()) {
            responseDTO.setMessage("Chưa có tin nào được lưu!");
        } else {
            responseDTO.setMessage("Success");
            responseDTO.setData(propertyDTOS);
        }
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/favorite-properties")
    public ResponseEntity<?> createOrUpdateFavoriteProperty(@RequestBody FavoritePropertyDTO favoritePropertyDTO,
                                                            Principal principal) {
        UserDTO currentUser = this.userService.findByUsername(principal.getName());
        if (currentUser == null) throw PropertyProblem.forbidden();
        favoritePropertyDTO.setUserId(currentUser.getId());
        if (favoritePropertyDTO.getPropertyIds() == null)
            throw PropertyProblem.invalid("propertyIds", "Cần danh sách bài đăng");
        for (Integer propertyId : favoritePropertyDTO.getPropertyIds()) {
            if (propertyId == null)
                throw PropertyProblem.invalid("propertyIds", "Mã bài đăng không hợp lệ");
            this.propertyService.findById(propertyId);
        }
        this.favoritePropertyService.createOrUpdateFavoriteProperty(favoritePropertyDTO);
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage("Success");
        responseDTO.setData(favoritePropertyDTO);
        return ResponseEntity.ok(responseDTO);
    }
}
