package com.goa.goa_cruise_booking.config;

import com.goa.goa_cruise_booking.entity.Cruise;
import com.goa.goa_cruise_booking.entity.CruiseSlot;
import com.goa.goa_cruise_booking.entity.FAQ;
import com.goa.goa_cruise_booking.repository.CruiseRepository;
import com.goa.goa_cruise_booking.repository.CruiseSlotRepository;
import com.goa.goa_cruise_booking.repository.FaqRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Seeds initial cruises, upcoming slots (including remaining slots for today), and rule-based FAQs.
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final CruiseRepository cruiseRepository;
    private final CruiseSlotRepository cruiseSlotRepository;
    private final FaqRepository faqRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (cruiseRepository.count() == 0) {
            Cruise sunset = cruiseRepository.save(Cruise.builder()
                    .name("Mandovi Sunset Cruise")
                    .description("1-hour evening river cruise on the Mandovi with Goan folk dance and live DJ.")
                    .departureLocation("Santa Monica Jetty, Panaji")
                    .durationMinutes(60)
                    .pricePerPerson(new BigDecimal("600.00"))
                    .active(true)
                    .build());

            Cruise dinner = cruiseRepository.save(Cruise.builder()
                    .name("Goa Dinner & Live Music Cruise")
                    .description("2-hour dinner cruise with buffet, live music, and panoramic Panaji views.")
                    .departureLocation("Captain of Ports Jetty, Panaji")
                    .durationMinutes(120)
                    .pricePerPerson(new BigDecimal("1500.00"))
                    .active(true)
                    .build());

            Cruise dolphin = cruiseRepository.save(Cruise.builder()
                    .name("Dolphin & Aguada Sightseeing")
                    .description("Morning coastal boat trip with dolphin spotting and Fort Aguada views.")
                    .departureLocation("Sinquerim Jetty, Candolim")
                    .durationMinutes(90)
                    .pricePerPerson(new BigDecimal("800.00"))
                    .active(true)
                    .build());

            LocalDate today = LocalDate.now();
            for (int day = 1; day < 7; day++) {
                LocalDate date = today.plusDays(day);
                cruiseSlotRepository.saveAll(List.of(
                        CruiseSlot.builder().cruise(dolphin).slotDate(date).departureTime(LocalTime.of(9, 30)).totalCapacity(40).build(),
                        CruiseSlot.builder().cruise(sunset).slotDate(date).departureTime(LocalTime.of(17, 30)).totalCapacity(80).build(),
                        CruiseSlot.builder().cruise(sunset).slotDate(date).departureTime(LocalTime.of(18, 45)).totalCapacity(80).build(),
                        CruiseSlot.builder().cruise(dinner).slotDate(date).departureTime(LocalTime.of(20, 30)).totalCapacity(100).build()
                ));
            }
        }

        ensureRemainingSlotsForToday();

        if (faqRepository.count() == 0) {
            faqRepository.saveAll(List.of(
                    FAQ.builder()
                            .question("What is the ticket price?")
                            .keywords("ticket cost,price of ticket,how much,ticket price,price,cost,rate,charges,fare")
                            .answer("Ticket prices start from INR 600 for the Mandovi Sunset Cruise, INR 800 for Dolphin Sightseeing, and INR 1,500 for the Dinner & Live Music Cruise. Reply *3* to check available slots or *4* to book!")
                            .active(true)
                            .build(),
                    FAQ.builder()
                            .question("What are the cruise timings?")
                            .keywords("timing,timings,schedule,time,when,departure")
                            .answer("Daily cruise timings:\n- Dolphin Sightseeing: 09:30 AM\n- Mandovi Sunset Cruise: 05:30 PM & 06:45 PM\n- Dinner & Live Music Cruise: 08:30 PM\nPlease arrive 30 minutes before departure.")
                            .active(true)
                            .build(),
                    FAQ.builder()
                            .question("Where is the boarding point / jetty?")
                            .keywords("location,jetty,boarding,address,where,pier,reach")
                            .answer("Sunset & Dinner Cruises depart from Santa Monica / Captain of Ports Jetty in Panaji. Dolphin Sightseeing departs from Sinquerim Jetty, Candolim.")
                            .active(true)
                            .build(),
                    FAQ.builder()
                            .question("How does booking work?")
                            .keywords("booking,book,ticket,confirm,confirmation,refund,cancel")
                            .answer("Reply *4* to book your cruise directly and receive an instant confirmed WhatsApp ticket!")
                            .active(true)
                            .build()
            ));
        }
    }

    private void ensureRemainingSlotsForToday() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        for (Cruise cruise : cruiseRepository.findByActiveTrueOrderByIdAsc()) {
            boolean hasRemainingToday = cruiseSlotRepository
                    .findAvailableSlotsByCruiseAndDate(cruise.getId(), today).stream()
                    .anyMatch(s -> s.getDepartureTime().isAfter(now));

            if (!hasRemainingToday && now.isBefore(LocalTime.of(23, 25))) {
                LocalTime firstSlot = now.plusMinutes(30).withSecond(0).withNano(0);
                if (firstSlot.isAfter(now)) {
                    cruiseSlotRepository.save(CruiseSlot.builder()
                            .cruise(cruise)
                            .slotDate(today)
                            .departureTime(firstSlot)
                            .totalCapacity(60)
                            .build());
                }
                if (now.isBefore(LocalTime.of(22, 45))) {
                    LocalTime secondSlot = now.plusMinutes(70).withSecond(0).withNano(0);
                    if (secondSlot.isAfter(firstSlot)) {
                        cruiseSlotRepository.save(CruiseSlot.builder()
                                .cruise(cruise)
                                .slotDate(today)
                                .departureTime(secondSlot)
                                .totalCapacity(60)
                                .build());
                    }
                }
            }
        }
    }
}
