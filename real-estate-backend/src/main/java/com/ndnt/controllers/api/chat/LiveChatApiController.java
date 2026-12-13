package com.ndnt.controllers.api.chat;

import com.ndnt.services.interfaces.chat.LiveChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/secure/chat/properties/{propertyId}")
public class LiveChatApiController {
    private final LiveChatService chat;

    @GetMapping("/context")
    public Object context(@PathVariable Integer propertyId, @RequestParam Integer partnerId, Principal principal) {
        return Map.of("data", chat.context(principal.getName(), propertyId, partnerId));
    }

    @PostMapping("/messages")
    public Object send(@PathVariable Integer propertyId, @RequestBody LiveChatService.SendRequest request, Principal principal) {
        return Map.of("data", chat.send(principal.getName(), propertyId, request));
    }
}
