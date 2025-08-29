package com.ansar.simplechatapp.config; // Use your actual package name

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.concurrent.atomic.AtomicInteger;

@Component
public class WebSocketEventListener {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketEventListener.class);
    private final AtomicInteger connectedUsers = new AtomicInteger(0);

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        int users = connectedUsers.incrementAndGet();
        logger.info("User connected. Total users: {}", users);

        // Broadcast updated user count to all clients
        messagingTemplate.convertAndSend("/topic/user-count", users);
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        int users = connectedUsers.decrementAndGet();
        logger.info("User disconnected. Total users: {}", users);

        // Broadcast updated user count to all clients
        messagingTemplate.convertAndSend("/topic/user-count", users);
    }

    public int getConnectedUserCount() {
        return connectedUsers.get();
    }
}