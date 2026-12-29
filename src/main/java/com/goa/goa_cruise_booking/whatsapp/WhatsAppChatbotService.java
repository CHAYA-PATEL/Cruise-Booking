package com.goa.goa_cruise_booking.whatsapp;

import com.goa.goa_cruise_booking.dto.BookingResponse;
import com.goa.goa_cruise_booking.dto.CreateBookingRequest;
import com.goa.goa_cruise_booking.dto.CruiseResponse;
import com.goa.goa_cruise_booking.dto.CruiseSlotResponse;
import com.goa.goa_cruise_booking.entity.ChatState;
import com.goa.goa_cruise_booking.entity.Customer;
import com.goa.goa_cruise_booking.repository.CruiseSlotRepository;
import com.goa.goa_cruise_booking.repository.CustomerRepository;
import com.goa.goa_cruise_booking.service.BookingService;
import com.goa.goa_cruise_booking.service.CruiseService;
import com.goa.goa_cruise_booking.service.FaqService;
import com.goa.goa_cruise_booking.service.TicketImageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class WhatsAppChatbotService {

    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("hh:mm a");

    private final CustomerRepository customerRepository;
    private final CruiseSlotRepository cruiseSlotRepository;
    private final CruiseService cruiseService;
    private final BookingService bookingService;
    private final FaqService faqService;
    private final TicketImageService ticketImageService;
    private final WhatsAppCloudClient whatsAppCloudClient;

    @Value("${app.support.phone:+91-9876543210}")
    private String supportPhone;

    @Value("${app.support.email:support@goacruise.example.com}")
    private String supportEmail;

    @Value("${app.payment.instructions:Please pay via UPI to goacruise@upi and share your booking reference with our team.}")
    private String paymentInstructions;

    @Transactional
    public void processWebhook(WhatsAppWebhookPayload payload) {
        if (payload == null || payload.entry() == null) {
            return;
        }
        for (WhatsAppWebhookPayload.Entry entry : payload.entry()) {
            if (entry.changes() == null) {
                continue;
            }
            for (WhatsAppWebhookPayload.Change change : entry.changes()) {
                WhatsAppWebhookPayload.Value value = change.value();
                if (value == null || value.messages() == null) {
                    continue;
                }
                String profileName = extractProfileName(value.contacts());
                for (WhatsAppWebhookPayload.Message message : value.messages()) {
                    if (!"text".equalsIgnoreCase(message.type()) || message.text() == null) {
                        continue;
                    }
                    String reply = handleIncomingMessage(message.from(), profileName, message.text().body());
                    whatsAppCloudClient.sendTextMessage(message.from(), reply);
                }
            }
        }
    }

    /**
     * Core rule-based conversation handler. Returns the reply text (also testable directly without HTTP).
     */
    @Transactional
    public String handleIncomingMessage(String phoneNumber, String profileName, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        String lower = text.toLowerCase(Locale.ROOT);

        Customer customer = customerRepository.findByPhoneNumber(phoneNumber)
                .orElseGet(() -> customerRepository.save(Customer.builder()
                        .phoneNumber(phoneNumber)
                        .name(profileName != null && !profileName.isBlank() ? profileName : "Guest")
                        .chatState(ChatState.IDLE)
                        .build()));

        if (profileName != null && !profileName.isBlank()
                && (customer.getName() == null || customer.getName().equals("Guest"))) {
            customer.setName(profileName);
        }

        if (isResetCommand(lower)) {
            customer.resetChatFlow();
            customerRepository.save(customer);
            return buildMainMenu();
        }

        return switch (customer.getChatState()) {
            case IDLE -> handleIdleState(customer, text, lower);
            case AWAITING_CRUISE_SELECTION -> handleCruiseSelection(customer, text);
            case AWAITING_DATE_SELECTION -> handleDateSelection(customer, text);
            case AWAITING_SLOT_SELECTION -> handleSlotSelection(customer, text);
            case AWAITING_PASSENGER_COUNT -> handlePassengerCount(customer, text);
            case AWAITING_PASSENGER_NAMES -> handlePassengerNames(customer, text);
            case AWAITING_BOOKING_CONFIRMATION -> {
                customer.resetChatFlow();
                customerRepository.save(customer);
                yield buildMainMenu();
            }
        };
    }

    private String handleIdleState(Customer customer, String text, String lower) {
        if (lower.equals("1") || lower.contains("ticket price")) {
            return formatTicketPrices();
        }
        if (lower.equals("2") || lower.contains("cruise timing")) {
            return faqService.findBestAnswer("timings")
                    .orElse("Cruises run daily between 09:30 AM and 08:30 PM.");
        }
        if (lower.equals("3") || lower.contains("available slot")) {
            return formatUpcomingSlots();
        }
        if (lower.equals("4") || lower.contains("book")) {
            return startBookingFlow(customer);
        }
        if (lower.equals("5") || lower.contains("support") || lower.contains("contact")) {
            return "Goa Cruise Support:\nPhone: " + supportPhone + "\nEmail: " + supportEmail
                    + "\n\nReply *menu* anytime to return to the main menu.";
        }

        Optional<String> faqAnswer = faqService.findBestAnswer(text);
        if (faqAnswer.isPresent()) {
            return faqAnswer.get() + "\n\nReply *4* to book a ticket or *menu* for options.";
        }
        return buildMainMenu();
    }

    private String startBookingFlow(Customer customer) {
        List<CruiseResponse> cruises = cruiseService.getActiveCruises();
        if (cruises.isEmpty()) {
            return "Sorry, no cruises are currently available for booking.";
        }
        customer.resetChatFlow();
        customer.setChatState(ChatState.AWAITING_CRUISE_SELECTION);
        customerRepository.save(customer);

        StringBuilder sb = new StringBuilder("Sure! Please select a cruise by replying with its number:\n\n");
        for (int i = 0; i < cruises.size(); i++) {
            CruiseResponse c = cruises.get(i);
            sb.append(i + 1).append(". *").append(c.name()).append("* - INR ")
                    .append(c.pricePerPerson().toPlainString()).append(" / person\n");
        }
        sb.append("\n(Reply *cancel* anytime to exit)");
        return sb.toString();
    }

    private String handleCruiseSelection(Customer customer, String text) {
        List<CruiseResponse> cruises = cruiseService.getActiveCruises();
        CruiseResponse selected = parseSelection(text, cruises);
        if (selected == null) {
            return "Please reply with a valid cruise number (1 to " + cruises.size() + "), or *cancel* to exit.";
        }
        customer.setPendingCruiseId(selected.id());
        customer.setChatState(ChatState.AWAITING_DATE_SELECTION);
        customerRepository.save(customer);

        return "Selected *" + selected.name() + "*.\nPlease enter your preferred cruise date (for example: *today*, *tomorrow*, *15 January*, or *2026-01-15*).";
    }

    private String handleDateSelection(Customer customer, String text) {
        LocalDate date = parseFlexibleDate(text);
        if (date == null) {
            return "I couldn't understand that date. Please enter a date like *today*, *tomorrow*, *15 January*, or *YYYY-MM-DD*.";
        }
        if (date.isBefore(LocalDate.now())) {
            return "That date is in the past. Please choose today or an upcoming date.";
        }

        List<CruiseSlotResponse> slots = cruiseService.getAvailableSlots(date, customer.getPendingCruiseId());
        if (slots.isEmpty()) {
            return "No available slots on *" + date.format(DISPLAY_DATE) + "* for this cruise. Please try another date or reply *cancel*.";
        }

        customer.setPendingDate(date);
        customer.setChatState(ChatState.AWAITING_SLOT_SELECTION);
        customerRepository.save(customer);

        StringBuilder sb = new StringBuilder("Available slots on *" + date.format(DISPLAY_DATE) + "*:\n\n");
        for (int i = 0; i < slots.size(); i++) {
            CruiseSlotResponse s = slots.get(i);
            sb.append(i + 1).append(". ").append(s.departureTime().format(DISPLAY_TIME))
                    .append(" (").append(s.availableSeats()).append(" seats left)\n");
        }
        sb.append("\nReply with the slot number to continue.");
        return sb.toString();
    }

    private String handleSlotSelection(Customer customer, String text) {
        List<CruiseSlotResponse> slots = cruiseService.getAvailableSlots(
                customer.getPendingDate(), customer.getPendingCruiseId());
        CruiseSlotResponse selected = parseSelection(text, slots);
        if (selected == null) {
            return "Please reply with a valid slot number (1 to " + slots.size() + ").";
        }

        customer.setPendingSlotId(selected.id());
        customer.setChatState(ChatState.AWAITING_PASSENGER_COUNT);
        customerRepository.save(customer);

        return "Slot *" + selected.departureTime().format(DISPLAY_TIME) + "* selected ("
                + selected.availableSeats() + " seats available).\nHow many passengers?";
    }

    private String handlePassengerCount(Customer customer, String text) {
        int count;
        try {
            count = Integer.parseInt(text.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException ex) {
            return "Please enter a valid number of passengers (e.g., *2*).";
        }

        if (count < 1 || count > 20) {
            return "Please enter between 1 and 20 passengers.";
        }

        int available = cruiseSlotRepository.findById(customer.getPendingSlotId())
                .map(s -> s.getAvailableSeats())
                .orElse(0);
        if (count > available) {
            return "Only " + available + " seats are available for this slot. Please enter " + available + " or fewer.";
        }

        customer.setPendingPassengerCount(count);
        customer.setChatState(ChatState.AWAITING_PASSENGER_NAMES);
        customerRepository.save(customer);

        if (count == 1) {
            return "Please enter the passenger's full name:";
        }
        return "Please enter the passenger names separated by commas (e.g., *Rahul Sharma, Priya Sharma*), or enter the lead passenger's name:";
    }

    private String handlePassengerNames(Customer customer, String text) {
        if (text.isBlank()) {
            return "Please enter at least one passenger name.";
        }
        int count = customer.getPendingPassengerCount();
        String[] parts = Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);

        List<CreateBookingRequest.PassengerRequest> passengers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = i < parts.length ? parts[i] : parts[0] + " (Guest " + (i + 1) + ")";
            passengers.add(new CreateBookingRequest.PassengerRequest(name, null, null));
        }

        CreateBookingRequest request = new CreateBookingRequest(
                customer.getPhoneNumber(),
                parts[0],
                customer.getPendingSlotId(),
                count,
                passengers,
                null, // Payment method commented out for direct confirmed bookings
                null
        );

        BookingResponse booking = bookingService.createBooking(request, false);
        customer.resetChatFlow();
        customerRepository.save(customer);

        byte[] ticketPng = ticketImageService.generateTicketPng(booking);
        whatsAppCloudClient.sendImageMessage(
                customer.getPhoneNumber(),
                ticketPng,
                booking.ticketNumber() + ".png",
                "🎟️ Goa Cruise Boarding Pass — " + booking.ticketNumber() + " [CONFIRMED]"
        );

        return """
                🎟️ *GOA CRUISE — BOARDING PASS*
                ━━━━━━━━━━━━━━━━━━━━━━
                *Ticket No:* `%s`
                *Booking Ref:* `%s`
                *Status:* ✅ *[ CONFIRMED ]*
                ━━━━━━━━━━━━━━━━━━━━━━
                🚢 *Cruise:* %s
                📍 *Jetty:* %s
                📅 *Date:* %s
                ⏰ *Departure:* %s
                👥 *Passengers:* %d
                💰 *Total:* INR %s
                ━━━━━━━━━━━━━━━━━━━━━━
                _Arrive 30 mins early & show this stamped pass at the counter._""".formatted(
                booking.ticketNumber(),
                booking.bookingReference(),
                booking.cruiseName(),
                booking.departureLocation(),
                booking.slotDate().format(DISPLAY_DATE),
                booking.departureTime().format(DISPLAY_TIME),
                booking.passengerCount(),
                booking.totalAmount().toPlainString()
        );
    }

    private String formatTicketPrices() {
        List<CruiseResponse> cruises = cruiseService.getActiveCruises();
        if (cruises.isEmpty()) {
            return "No cruises are currently listed.";
        }
        StringBuilder sb = new StringBuilder("*Goa Cruise Ticket Prices:*\n\n");
        for (CruiseResponse c : cruises) {
            sb.append("- *").append(c.name()).append("*: INR ")
                    .append(c.pricePerPerson().toPlainString()).append(" / person (")
                    .append(c.departureLocation()).append(")\n");
        }
        sb.append("\nReply *4* to book a ticket or *menu* for all options.");
        return sb.toString();
    }

    private String formatUpcomingSlots() {
        List<CruiseSlotResponse> slots = cruiseService.getAvailableSlots(null, null);
        if (slots.isEmpty()) {
            return "No upcoming slots have available seats right now.";
        }
        StringBuilder sb = new StringBuilder("*Upcoming Available Cruise Slots:*\n\n");
        slots.stream().limit(8).forEach(s -> sb.append("- ")
                .append(s.slotDate().format(DISPLAY_DATE)).append(" ")
                .append(s.departureTime().format(DISPLAY_TIME)).append(" | ")
                .append(s.cruiseName()).append(" (")
                .append(s.availableSeats()).append(" seats)\n"));
        sb.append("\nReply *4* to book a ticket!");
        return sb.toString();
    }

    private String buildMainMenu() {
        return """
                Hello! Welcome to *Goa Cruise Booking*. How can I help you?
                1. Ticket price
                2. Cruise timings
                3. Available slots
                4. Book a ticket
                5. Contact support""";
    }

    private boolean isResetCommand(String lower) {
        return lower.equals("hi") || lower.equals("hello") || lower.equals("hey")
                || lower.equals("menu") || lower.equals("start") || lower.equals("cancel")
                || lower.equals("reset");
    }

    private <T> T parseSelection(String text, List<T> options) {
        try {
            int idx = Integer.parseInt(text.replaceAll("[^0-9]", "")) - 1;
            if (idx >= 0 && idx < options.size()) {
                return options.get(idx);
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private LocalDate parseFlexibleDate(String input) {
        String trimmed = input.trim().toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now();
        if (trimmed.equals("today")) {
            return today;
        }
        if (trimmed.equals("tomorrow")) {
            return today.plusDays(1);
        }

        List<DateTimeFormatter> fullFormatters = List.of(
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("dd/MM/yyyy"),
                DateTimeFormatter.ofPattern("dd-MM-yyyy"),
                new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.ENGLISH),
                new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMMM yyyy").toFormatter(Locale.ENGLISH)
        );
        for (DateTimeFormatter fmt : fullFormatters) {
            try {
                return LocalDate.parse(input.trim(), fmt);
            } catch (DateTimeParseException ignored) {
            }
        }

        List<DateTimeFormatter> monthDayFormatters = List.of(
                new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM").toFormatter(Locale.ENGLISH),
                new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMMM").toFormatter(Locale.ENGLISH)
        );
        for (DateTimeFormatter fmt : monthDayFormatters) {
            try {
                MonthDay md = MonthDay.parse(input.trim(), fmt);
                LocalDate candidate = md.atYear(today.getYear());
                if (candidate.isBefore(today)) {
                    candidate = candidate.plusYears(1);
                }
                return candidate;
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private String extractProfileName(List<WhatsAppWebhookPayload.Contact> contacts) {
        if (contacts == null || contacts.isEmpty() || contacts.get(0).profile() == null) {
            return null;
        }
        return contacts.get(0).profile().name();
    }
}
