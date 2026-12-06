package com.ndnt.controlleradvices;

import com.ndnt.controlleradvices.exceptions.AuthApiException;
import com.ndnt.controlleradvices.exceptions.InvalidOAuthTokenException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class AuthExceptionHandler {
    @ExceptionHandler(InvalidOAuthTokenException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidOAuth(InvalidOAuthTokenException ex) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "FAIL");
        response.put("message", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(AuthApiException.class)
    public ResponseEntity<?> handleAuthApiException(AuthApiException ex) {
        return ResponseEntity.status(ex.getHttpStatus()).body(ex.getResponseBody());
    }
}
