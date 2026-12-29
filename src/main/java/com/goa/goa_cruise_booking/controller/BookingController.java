package com.goa.goa_cruise_booking.controller;

import com.goa.goa_cruise_booking.dto.BookingResponse;
import com.goa.goa_cruise_booking.dto.CreateBookingRequest;
import com.goa.goa_cruise_booking.service.BookingService;
import com.goa.goa_cruise_booking.service.TicketImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;
    private final TicketImageService ticketImageService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request) {
        return bookingService.createBooking(request);
    }

    @GetMapping("/{id}")
    public BookingResponse getBooking(@PathVariable Long id) {
        return bookingService.getBooking(id);
    }

    @GetMapping(value = "/{id}/ticket.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getTicketImage(@PathVariable Long id) {
        BookingResponse booking = bookingService.getBooking(id);
        byte[] png = ticketImageService.generateTicketPng(booking);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + booking.ticketNumber() + ".png\"")
                .body(png);
    }
}
