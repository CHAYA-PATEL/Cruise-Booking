package com.goa.goa_cruise_booking.controller;

import com.goa.goa_cruise_booking.dto.CruiseResponse;
import com.goa.goa_cruise_booking.dto.CruiseSlotResponse;
import com.goa.goa_cruise_booking.service.CruiseService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CruiseController {

    private final CruiseService cruiseService;

    @GetMapping("/cruises")
    public List<CruiseResponse> getCruises() {
        return cruiseService.getActiveCruises();
    }

    @GetMapping("/slots/available")
    public List<CruiseSlotResponse> getAvailableSlots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long cruiseId
    ) {
        return cruiseService.getAvailableSlots(date, cruiseId);
    }
}
