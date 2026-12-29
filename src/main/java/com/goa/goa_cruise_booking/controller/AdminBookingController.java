package com.goa.goa_cruise_booking.controller;

import com.goa.goa_cruise_booking.dto.BookingResponse;
import com.goa.goa_cruise_booking.dto.ConfirmBookingRequest;
import com.goa.goa_cruise_booking.entity.BookingStatus;
import com.goa.goa_cruise_booking.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
public class AdminBookingController {

    private final BookingService bookingService;

    @GetMapping
    public List<BookingResponse> listBookings(@RequestParam(required = false) BookingStatus status) {
        return bookingService.listBookings(status);
    }

    @PutMapping("/{id}/confirm")
    public BookingResponse confirmBooking(
            @PathVariable Long id,
            @RequestBody(required = false) ConfirmBookingRequest request,
            Authentication authentication
    ) {
        String adminUser = authentication != null ? authentication.getName() : "admin";
        return bookingService.confirmBooking(id, request, adminUser);
    }

    @PutMapping("/{id}/cancel")
    public BookingResponse cancelBooking(@PathVariable Long id) {
        return bookingService.cancelBooking(id);
    }
}
