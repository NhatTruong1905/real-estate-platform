package com.ndnt.controllers.api.auth;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.controlleradvices.exceptions.AuthApiException;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.UserInfoDTO;
import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.user.UserService;
import com.ndnt.utils.JwtUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthApiController {
    private final UserService userService;
    private final JwtUtils jwtUtils;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody UserDTO userDTO) {
        UserDTO fullUserDTO = this.userService.findByUsername(userDTO.getUsername());
        if (fullUserDTO == null) {
            throw AuthApiException.plainText(HttpStatus.NOT_FOUND,
                    "Tài khoản không tồn tại! Vui lòng đăng ký để thực hiện đăng nhập!");
        }

        if (!this.userService.authenticate(userDTO.getUsername(), userDTO.getPassword())) {
            throw AuthApiException.plainText(HttpStatus.UNAUTHORIZED, "Sai thông tin đăng nhập");
        }

        try {
            String token = this.jwtUtils.generateToken(fullUserDTO);
            return ResponseEntity.ok(Collections.singletonMap("token", token));
        } catch (Exception e) {
            throw AuthApiException.plainText(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi khi tạo token");
        }
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> registerUser(@Valid @RequestBody UserInfoDTO infoDTO, BindingResult bindingResult) {
        ApiValidationException.checkFieldMap(bindingResult);

        try {
            this.userService.createOrUpdateUser(infoDTO);
            ResponseDTO responseDTO = new ResponseDTO();
            responseDTO.setMessage("Register Success");
            return ResponseEntity.ok(responseDTO);
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception e) {
            ResponseDTO errorDto = new ResponseDTO();
            errorDto.setMessage(e.getMessage());
            throw AuthApiException.payload(HttpStatus.INTERNAL_SERVER_ERROR, errorDto, e.getMessage());
        }
    }
}
