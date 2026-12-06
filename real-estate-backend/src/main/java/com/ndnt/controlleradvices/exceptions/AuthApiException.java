package com.ndnt.controlleradvices.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class AuthApiException extends RuntimeException {
    private final HttpStatus httpStatus;
    private final Object responseBody;

    public AuthApiException(HttpStatus httpStatus, Object responseBody, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.responseBody = responseBody;
    }

    public static AuthApiException plainText(HttpStatus status, String message) {
        return new AuthApiException(status, message, message);
    }

    public static AuthApiException payload(HttpStatus status, Object payload, String message) {
        return new AuthApiException(status, payload, message);
    }
}
