package com.ndnt.controllers.api.customer;

import com.ndnt.model.dto.request.AppointmentRequest;
import com.ndnt.services.interfaces.customer.ViewingAppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Map;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/secure")
public class ViewingAppointmentApiController {
    private final ViewingAppointmentService service;
    public record DecisionRequest(String decision) {}
    @PostMapping("/properties/{propertyId}/appointments")
    public Object create(@PathVariable Integer propertyId, @Valid @RequestBody AppointmentRequest request, Principal principal) {
        return Map.of("data", service.create(principal.getName(), propertyId, request));
    }
    @GetMapping("/properties/{propertyId}/appointments")
    public Object list(@PathVariable Integer propertyId, @RequestParam(required = false) Integer customerId, Principal principal) {
        return Map.of("data", service.list(principal.getName(), propertyId, customerId));
    }
    @PostMapping("/appointments/{id}/response")
    public Object respond(@PathVariable Long id, @RequestBody DecisionRequest request, Principal principal) {
        return Map.of("data", service.respond(principal.getName(), id, request.decision()));
    }
}
