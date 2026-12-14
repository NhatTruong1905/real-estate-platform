package com.ndnt.model.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentRequest(@NotNull(message = "Vui lòng chọn ngày hẹn") LocalDate date,
                                 @NotNull(message = "Vui lòng chọn giờ hẹn") LocalTime time,
                                 Integer customerId,
                                 @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự") String note) {}
