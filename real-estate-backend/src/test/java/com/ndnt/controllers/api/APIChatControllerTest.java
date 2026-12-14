package com.ndnt.controllers.api;

import com.ndnt.controllers.api.chat.ChatWsController;
import com.ndnt.model.dto.ChatMessageDTO;
import com.ndnt.repositories.InteractionRepository;
import com.ndnt.services.interfaces.chat.ChatMessagingService;
import com.ndnt.services.impl.chat.ChatMessagingServiceImpl;
import com.ndnt.services.interfaces.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class APIChatControllerTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;
    @Mock
    private InteractionRepository interactionRepository;
    @Mock
    private UserService userService;
    @Mock private com.ndnt.repositories.ViewingAppointmentRepository appointments;

    private ChatWsController apiChatController;

    @BeforeEach
    void setUp() {
        ChatMessagingService chatMessagingService = new ChatMessagingServiceImpl(
                messagingTemplate, interactionRepository, userService, appointments, new com.ndnt.converter.ViewingAppointmentConverter());
        apiChatController = new ChatWsController(chatMessagingService);
    }

    @Test
    @DisplayName("processMessage - Gửi tin nhắn qua WebSocket tới topic chat và receiver queue")
    void processMessage_Success() {
        ChatMessageDTO messageDTO = new ChatMessageDTO();
        messageDTO.setPropertyId(1);
        messageDTO.setReceiverId(2);
        messageDTO.setMessage("Xin chào!");

        apiChatController.processMessage(messageDTO);

        verify(messagingTemplate, times(1)).convertAndSend("/topic/chat/1", messageDTO);
        verify(messagingTemplate, times(1)).convertAndSend("/topic/user/2", messageDTO);
        verify(messagingTemplate, times(1)).convertAndSendToUser("2", "/queue/messages", messageDTO);
    }

    @Test
    @DisplayName("processAcceptance - Xử lý chấp nhận chat gửi tới topic chat và user")
    void processAcceptance_Success() {
        ChatMessageDTO messageDTO = new ChatMessageDTO();
        messageDTO.setPropertyId(1);
        messageDTO.setReceiverId(2);

        apiChatController.processAcceptance(messageDTO);

        verify(messagingTemplate, times(1)).convertAndSend("/topic/chat/1", messageDTO);
        verify(messagingTemplate, times(1)).convertAndSend("/topic/user/2", messageDTO);
    }
}
