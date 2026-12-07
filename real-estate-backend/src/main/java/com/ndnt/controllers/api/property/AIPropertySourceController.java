package com.ndnt.controllers.api.property;

import com.ndnt.controlleradvices.exceptions.AuthApiException;
import com.ndnt.services.interfaces.property.AIPropertySourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/internal/ai")
@RequiredArgsConstructor
public class AIPropertySourceController {
    private final AIPropertySourceService propertySource;
    @Value("${property.index.service-token:}")
    private String serviceToken;

    private void authorize(String supplied) {
        if (serviceToken.isBlank() || supplied == null || !MessageDigest.isEqual(
                serviceToken.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8)))
            throw AuthApiException.payload(HttpStatus.UNAUTHORIZED, Map.of("message", "Unauthorized"), "Unauthorized");
    }

    @GetMapping("/properties/{id}")
    public Map<String, Object> get(@RequestHeader(value = "X-AI-Service-Token", required = false) String token,
                                   @PathVariable Integer id) {
        authorize(token);
        return propertySource.findById(id)
                .orElseThrow(() -> AuthApiException.payload(HttpStatus.NOT_FOUND, Map.of("message", "Not found"), "Not found"));
    }

    @GetMapping("/properties")
    public Map<String, Object> page(@RequestHeader(value = "X-AI-Service-Token", required = false) String token,
                                    @RequestParam(defaultValue = "0") Integer after,
                                    @RequestParam(defaultValue = "20") Integer limit) {
        authorize(token);
        if (after < 0 || limit < 1 || limit > 100)
            throw AuthApiException.payload(HttpStatus.BAD_REQUEST, Map.of("message", "Invalid bounds"), "Invalid bounds");
        return Map.of("records", propertySource.page(after, limit));
    }

    @GetMapping("/properties/resolve")
    public Map<String, Object> resolve(@RequestHeader(value = "X-AI-Service-Token", required = false) String token,
                                       @RequestParam List<Integer> ids) {
        authorize(token);
        if (ids.isEmpty() || ids.size() > 100 || ids.stream().anyMatch(id -> id == null || id < 1))
            throw AuthApiException.payload(HttpStatus.BAD_REQUEST, Map.of("message", "Invalid ids"), "Invalid ids");
        return Map.of("records", propertySource.resolve(ids));
    }
}
