package com.ndnt.controlleradvices.exceptions;

import lombok.Getter;

@Getter
public class LocationCatalogProblem extends RuntimeException {
    private final int status;
    private final String code;

    public LocationCatalogProblem(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
