package com.ansar.simplechatapp.controller;

import com.ansar.simplechatapp.model.ChatMessage;
import com.ansar.simplechatapp.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
public class ChatController {

    private final SimpMessagingTemplate simpMessagingTemplate;
    private final ChatService chatService;

    @MessageMapping("/ping")
    @SendTo("/topic/pong")
    public String ping(String msg) {
        System.out.println("Ping received: " + msg);
        return "PONG: " + msg;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload ChatMessage chat, Principal principal) {
        System.out.println("Received message: " + chat);
        ChatMessage chatMessage = chatService.saveMessage(chat);
        // Optionally validate principal vs senderId
        simpMessagingTemplate.convertAndSend(
                "/topic/user." + chatMessage.getReceiverId(),
                chatMessage
        );
    }

    /*@MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload ChatMessage message) {
        System.out.println("Received message: " + message);

        // Save to DB
        ChatMessage chatMessage = chatService.saveMessage(message);

        // Send message to the receiver
        simpMessagingTemplate.convertAndSendToUser(
                String.valueOf(message.getReceiverId()),
                "/topic/messages",
                chatMessage
        );
    }*/

    @GetMapping("/conversation/{senderId}/{receiverId}")
    public Iterable<ChatMessage> getMessages(@PathVariable Long senderId, @PathVariable Long receiverId) {
        return chatService.getMessages(senderId, receiverId);
    }
}
