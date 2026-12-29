package com.goa.goa_cruise_booking.controller;

import com.goa.goa_cruise_booking.whatsapp.WhatsAppChatbotService;
import com.goa.goa_cruise_booking.whatsapp.WhatsAppWebhookPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/whatsapp/webhook")
@RequiredArgsConstructor
@Slf4j
public class WhatsAppWebhookController {

    private final WhatsAppChatbotService chatbotService;

    @Value("${whatsapp.api.verify-token}")
    private String verifyToken;

    /**
     * Meta WhatsApp Cloud API webhook verification endpoint.
     */
    @GetMapping
    public ResponseEntity<String> verifyWebhook(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge
    ) {
        if ("subscribe".equals(mode) && verifyToken.equals(token)) {
            log.info("WhatsApp webhook verified successfully");
            return ResponseEntity.ok(challenge != null ? challenge : "");
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification failed");
    }

    /**
     * Receives incoming WhatsApp messages from Meta Cloud API.
     */
    @PostMapping
    public ResponseEntity<Void> receiveMessage(@RequestBody WhatsAppWebhookPayload payload) {
        chatbotService.processWebhook(payload);
        return ResponseEntity.ok().build();
    }
}
