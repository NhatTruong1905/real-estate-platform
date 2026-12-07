package com.ndnt.controllers.api.chat;

import com.ndnt.model.dto.response.ResponseDTO;
import com.ndnt.services.interfaces.chat.ChatMessagingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/secure/chat")
@RequiredArgsConstructor
public class ChatHistoryApiController {
    private final ChatMessagingService chatMessagingService;

    @GetMapping("/conversations")
    public ResponseEntity<?> listConversations(Principal principal) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(chatMessagingService.listConversations(principal.getName()));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/properties/{propertyId}/messages")
    public ResponseEntity<?> listMessages(@PathVariable Integer propertyId,
                                          @RequestParam Integer partnerId,
                                          Principal principal) {
        ResponseDTO response = new ResponseDTO();
        response.setMessage("Success");
        response.setData(chatMessagingService.getConversationMessages(principal.getName(), propertyId, partnerId));
        return ResponseEntity.ok(response);
    }
}
