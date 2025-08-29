package com.ansar.simplechatapp.controller;

import com.ansar.simplechatapp.model.ChatMessage;
import com.ansar.simplechatapp.model.User;
import com.ansar.simplechatapp.service.ChatService;
import com.ansar.simplechatapp.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final SimpMessagingTemplate simpMessagingTemplate;
    private final ChatService chatService;
    private final UserService userService;

    private static final String AUTH_USER_KEY = "AUTHENTICATED_USER";

    @MessageMapping("/test")
    public void testMapping(SimpMessageHeaderAccessor headerAccessor) {
        log.info("=== TEST MAPPING TRIGGERED ===");
        log.info("User from accessor: {}", headerAccessor.getUser());
        log.info("Session attributes: {}", headerAccessor.getSessionAttributes());
        System.out.println("=== TEST MAPPING TRIGGERED ===");
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessage chat,
                            Principal principal,
                            SimpMessageHeaderAccessor headerAccessor) {

        log.info("=== MESSAGE RECEIVED IN CONTROLLER ===");
        System.out.println("=== MESSAGE RECEIVED IN CONTROLLER ===");

        // Get authentication - use a cleaner approach
        Authentication authentication = getAuthenticationFromContext(principal, headerAccessor);

        if (authentication == null) {
            log.error("No authentication found! Cannot process message.");
            return;
        }

        String senderEmail = authentication.getName();
        log.info("Processing message from authenticated user: {}", senderEmail);

        try {
            // Get sender details
            User sender = userService.findByEmail(senderEmail);
            chat.setSenderId(sender.getId());

            if (chat.getReceiverId() == null) {
                log.error("ReceiverId not provided!");
                return;
            }

            // Save message
            ChatMessage savedMessage = chatService.saveMessage(chat);
            log.info("Message saved with ID: {}", savedMessage.getId());

            // Get receiver details
            User receiver = userService.findById(chat.getReceiverId());

            // Use the same identifier that the receiver used to connect
            // This should match what's in the JWT token subject
            String receiverDestination = receiver.getEmail(); // Make sure this matches the JWT subject

            log.info("Receiver details - ID: {}, Email: {}, Username: {}",
                    receiver.getId(), receiver.getEmail(),
                    receiver.getUsername() != null ? receiver.getUsername() : "null");
            log.info("Using destination: {}", receiverDestination);

            String desFinal = "/topic/user." + savedMessage.getReceiverId();
            log.info("Sending message to user destination: "+ desFinal, receiverDestination);

            simpMessagingTemplate.convertAndSend(
                    desFinal,
                    savedMessage
            );
           /* simpMessagingTemplate.convertAndSend(

                    "user/"+receiverDestination+"/queue/messages",
                    savedMessage
            );*/

            log.info("Message sent successfully to {}", receiverDestination);

        } catch (Exception e) {
            log.error("Error processing message: {}", e.getMessage(), e);
        }
    }

    /**
     * Extract authentication from various sources in order of preference
     */
    private Authentication getAuthenticationFromContext(Principal principal, SimpMessageHeaderAccessor headerAccessor) {
        // First try: Principal parameter (this should work after our fix)
        if (principal instanceof Authentication auth) {
            log.debug("Found authentication from Principal parameter");
            return auth;
        }

        // Second try: User from header accessor
        if (headerAccessor.getUser() instanceof Authentication auth) {
            log.debug("Found authentication from header accessor user");
            return auth;
        }

        // Third try: Session attributes
        Object storedAuth = headerAccessor.getSessionAttributes().get(AUTH_USER_KEY);
        if (storedAuth instanceof Authentication auth) {
            log.debug("Found authentication from session attributes");
            return auth;
        }

        log.warn("No authentication found in any source!");
        return null;
    }

    @GetMapping("/conversation/{user1}/{user2}")
    public List<ChatMessage> getConversation(@PathVariable Long user1,
                                             @PathVariable Long user2) {
        return chatService.getMessages(user1, user2);
    }

    @GetMapping("/users")
    public List<?> getAllUsers() {
        return userService.findAll();
    }
}