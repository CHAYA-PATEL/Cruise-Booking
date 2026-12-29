package com.goa.goa_cruise_booking.dto;

import java.math.BigDecimal;

public record CruiseResponse(
        Long id,
        String name,
        String description,
        String departureLocation,
        Integer durationMinutes,
        BigDecimal pricePerPerson
) {
}
