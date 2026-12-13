package com.ndnt.services.impl.chat;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.ChatMessageDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.entity.InteractionEntity;
import com.ndnt.model.entity.PropertyEntity;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.repositories.InteractionRepository;
import com.ndnt.services.interfaces.chat.ChatMessagingService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ChatMessagingServiceImpl implements ChatMessagingService {
    private final SimpMessagingTemplate messagingTemplate;
    private final InteractionRepository interactionRepository;
    private final UserService userService;

    @Override
    public void dispatchChatMessage(ChatMessageDTO messageDTO) {
        if (messageDTO.getPropertyId() != null) {
            messagingTemplate.convertAndSend("/topic/chat/" + messageDTO.getPropertyId(), messageDTO);
        }
        if (messageDTO.getReceiverId() != null) {
            messagingTemplate.convertAndSend("/topic/user/" + messageDTO.getReceiverId(), messageDTO);
            messagingTemplate.convertAndSendToUser(
                    String.valueOf(messageDTO.getReceiverId()),
                    "/queue/messages",
                    messageDTO
            );
        }
    }

    @Override
    public void dispatchAcceptance(ChatMessageDTO messageDTO) {
        if (messageDTO.getPropertyId() != null) {
            messagingTemplate.convertAndSend("/topic/chat/" + messageDTO.getPropertyId(), messageDTO);
        }
        if (messageDTO.getReceiverId() != null) {
            messagingTemplate.convertAndSend("/topic/user/" + messageDTO.getReceiverId(), messageDTO);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationSummary> listConversations(String username) {
        UserDTO currentUser = requireUser(username);
        List<InteractionEntity> rows = interactionRepository.findDetailedChatMessagesByUser(currentUser.getId());

        Map<String, ConversationSummary> conversations = new LinkedHashMap<>();
        for (InteractionEntity row : rows) {
            PropertyEntity prop = row.getProperty();
            UserEntity partner = Objects.equals(row.getSender().getId(), currentUser.getId())
                    ? row.getReceiver() : row.getSender();
            if (prop == null || partner == null) {
                continue;
            }
            String key = prop.getId() + ":" + partner.getId();
            conversations.computeIfAbsent(key, k -> new ConversationSummary(
                    prop.getId(),
                    prop.getTitle(),
                    partner.getId(),
                    partner.getUsername(),
                    partner.getFullname() != null && !partner.getFullname().isBlank()
                            ? partner.getFullname() : partner.getUsername(),
                    partner.getAvatar(),
                    row.getMessage(),
                    row.getCreatedDate(),
                    row.getId(),
                    row.getSender().getId()
            ));
        }
        return List.copyOf(conversations.values());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageDTO> getConversationMessages(String username, Integer propertyId, Integer partnerId) {
        UserDTO currentUser = requireUser(username);
        return interactionRepository.findConversationMessages(propertyId, currentUser.getId(), partnerId)
                .stream()
                .map(row -> {
                    ChatMessageDTO dto = new ChatMessageDTO();
                    dto.setId(row.getId());
                    dto.setCreatedDate(row.getCreatedDate());
                    dto.setPropertyId(row.getProperty().getId());
                    dto.setSenderId(row.getSender().getId());
                    dto.setSenderName(row.getSender().getFullname() != null && !row.getSender().getFullname().isBlank()
                            ? row.getSender().getFullname() : row.getSender().getUsername());
                    dto.setReceiverId(row.getReceiver().getId());
                    dto.setMessage(row.getMessage());
                    if (row.getCreatedDate() != null) {
                        dto.setTimestamp(row.getCreatedDate().toInstant().toString());
                    }
                    return dto;
                })
                .toList();
    }

    private UserDTO requireUser(String username) {
        if (username == null || username.isBlank()) {
            throw PropertyProblem.forbidden();
        }
        UserDTO user = userService.findByUsername(username);
        if (user == null || user.getId() == null) {
            throw PropertyProblem.forbidden();
        }
        return user;
    }
}
