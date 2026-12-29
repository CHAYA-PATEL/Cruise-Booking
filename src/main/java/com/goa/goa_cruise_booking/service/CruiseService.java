package com.goa.goa_cruise_booking.service;

import com.goa.goa_cruise_booking.dto.CruiseResponse;
import com.goa.goa_cruise_booking.dto.CruiseSlotResponse;
import com.goa.goa_cruise_booking.entity.Cruise;
import com.goa.goa_cruise_booking.entity.CruiseSlot;
import com.goa.goa_cruise_booking.repository.CruiseRepository;
import com.goa.goa_cruise_booking.repository.CruiseSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CruiseService {

    private final CruiseRepository cruiseRepository;
    private final CruiseSlotRepository cruiseSlotRepository;

    public List<CruiseResponse> getActiveCruises() {
        return cruiseRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(this::toCruiseResponse)
                .toList();
    }

    public List<CruiseSlotResponse> getAvailableSlots(LocalDate date, Long cruiseId) {
        LocalDate today = LocalDate.now();
        LocalTime nowTime = LocalTime.now();

        List<CruiseSlot> slots;
        if (cruiseId != null && date != null) {
            slots = cruiseSlotRepository.findAvailableSlotsByCruiseAndDate(cruiseId, date);
        } else if (date != null) {
            slots = cruiseSlotRepository.findAvailableSlotsByDate(date);
        } else {
            slots = cruiseSlotRepository.findAvailableSlots(today);
        }
        return slots.stream()
                .filter(s -> s.getSlotDate().isAfter(today)
                        || (s.getSlotDate().isEqual(today) && s.getDepartureTime().isAfter(nowTime)))
                .map(this::toSlotResponse)
                .toList();
    }

    private CruiseResponse toCruiseResponse(Cruise c) {
        return new CruiseResponse(
                c.getId(),
                c.getName(),
                c.getDescription(),
                c.getDepartureLocation(),
                c.getDurationMinutes(),
                c.getPricePerPerson()
        );
    }

    public CruiseSlotResponse toSlotResponse(CruiseSlot s) {
        return new CruiseSlotResponse(
                s.getId(),
                s.getCruise().getId(),
                s.getCruise().getName(),
                s.getCruise().getDepartureLocation(),
                s.getSlotDate(),
                s.getDepartureTime(),
                s.getTotalCapacity(),
                s.getBookedSeats(),
                s.getAvailableSeats(),
                s.getCruise().getPricePerPerson()
        );
    }
}
