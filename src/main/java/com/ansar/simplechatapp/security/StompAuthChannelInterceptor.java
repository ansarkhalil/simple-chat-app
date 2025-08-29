package com.ansar.simplechatapp.security;

import com.ansar.simplechatapp.service.CustomUserDetailsService;
import com.ansar.simplechatapp.service.JwtService;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final CustomUserDetailsService userService;

    // Session attribute key to store authenticated user
    private static final String AUTH_USER_KEY = "AUTHENTICATED_USER";

    @Override
    public Message<?> preSend(@Nonnull Message<?> message, @Nonnull MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);

        // Log every frame that comes through
        log.info("=== STOMP FRAME INTERCEPTED ===");
        log.info("Command: {}", accessor.getCommand());
        log.info("Destination: {}", accessor.getDestination());
        log.info("Session ID: {}", accessor.getSessionId());
        log.info("User: {}", accessor.getUser());
        log.info("Headers: {}", accessor.toNativeHeaderMap());

        try {
            if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                log.info("=== PROCESSING STOMP CONNECT FRAME ===");
                handleConnectFrame(accessor);
            } else if (needsAuthentication(accessor.getCommand())) {
                log.info("=== PROCESSING STOMP {} FRAME ===", accessor.getCommand());
                handleOtherFrames(accessor);
            }

            // Log final state
            log.info("=== FRAME PROCESSING COMPLETE ===");
            log.info("Final user: {}", accessor.getUser());
            log.info("Session attributes: {}", accessor.getSessionAttributes());

        } catch (Exception ex) {
            log.error("STOMP auth error: {}", ex.getMessage(), ex);
        }

        return message;
    }

    private void handleConnectFrame(StompHeaderAccessor accessor) {
        String token = extractToken(accessor);
        log.info("CONNECT frame token: {}", token != null ? "present (length: " + token.length() + ")" : "null");

        if (token != null) {
            try {
                String username = jwtService.extractUsername(token);
                log.info("Extracted username from JWT: {}", username);

                if (username == null || username.trim().isEmpty()) {
                    log.error("Username is null or empty from JWT token!");
                    return;
                }

                UserDetails userDetails = userService.loadUserByUsername(username);
                log.info("Loaded user details: {}", userDetails.getUsername());

                if (jwtService.isTokenValid(token, userDetails)) {
                    Authentication auth = new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities()
                    );

                    // Store authentication in session attributes for later frames
                    accessor.getSessionAttributes().put(AUTH_USER_KEY, auth);

                    // Set user for this frame and ensure it gets passed to controllers
                    accessor.setUser(auth);
                    accessor.setHeader(SimpMessageHeaderAccessor.USER_HEADER, auth);

                    log.info("✅ STOMP CONNECT SUCCESS for user '{}' with authorities: {}",
                            auth.getName(), auth.getAuthorities());
                    log.info("Authentication stored in session with key: {}", AUTH_USER_KEY);
                } else {
                    log.error("❌ JWT token validation FAILED for username: {}", username);
                    log.error("Token appears to be invalid or expired");
                }
            } catch (Exception e) {
                log.error("❌ ERROR processing JWT token during CONNECT: {}", e.getMessage(), e);
                log.error("This will likely cause the WebSocket connection to be rejected");
            }
        } else {
            log.error("❌ NO JWT TOKEN found in CONNECT frame headers");
            log.error("Available headers: {}", accessor.toNativeHeaderMap());
            log.error("This will likely cause the WebSocket connection to be rejected");
        }
    }

    private void handleOtherFrames(StompHeaderAccessor accessor) {
        log.info("Processing {} frame - current user: {}", accessor.getCommand(), accessor.getUser());

        // Check if user is already set
        if (accessor.getUser() != null) {
            log.info("User already set for {} frame: {}", accessor.getCommand(), accessor.getUser().getName());
            return;
        }

        // Try to get authentication from session attributes
        Object storedAuthObj = accessor.getSessionAttributes().get(AUTH_USER_KEY);
        log.info("Stored auth object from session: {} (type: {})",
                storedAuthObj, storedAuthObj != null ? storedAuthObj.getClass().getSimpleName() : "null");

        if (storedAuthObj instanceof Authentication storedAuth) {
            accessor.setUser(storedAuth);
            log.info("Successfully restored authentication for {} frame: {}", accessor.getCommand(), storedAuth.getName());
        } else {
            log.error("No valid authentication found in session for {} frame!", accessor.getCommand());
            log.error("Available session attributes: {}", accessor.getSessionAttributes().keySet());
        }
    }

    private boolean needsAuthentication(StompCommand command) {
        boolean needs = command == StompCommand.SEND ||
                command == StompCommand.SUBSCRIBE ||
                command == StompCommand.UNSUBSCRIBE;
        log.debug("Command {} needs authentication: {}", command, needs);
        return needs;
    }

    private String extractToken(StompHeaderAccessor accessor) {
        // Try Authorization header first
        List<String> authHeaders = accessor.getNativeHeader("Authorization");
        if (authHeaders == null || authHeaders.isEmpty()) {
            authHeaders = accessor.getNativeHeader("authorization");
        }

        log.debug("Authorization headers: {}", authHeaders);

        String rawHeader = (authHeaders != null && !authHeaders.isEmpty()) ? authHeaders.get(0) : null;
        if (rawHeader == null) {
            log.debug("No Authorization header found, checking all headers: {}", accessor.toNativeHeaderMap());
            return null;
        }

        rawHeader = rawHeader.trim();
        log.debug("Raw authorization header: {}", rawHeader);

        if (rawHeader.toLowerCase().startsWith("bearer ")) {
            String token = rawHeader.substring(7).trim();
            log.debug("Extracted Bearer token (length: {})", token.length());
            return token;
        }

        // If it doesn't start with "Bearer ", assume it's just the token
        log.debug("No Bearer prefix found, treating entire header as token");
        return rawHeader;
    }
}