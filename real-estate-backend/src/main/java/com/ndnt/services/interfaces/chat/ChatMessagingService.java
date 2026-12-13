package com.ndnt.services.interfaces.chat;

import com.ndnt.model.dto.ChatMessageDTO;

import java.util.Date;
import java.util.List;

public interface ChatMessagingService {
    record ConversationSummary(
            Integer propertyId,
            String propertyTitle,
            Integer partnerId,
            String partnerUsername,
            String partnerFullname,
            String partnerAvatar,
            String lastMessage,
            Date lastMessageAt,
            Integer lastMessageId,
            Integer lastSenderId
    ) {
    }

    void dispatchChatMessage(ChatMessageDTO messageDTO);

    void dispatchAcceptance(ChatMessageDTO messageDTO);

    List<ConversationSummary> listConversations(String username);

    List<ChatMessageDTO> getConversationMessages(String username, Integer propertyId, Integer partnerId);
}
