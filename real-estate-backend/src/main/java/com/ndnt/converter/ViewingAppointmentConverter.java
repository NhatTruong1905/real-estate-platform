package com.ndnt.converter;

import com.ndnt.model.dto.ViewingAppointmentDTO;
import com.ndnt.model.entity.ViewingAppointmentEntity;
import com.ndnt.model.enums.AppointmentStatus;
import org.springframework.stereotype.Component;
import java.time.Instant;

@Component
public class ViewingAppointmentConverter {
    public ViewingAppointmentDTO toDTO(ViewingAppointmentEntity row) {
        AppointmentStatus status = row.getStatus() == AppointmentStatus.PENDING && !row.getScheduledAt().isAfter(Instant.now())
                ? AppointmentStatus.EXPIRED : row.getStatus();
        return new ViewingAppointmentDTO(row.getId(), row.getProperty().getId(), row.getSeller().getId(),
                row.getCustomer().getId(), row.getMessage().getId(), row.getScheduledAt(), "Asia/Ho_Chi_Minh",
                row.getOrigin(), status, row.getNote());
    }
}
