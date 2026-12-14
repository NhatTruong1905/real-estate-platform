package com.ndnt.services.impl.customer;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.converter.ViewingAppointmentConverter;
import com.ndnt.model.dto.ViewingAppointmentDTO;
import com.ndnt.model.dto.request.AppointmentRequest;
import com.ndnt.model.entity.*;
import com.ndnt.model.enums.*;
import com.ndnt.repositories.*;
import com.ndnt.services.interfaces.chat.LiveChatService;
import com.ndnt.services.interfaces.customer.ViewingAppointmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ViewingAppointmentServiceImpl implements ViewingAppointmentService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final ViewingAppointmentRepository appointments;
    private final PropertyRepository properties;
    private final UserRepository users;
    private final InteractionRepository interactions;
    private final LiveChatService chat;
    private final ViewingAppointmentConverter converter;

    private UserEntity user(String username) {
        UserEntity actor = users.findByUsernameAndStatus(username, 1);
        if (actor == null) throw PropertyProblem.forbidden();
        return actor;
    }
    private PropertyProblem conflict(String message) { return new PropertyProblem(409, "APPOINTMENT_CONFLICT", message); }
    private String dateText(Instant time) { return DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZONE).format(time) + " (giờ Việt Nam)"; }

    @Override @Transactional
    public ViewingAppointmentDTO create(String username, Integer propertyId, AppointmentRequest request) {
        if (request == null || request.date() == null || request.time() == null)
            throw PropertyProblem.invalid("date", "Vui lòng chọn ngày và giờ hẹn.");
        Instant scheduled = request.date().atTime(request.time()).atZone(ZONE).toInstant();
        if (!scheduled.isAfter(Instant.now())) throw PropertyProblem.invalid("date", "Ngày và giờ hẹn phải ở tương lai.");
        String note = request.note() == null ? "" : request.note().trim();
        if (note.length() > 1000) throw PropertyProblem.invalid("note", "Ghi chú tối đa 1000 ký tự.");
        UserEntity actor = user(username);
        PropertyEntity property = properties.findLockedById(propertyId).orElseThrow(PropertyProblem::missing);
        boolean seller = property.getUser().getId().equals(actor.getId());
        UserEntity customer;
        if (seller) {
            customer = request.customerId() == null ? null : users.findById(request.customerId()).orElse(null);
            if (customer == null) throw PropertyProblem.invalid("customerId", "Vui lòng chọn khách hàng.");
            chat.context(username, propertyId, customer.getId());
        } else {
            if (request.customerId() != null && !request.customerId().equals(actor.getId())) throw PropertyProblem.forbidden();
            if (!StatusProperty.PUBLISHED.getStatus().equals(property.getStatus())) throw PropertyProblem.missing();
            customer = actor;
            chat.context(username, propertyId, property.getUser().getId());
        }
        if (appointments.existsByProperty_IdAndCustomer_IdAndScheduledAtAndStatusIn(propertyId, customer.getId(), scheduled,
                List.of(AppointmentStatus.PENDING, AppointmentStatus.ACCEPTED)))
            throw conflict("Đã có lịch hẹn vào thời điểm này cho khách hàng và tin đăng này.");
        Integer receiverId = seller ? customer.getId() : property.getUser().getId();
        var message = chat.send(username, propertyId, new LiveChatService.SendRequest(receiverId,
                (seller ? "Đề xuất lịch hẹn xem: " : "Khách đặt lịch hẹn xem: ") + dateText(scheduled)));
        ViewingAppointmentEntity row = new ViewingAppointmentEntity();
        row.setProperty(property); row.setSeller(property.getUser()); row.setCustomer(customer);
        row.setMessage(interactions.getReferenceById(message.getId())); row.setScheduledAt(scheduled); row.setNote(note);
        row.setOrigin(seller ? AppointmentOrigin.SELLER : AppointmentOrigin.CUSTOMER);
        row.setStatus(seller ? AppointmentStatus.PENDING : AppointmentStatus.ACCEPTED);
        return converter.toDTO(appointments.saveAndFlush(row));
    }

    @Override
    public List<ViewingAppointmentDTO> list(String username, Integer propertyId, Integer customerId) {
        UserEntity actor = user(username);
        PropertyEntity property = properties.findById(propertyId).orElseThrow(PropertyProblem::missing);
        boolean seller = property.getUser().getId().equals(actor.getId());
        if (seller && customerId == null) throw PropertyProblem.invalid("customerId", "Thiếu khách hàng.");
        if (!seller && customerId != null && !customerId.equals(actor.getId())) throw PropertyProblem.forbidden();
        int target = seller ? customerId : actor.getId();
        chat.context(username, propertyId, seller ? target : property.getUser().getId());
        return appointments.findByProperty_IdAndCustomer_IdOrderByScheduledAtDesc(propertyId, target).stream().map(converter::toDTO).toList();
    }

    @Override @Transactional
    public ViewingAppointmentDTO respond(String username, Long id, String decision) {
        if (!"ACCEPTED".equals(decision) && !"DECLINED".equals(decision))
            throw PropertyProblem.invalid("decision", "Vui lòng chọn chấp nhận hoặc từ chối.");
        UserEntity actor = user(username);
        Integer propertyId = appointments.propertyIdForAppointment(id).orElseThrow(PropertyProblem::missing);
        properties.findLockedById(propertyId).orElseThrow(PropertyProblem::missing);
        ViewingAppointmentEntity row = appointments.findLockedById(id).orElseThrow(PropertyProblem::missing);
        if (!row.getCustomer().getId().equals(actor.getId()) || row.getOrigin() != AppointmentOrigin.SELLER)
            throw PropertyProblem.forbidden();
        AppointmentStatus next = AppointmentStatus.valueOf(decision);
        if (row.getStatus() == next) return converter.toDTO(row); // Retry after an uncertain response is idempotent.
        if (row.getStatus() != AppointmentStatus.PENDING || !row.getScheduledAt().isAfter(Instant.now()))
            throw conflict("Lịch hẹn đã được xử lý hoặc đã hết hạn. Vui lòng tải lại cuộc trò chuyện.");
        row.setStatus(next);
        chat.send(username, row.getProperty().getId(), new LiveChatService.SendRequest(row.getSeller().getId(),
                (next == AppointmentStatus.ACCEPTED ? "Khách đã chấp nhận lịch hẹn xem: " : "Khách đã từ chối lịch hẹn xem: ") + dateText(row.getScheduledAt())));
        return converter.toDTO(row);
    }

    @Override @Transactional
    public void completeSupport(String username, Integer propertyId, Integer customerId) {
        UserEntity actor = user(username);
        PropertyEntity property = properties.findLockedById(propertyId).orElseThrow(PropertyProblem::missing);
        if (!property.getUser().getId().equals(actor.getId())) throw PropertyProblem.forbidden();
        List<ViewingAppointmentEntity> rows = appointments.lockForCustomer(propertyId, customerId);
        if (rows.stream().anyMatch(a -> a.getStatus() == AppointmentStatus.PENDING && a.getScheduledAt().isAfter(Instant.now())))
            throw conflict("Còn lịch hẹn đang chờ khách phản hồi. Hãy xử lý lịch hẹn trước khi hoàn tất hỗ trợ.");
        for (ViewingAppointmentEntity row : rows) {
            if (row.getStatus() == AppointmentStatus.PENDING) row.setStatus(AppointmentStatus.EXPIRED);
            if (row.getStatus() == AppointmentStatus.ACCEPTED) {
                row.setStatus(AppointmentStatus.COMPLETED);
                chat.send(username, propertyId, new LiveChatService.SendRequest(customerId,
                        "Đã hoàn tất hỗ trợ lịch hẹn xem: " + dateText(row.getScheduledAt())));
            }
        }
    }
}
