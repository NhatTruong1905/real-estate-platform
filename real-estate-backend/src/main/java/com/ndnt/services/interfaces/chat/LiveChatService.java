package com.ndnt.services.interfaces.chat;

import com.ndnt.model.dto.ChatMessageDTO;

public interface LiveChatService {
    record Context(Integer propertyId, String propertyTitle, Integer partnerId, String partnerName, Integer sellerId) {}
    record SendRequest(Integer partnerId, String message) {}
    Context context(String username, Integer propertyId, Integer partnerId);
    ChatMessageDTO send(String username, Integer propertyId, SendRequest request);
}
