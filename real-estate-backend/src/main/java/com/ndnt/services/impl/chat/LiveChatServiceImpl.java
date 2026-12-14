package com.ndnt.services.impl.chat;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.ChatMessageDTO;
import com.ndnt.model.entity.*;
import com.ndnt.model.enums.StatusProperty;
import com.ndnt.repositories.*;
import com.ndnt.services.interfaces.chat.LiveChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class LiveChatServiceImpl implements LiveChatService {
    private final UserRepository users;
    private final PropertyRepository properties;
    private final InteractionRepository interactions;
    private final InteractionTypeRepository types;
    private final SimpMessagingTemplate messaging;

    private UserEntity user(String username) {
        UserEntity user = users.findByUsernameAndStatus(username, 1);
        if (user == null) throw PropertyProblem.forbidden();
        return user;
    }

    private PropertyEntity requirePair(UserEntity current, Integer propertyId, UserEntity partner) {
        if (propertyId == null || partner == null || !Objects.equals(partner.getStatus(), 1) || Objects.equals(current.getId(), partner.getId()))
            throw PropertyProblem.forbidden();
        PropertyEntity property = properties.findById(propertyId).orElseThrow(PropertyProblem::missing);
        Integer owner = property.getUser().getId();
        if (Objects.equals(owner, current.getId())) {
            if (interactions.findByProperty_IdAndSender_Id(propertyId, partner.getId()).isEmpty()) throw PropertyProblem.forbidden();
        } else if (!Objects.equals(owner, partner.getId()) ||
                (!StatusProperty.PUBLISHED.getStatus().equals(property.getStatus()) &&
                 interactions.findByProperty_IdAndSender_Id(propertyId, current.getId()).isEmpty())) {
            throw PropertyProblem.forbidden();
        }
        return property;
    }

    @Override
    public Context context(String username, Integer propertyId, Integer partnerId) {
        UserEntity current = user(username);
        UserEntity partner = partnerId == null ? null : users.findById(partnerId).orElse(null);
        PropertyEntity property = requirePair(current, propertyId, partner);
        return new Context(propertyId, property.getTitle(), partnerId,
                partner.getFullname() == null || partner.getFullname().isBlank() ? partner.getUsername() : partner.getFullname(), property.getUser().getId());
    }

    @Override
    @Transactional
    public ChatMessageDTO send(String username, Integer propertyId, SendRequest request) {
        if (request == null || request.message() == null || request.message().isBlank() || request.message().trim().length() > 4000)
            throw PropertyProblem.invalid("message", "Tin nhắn cần từ 1 đến 4000 ký tự.");
        UserEntity sender = user(username);
        UserEntity receiver = request.partnerId() == null ? null : users.findById(request.partnerId()).orElse(null);
        PropertyEntity property = requirePair(sender, propertyId, receiver);
        InteractionTypeEntity type = types.findFirstByCode("MESSAGE");
        if (type == null) throw new PropertyProblem(503, "CHAT_UNAVAILABLE", "Tin nhắn tạm thời chưa khả dụng.");
        InteractionEntity row = new InteractionEntity();
        row.setProperty(property); row.setSender(sender); row.setReceiver(receiver);
        row.setInteractionType(type); row.setMessage(request.message().trim()); row.setStatus(1);
        interactions.saveAndFlush(row);
        ChatMessageDTO dto = new ChatMessageDTO();
        dto.setId(row.getId()); dto.setPropertyId(propertyId); dto.setSenderId(sender.getId());
        dto.setReceiverId(receiver.getId()); dto.setSenderName(sender.getFullname() == null ? username : sender.getFullname());
        dto.setMessage(row.getMessage()); dto.setCreatedDate(row.getCreatedDate());
        if (row.getCreatedDate() != null) dto.setTimestamp(row.getCreatedDate().toInstant().toString());
        String receiverName = receiver.getUsername();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                try {
                    messaging.convertAndSendToUser(username, "/queue/live-chat", dto);
                    messaging.convertAndSendToUser(receiverName, "/queue/live-chat", dto);
                } catch (RuntimeException failure) {
                    log.warn("Chat message {} persisted; realtime delivery will recover through history", dto.getId());
                }
            }
        });
        return dto;
    }
}
