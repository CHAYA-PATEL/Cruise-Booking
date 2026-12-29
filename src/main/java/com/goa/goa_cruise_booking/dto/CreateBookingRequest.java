package com.goa.goa_cruise_booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record CreateBookingRequest(
        @NotBlank(message = "Phone number is required")
        String phoneNumber,
        String customerName,
        @NotNull(message = "Slot ID is required")
        Long slotId,
        @NotNull(message = "Passenger count is required")
        @Min(value = 1, message = "At least 1 passenger is required")
        Integer passengerCount,
        @Valid
        List<PassengerRequest> passengers,
        String paymentMethod,
        String transactionReference
) {
    public record PassengerRequest(
            @NotBlank(message = "Passenger full name is required")
            String fullName,
            Integer age,
            String gender
    ) {
    }
}
