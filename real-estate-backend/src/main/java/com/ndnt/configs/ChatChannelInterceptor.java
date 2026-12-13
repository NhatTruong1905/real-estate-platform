package com.ndnt.configs;

import com.ndnt.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;

/** The live-chat queue is private even when legacy mobile topics are still enabled. */
@Component
@RequiredArgsConstructor
public class ChatChannelInterceptor implements ChannelInterceptor {
    private final JwtUtils jwtUtils;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header != null) {
                var claims = jwtUtils.validateTokenAndGetClaims(header.startsWith("Bearer ") ? header.substring(7) : "");
                if (claims == null || claims.getSubject() == null) throw new IllegalArgumentException("Authentication required");
                accessor.setUser(() -> claims.getSubject());
                accessor.getSessionAttributes().put("chatExpires", claims.getExpirationTime().getTime());
            }
        }
        String destination = accessor.getDestination();
        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand()) && destination != null &&
                !destination.matches("/topic/(chat|user)/[0-9]+") &&
                !"/user/queue/messages".equals(destination) && !"/user/queue/live-chat".equals(destination)) {
            throw new IllegalArgumentException("Subscription destination denied");
        }
        if (StompCommand.SEND.equals(accessor.getCommand()) &&
                !"/app/chat".equals(destination) && !"/app/chat/accept".equals(destination)) {
            throw new IllegalArgumentException("Send destination denied");
        }
        if (destination != null && destination.contains("live-chat")) {
            Object expires = accessor.getSessionAttributes().get("chatExpires");
            if (!StompCommand.SUBSCRIBE.equals(accessor.getCommand()) ||
                    !"/user/queue/live-chat".equals(destination) || accessor.getUser() == null ||
                    !(expires instanceof Long) || (Long) expires <= System.currentTimeMillis()) {
                throw new IllegalArgumentException("Private chat destination denied");
            }
        }
        return message;
    }
}
