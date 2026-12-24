package me.roton.zerotick.lane.socket;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class StompAuthInterceptor implements ChannelInterceptor {
    private static final String BEARER = "Bearer ";

    private final JwtDecoder jwtDecoder;

    public StompAuthInterceptor(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT, STOMP -> authenticate(accessor);
            case SUBSCRIBE -> checkSubscription(accessor);
            case SEND -> throw new AccessDeniedException("Clients cannot send messages");
            default -> {
            }
        }

        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");

        if (header == null) {
            return;
        }

        if (!header.startsWith(BEARER)) {
            throw new AccessDeniedException("Bearer token expected");
        }

        String token = header.substring(BEARER.length());

        accessor.setUser(new JwtAuthenticationToken(jwtDecoder.decode(token)));
    }

    private static void checkSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();

        if (destination == null) {
            throw new AccessDeniedException("Subscription is not allowed");
        }

        if (destination.startsWith("/topic/") || (destination.startsWith("/user/") && accessor.getUser() != null)) {
            return;
        } else {
            throw new AccessDeniedException("Subscription is not allowed");
        }
    }
}
