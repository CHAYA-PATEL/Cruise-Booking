package com.goa.goa_cruise_booking;

import com.goa.goa_cruise_booking.entity.BookingStatus;
import com.goa.goa_cruise_booking.repository.BookingRepository;
import com.goa.goa_cruise_booking.whatsapp.WhatsAppChatbotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WhatsAppChatbotServiceTest {

    @Autowired
    private WhatsAppChatbotService chatbotService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void webhookVerificationWorks() throws Exception {
        mockMvc.perform(get("/api/whatsapp/webhook")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "test-verify-token")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isOk())
                .andExpect(content().string("12345"));

        mockMvc.perform(get("/api/whatsapp/webhook")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "wrong-token")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ruleBasedFaqAndGuidedBookingFlowWork() {
        String phone = "919900112233";

        String menu = chatbotService.handleIncomingMessage(phone, "Amit", "Hello");
        assertThat(menu).contains("Goa Cruise Booking");
        assertThat(menu).contains("4. Book a ticket");

        String faqReply = chatbotService.handleIncomingMessage(phone, "Amit", "how much is the ticket cost?");
        assertThat(faqReply).contains("INR 600");

        String step1 = chatbotService.handleIncomingMessage(phone, "Amit", "4");
        assertThat(step1).contains("Please select a cruise");

        String step2 = chatbotService.handleIncomingMessage(phone, "Amit", "1");
        assertThat(step2).contains("preferred cruise date");

        String step3 = chatbotService.handleIncomingMessage(phone, "Amit", "today");
        assertThat(step3).contains("Available slots");

        String step4 = chatbotService.handleIncomingMessage(phone, "Amit", "1");
        assertThat(step4).contains("How many passengers?");

        String step5 = chatbotService.handleIncomingMessage(phone, "Amit", "2");
        assertThat(step5).contains("passenger names");

        long beforeCount = bookingRepository.count();
        String confirmedTicket = chatbotService.handleIncomingMessage(phone, "Amit", "Amit Kumar, Priya Kumar");
        assertThat(confirmedTicket).contains("GOA CRUISE — BOARDING PASS");
        assertThat(confirmedTicket).contains("*Ticket No:* `TKT-");
        assertThat(confirmedTicket).contains("[ CONFIRMED ]");
        assertThat(bookingRepository.count()).isEqualTo(beforeCount + 1);
        assertThat(bookingRepository.findAllByStatusOrderByCreatedAtDesc(BookingStatus.CONFIRMED))
                .isNotEmpty();
    }
}
