package com.ndnt.controllers.api.chat;

import com.ndnt.model.dto.ChatMessageDTO;
import com.ndnt.services.interfaces.chat.ChatMessagingService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class ChatWsController {
    private final ChatMessagingService chatMessagingService;

    @MessageMapping("/chat")
    public void processMessage(@Payload ChatMessageDTO messageDTO) {
        chatMessagingService.dispatchChatMessage(messageDTO);
    }

    @MessageMapping("/chat/accept")
    public void processAcceptance(@Payload ChatMessageDTO messageDTO) {
        chatMessagingService.dispatchAcceptance(messageDTO);
    }
}
