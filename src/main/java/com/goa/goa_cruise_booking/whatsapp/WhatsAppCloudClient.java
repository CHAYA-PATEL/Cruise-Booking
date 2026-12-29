package com.goa.goa_cruise_booking.whatsapp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Client for sending outbound text messages via the WhatsApp Business Cloud API.
 * When whatsapp.api.enabled=false (default for local dev/tests), messages are logged instead of sent over HTTP.
 */
@Service
@Slf4j
public class WhatsAppCloudClient {

    private final RestClient restClient;
    private final String phoneNumberId;
    private final String accessToken;
    private final boolean enabled;

    public WhatsAppCloudClient(
            @Value("${whatsapp.api.base-url:https://graph.facebook.com/v21.0}") String baseUrl,
            @Value("${whatsapp.api.phone-number-id:}") String phoneNumberId,
            @Value("${whatsapp.api.access-token:}") String accessToken,
            @Value("${whatsapp.api.enabled:false}") boolean enabled
    ) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
        this.enabled = enabled;
    }

    public void sendTextMessage(String toPhoneNumber, String messageBody) {
        if (toPhoneNumber == null || toPhoneNumber.isBlank() || messageBody == null || messageBody.isBlank()) {
            return;
        }
        if (!enabled) {
            log.info("[WhatsApp Dry-Run] To: {} | Message:\n{}", toPhoneNumber, messageBody);
            return;
        }

        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", toPhoneNumber,
                "type", "text",
                "text", Map.of("preview_url", false, "body", messageBody)
        );

        try {
            restClient.post()
                    .uri("/{phoneNumberId}/messages", phoneNumberId)
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Sent WhatsApp message to {}", toPhoneNumber);
        } catch (Exception ex) {
            log.error("Failed to send WhatsApp message to {}: {}", toPhoneNumber, ex.getMessage(), ex);
        }
    }

    public boolean sendImageMessage(String toPhoneNumber, byte[] imageBytes, String filename, String caption) {
        if (toPhoneNumber == null || toPhoneNumber.isBlank() || imageBytes == null || imageBytes.length == 0) {
            return false;
        }
        if (!enabled) {
            log.info("[WhatsApp Dry-Run] To: {} | Image: {} ({} bytes) | Caption: {}",
                    toPhoneNumber, filename, imageBytes.length, caption);
            return false;
        }

        try {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("messaging_product", "whatsapp");

            HttpHeaders fileHeaders = new HttpHeaders();
            fileHeaders.setContentType(MediaType.IMAGE_PNG);
            ByteArrayResource resource = new ByteArrayResource(imageBytes) {
                @Override
                public String getFilename() {
                    return filename;
                }
            };
            body.add("file", new HttpEntity<>(resource, fileHeaders));

            @SuppressWarnings("unchecked")
            Map<String, Object> uploadRes = restClient.post()
                    .uri("/{phoneNumberId}/media", phoneNumberId)
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (uploadRes == null || uploadRes.get("id") == null) {
                log.error("WhatsApp media upload returned no id");
                return false;
            }
            String mediaId = String.valueOf(uploadRes.get("id"));

            Map<String, Object> imageObj = caption != null && !caption.isBlank()
                    ? Map.of("id", mediaId, "caption", caption)
                    : Map.of("id", mediaId);

            Map<String, Object> payload = Map.of(
                    "messaging_product", "whatsapp",
                    "recipient_type", "individual",
                    "to", toPhoneNumber,
                    "type", "image",
                    "image", imageObj
            );

            restClient.post()
                    .uri("/{phoneNumberId}/messages", phoneNumberId)
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Sent WhatsApp image ticket to {}", toPhoneNumber);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send WhatsApp image to {}: {}", toPhoneNumber, ex.getMessage(), ex);
            return false;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
