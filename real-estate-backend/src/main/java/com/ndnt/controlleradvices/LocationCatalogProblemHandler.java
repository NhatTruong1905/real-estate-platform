package com.ndnt.controlleradvices;

import com.ndnt.controlleradvices.exceptions.LocationCatalogProblem;
import com.ndnt.controllers.api.catalog.LocationCatalogApiController;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = LocationCatalogApiController.class)
@org.springframework.core.annotation.Order(-10)
public class LocationCatalogProblemHandler {
    @ExceptionHandler(LocationCatalogProblem.class)
    public ResponseEntity<ProblemDetail> handle(LocationCatalogProblem error) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                org.springframework.http.HttpStatusCode.valueOf(error.getStatus()), error.getMessage());
        problem.setProperty("code", error.getCode());
        return ResponseEntity.status(error.getStatus()).body(problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> invalidId(MethodArgumentTypeMismatchException error) {
        return handle(new LocationCatalogProblem(422, "INVALID_DISTRICT", "Mã quận/huyện phải là số nguyên dương."));
    }
}
