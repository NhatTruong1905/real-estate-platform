package com.ndnt.model.dto;

import com.ndnt.model.enums.AppointmentOrigin;
import com.ndnt.model.enums.AppointmentStatus;
import java.time.Instant;

public record ViewingAppointmentDTO(Long id, Integer propertyId, Integer sellerId, Integer customerId,
                                    Integer messageId, Instant scheduledAt, String timeZone,
                                    AppointmentOrigin origin, AppointmentStatus status, String note) {}
