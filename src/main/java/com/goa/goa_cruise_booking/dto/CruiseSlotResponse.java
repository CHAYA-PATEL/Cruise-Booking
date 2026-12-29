package com.goa.goa_cruise_booking.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record CruiseSlotResponse(
        Long id,
        Long cruiseId,
        String cruiseName,
        String departureLocation,
        LocalDate slotDate,
        LocalTime departureTime,
        Integer totalCapacity,
        Integer bookedSeats,
        Integer availableSeats,
        BigDecimal pricePerPerson
) {
}
