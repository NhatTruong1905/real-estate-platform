package com.ndnt.services.interfaces.customer;

import com.ndnt.model.dto.ViewingAppointmentDTO;
import com.ndnt.model.dto.request.AppointmentRequest;
import java.util.List;

public interface ViewingAppointmentService {
    ViewingAppointmentDTO create(String username, Integer propertyId, AppointmentRequest request);
    List<ViewingAppointmentDTO> list(String username, Integer propertyId, Integer customerId);
    ViewingAppointmentDTO respond(String username, Long id, String decision);
    void completeSupport(String sellerUsername, Integer propertyId, Integer customerId);
}
