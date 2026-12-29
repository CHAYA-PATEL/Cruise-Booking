package com.goa.goa_cruise_booking.dto;

public record ConfirmBookingRequest(
        String transactionReference,
        String verifiedBy
) {
}
