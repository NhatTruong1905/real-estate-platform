package com.ndnt.controlleradvices;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.controlleradvices.exceptions.InvalidUserException;
import com.ndnt.model.dto.response.ResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class InvalidDataExceptionHandler {
    @ExceptionHandler(InvalidUserException.class)
    public ResponseEntity<?> handleInvalidDataException(InvalidUserException ex) {
        ResponseDTO responseDTO = new ResponseDTO();
        responseDTO.setMessage(ex.getMessage());
        responseDTO.setDetail(ex.toString());
        return new ResponseEntity<>(responseDTO, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ApiValidationException.class)
    public ResponseEntity<?> handleApiValidationException(ApiValidationException ex) {
        return ResponseEntity.badRequest().body(ex.getErrorBody());
    }
}
