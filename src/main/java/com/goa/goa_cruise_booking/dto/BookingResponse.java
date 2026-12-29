package com.goa.goa_cruise_booking.dto;

import com.goa.goa_cruise_booking.entity.BookingStatus;
import com.goa.goa_cruise_booking.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record BookingResponse(
        Long id,
        String bookingReference,
        String customerPhone,
        String customerName,
        Long slotId,
        String cruiseName,
        String departureLocation,
        LocalDate slotDate,
        LocalTime departureTime,
        Integer passengerCount,
        BigDecimal totalAmount,
        BookingStatus status,
        PaymentStatus paymentStatus,
        String paymentMethod,
        String transactionReference,
        String ticketNumber,
        LocalDateTime createdAt,
        LocalDateTime confirmedAt,
        List<PassengerSummary> passengers
) {
    public record PassengerSummary(String fullName, Integer age, String gender) {
    }
}
