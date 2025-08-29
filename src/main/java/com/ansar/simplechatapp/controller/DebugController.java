package com.ansar.simplechatapp.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/debug")
@RequiredArgsConstructor
@Slf4j
public class DebugController {

    private final SimpUserRegistry userRegistry;
    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/connected-users")
    public Object getConnectedUsers() {
        var users = userRegistry.getUsers().stream()
                .map(user -> {
                    log.info("Connected user: {}", user.getName());
                    user.getSessions().forEach(session -> {
                        log.info("  Session: {}", session.getId());
                        session.getSubscriptions().forEach(sub -> {
                            log.info("    Subscription: {}", sub.getDestination());
                        });
                    });
                    return user.getName();
                })
                .collect(Collectors.toList());

        log.info("Total connected users: {}", users.size());
        return users;
    }

    @GetMapping("/test-message")
    public String sendTestMessage() {
        try {
            // Send a test message to all connected users
            userRegistry.getUsers().forEach(user -> {
                log.info("Sending test message to user: {}", user.getName());
                messagingTemplate.convertAndSendToUser(
                        user.getName(),
                        "/queue/messages",
                        "Test message from server"
                );
            });
            return "Test messages sent";
        } catch (Exception e) {
            log.error("Error sending test message: {}", e.getMessage(), e);
            return "Error: " + e.getMessage();
        }
    }
}