package com.goa.goa_cruise_booking;

import com.goa.goa_cruise_booking.dto.BookingResponse;
import com.goa.goa_cruise_booking.dto.CruiseSlotResponse;
import com.goa.goa_cruise_booking.entity.BookingStatus;
import com.goa.goa_cruise_booking.entity.PaymentStatus;
import com.goa.goa_cruise_booking.service.CruiseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BookingAndAdminFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CruiseService cruiseService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullBookingAndAdminConfirmFlow() throws Exception {
        mockMvc.perform(get("/api/cruises"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        List<CruiseSlotResponse> slots = cruiseService.getAvailableSlots(null, null);
        assertThat(slots).isNotEmpty();
        CruiseSlotResponse slot = slots.get(0);

        String bookingJson = """
                {
                  "phoneNumber": "919876543210",
                  "customerName": "Rohan Naik",
                  "slotId": %d,
                  "passengerCount": 2,
                  "passengers": [
                    {"fullName": "Rohan Naik", "age": 30, "gender": "M"},
                    {"fullName": "Sneha Naik", "age": 28, "gender": "F"}
                  ],
                  "paymentMethod": "MANUAL_UPI"
                }
                """.formatted(slot.id());

        MvcResult createResult = mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.ticketNumber").isNotEmpty())
                .andExpect(jsonPath("$.passengerCount").value(2))
                .andReturn();

        BookingResponse created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), BookingResponse.class);

        mockMvc.perform(get("/api/bookings/" + created.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReference").value(created.bookingReference()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.ticketNumber").value(created.ticketNumber()));

        mockMvc.perform(get("/api/bookings/" + created.id() + "/ticket.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // Admin endpoint still requires authentication
        mockMvc.perform(put("/api/admin/bookings/" + created.id() + "/confirm"))
                .andExpect(status().isUnauthorized());

        // Admin confirm on an already confirmed booking returns it idempotently
        mockMvc.perform(put("/api/admin/bookings/" + created.id() + "/confirm")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(BookingStatus.CONFIRMED.name()))
                .andExpect(jsonPath("$.ticketNumber").value(created.ticketNumber()));
    }
}
