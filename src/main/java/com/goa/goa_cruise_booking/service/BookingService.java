package com.goa.goa_cruise_booking.service;

import com.goa.goa_cruise_booking.config.BadRequestException;
import com.goa.goa_cruise_booking.config.ResourceNotFoundException;
import com.goa.goa_cruise_booking.dto.BookingResponse;
import com.goa.goa_cruise_booking.dto.ConfirmBookingRequest;
import com.goa.goa_cruise_booking.dto.CreateBookingRequest;
import com.goa.goa_cruise_booking.entity.*;
import com.goa.goa_cruise_booking.repository.BookingRepository;
import com.goa.goa_cruise_booking.repository.CruiseSlotRepository;
import com.goa.goa_cruise_booking.repository.CustomerRepository;
import com.goa.goa_cruise_booking.whatsapp.WhatsAppCloudClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final BookingRepository bookingRepository;
    private final CruiseSlotRepository cruiseSlotRepository;
    private final CustomerRepository customerRepository;
    private final WhatsAppCloudClient whatsAppCloudClient;

    @Transactional
    public BookingResponse createBooking(CreateBookingRequest request) {
        return createBooking(request, true);
    }

    @Transactional
    public BookingResponse createBooking(CreateBookingRequest request, boolean notifyWhatsApp) {
        CruiseSlot slot = cruiseSlotRepository.findByIdWithLock(request.slotId())
                .orElseThrow(() -> new ResourceNotFoundException("Cruise slot not found: " + request.slotId()));

        if (!slot.isActive() || !slot.getCruise().isActive()) {
            throw new BadRequestException("Selected cruise slot is not active");
        }
        int requestedSeats = request.passengerCount();
        if (slot.getAvailableSeats() < requestedSeats) {
            throw new BadRequestException("Only " + slot.getAvailableSeats() + " seats available for this slot");
        }

        Customer customer = customerRepository.findByPhoneNumber(request.phoneNumber().trim())
                .map(existing -> {
                    if (request.customerName() != null && !request.customerName().isBlank()) {
                        existing.setName(request.customerName().trim());
                    }
                    return existing;
                })
                .orElseGet(() -> customerRepository.save(Customer.builder()
                        .phoneNumber(request.phoneNumber().trim())
                        .name(request.customerName() != null ? request.customerName().trim() : "Guest")
                        .build()));

        slot.setBookedSeats(slot.getBookedSeats() + requestedSeats);
        cruiseSlotRepository.save(slot);

        BigDecimal totalAmount = slot.getCruise().getPricePerPerson()
                .multiply(BigDecimal.valueOf(requestedSeats));

        LocalDateTime now = LocalDateTime.now();

        Booking booking = Booking.builder()
                .bookingReference(generateReference("GCB"))
                .customer(customer)
                .cruiseSlot(slot)
                .passengerCount(requestedSeats)
                .totalAmount(totalAmount)
                // Direct confirmed ticket (payment step commented out for now)
                // .status(BookingStatus.PENDING_PAYMENT)
                .status(BookingStatus.CONFIRMED)
                .confirmedAt(now)
                .build();

        if (request.passengers() != null && !request.passengers().isEmpty()) {
            for (CreateBookingRequest.PassengerRequest p : request.passengers()) {
                booking.addPassenger(Passenger.builder()
                        .fullName(p.fullName().trim())
                        .age(p.age())
                        .gender(p.gender())
                        .build());
            }
        } else {
            String baseName = customer.getName() != null && !customer.getName().isBlank()
                    ? customer.getName() : "Guest";
            for (int i = 1; i <= requestedSeats; i++) {
                booking.addPassenger(Passenger.builder()
                        .fullName(requestedSeats == 1 ? baseName : baseName + " (" + i + ")")
                        .build());
            }
        }

        /* Payment gateway / manual payment verification commented out for direct confirmed bookings
        Payment payment = Payment.builder()
                .booking(booking)
                .amount(totalAmount)
                .method(request.paymentMethod() != null && !request.paymentMethod().isBlank()
                        ? request.paymentMethod().trim() : "MANUAL")
                .transactionReference(request.transactionReference())
                .status(PaymentStatus.PENDING)
                .build();
        booking.setPayment(payment);
        */

        Ticket ticket = Ticket.builder()
                .booking(booking)
                .ticketNumber(generateReference("TKT"))
                .verificationDetails("Booking=" + booking.getBookingReference()
                        + "|Slot=" + slot.getId()
                        + "|Passengers=" + requestedSeats)
                .build();
        booking.setTicket(ticket);

        Booking saved = bookingRepository.save(booking);
        if (notifyWhatsApp) {
            sendWhatsAppConfirmation(saved);
        }
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long id) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listBookings(BookingStatus status) {
        return bookingRepository.findAllByStatusOrderByCreatedAtDesc(status).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public BookingResponse confirmBooking(Long id, ConfirmBookingRequest request, String adminUsername) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new BadRequestException("Cannot confirm a cancelled booking");
        }
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toResponse(booking);
        }

        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setConfirmedAt(now);

        Payment payment = booking.getPayment();
        if (payment == null) {
            payment = Payment.builder()
                    .booking(booking)
                    .amount(booking.getTotalAmount())
                    .method("MANUAL")
                    .build();
            booking.setPayment(payment);
        }
        if (request != null && request.transactionReference() != null && !request.transactionReference().isBlank()) {
            payment.setTransactionReference(request.transactionReference().trim());
        }
        String verifier = (request != null && request.verifiedBy() != null && !request.verifiedBy().isBlank())
                ? request.verifiedBy().trim()
                : adminUsername;
        payment.setStatus(PaymentStatus.VERIFIED);
        payment.setVerifiedBy(verifier);
        payment.setVerifiedAt(now);

        if (booking.getTicket() == null) {
            Ticket ticket = Ticket.builder()
                    .booking(booking)
                    .ticketNumber(generateReference("TKT"))
                    .verificationDetails("Booking=" + booking.getBookingReference()
                            + "|Slot=" + booking.getCruiseSlot().getId()
                            + "|Passengers=" + booking.getPassengerCount())
                    .build();
            booking.setTicket(ticket);
        }

        Booking saved = bookingRepository.save(booking);
        sendWhatsAppConfirmation(saved);
        return toResponse(saved);
    }

    @Transactional
    public BookingResponse cancelBooking(Long id) {
        Booking booking = bookingRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            return toResponse(booking);
        }

        CruiseSlot slot = booking.getCruiseSlot();
        int updatedBooked = Math.max(0, slot.getBookedSeats() - booking.getPassengerCount());
        slot.setBookedSeats(updatedBooked);
        cruiseSlotRepository.save(slot);

        booking.setStatus(BookingStatus.CANCELLED);
        if (booking.getPayment() != null && booking.getPayment().getStatus() == PaymentStatus.PENDING) {
            booking.getPayment().setStatus(PaymentStatus.REJECTED);
        }

        Booking saved = bookingRepository.save(booking);
        whatsAppCloudClient.sendTextMessage(
                saved.getCustomer().getPhoneNumber(),
                "Your Goa Cruise booking *" + saved.getBookingReference() + "* has been cancelled. "
                        + "If you have questions, please contact support."
        );
        return toResponse(saved);
    }

    private void sendWhatsAppConfirmation(Booking booking) {
        CruiseSlot slot = booking.getCruiseSlot();
        Cruise cruise = slot.getCruise();
        String ticketNumber = booking.getTicket() != null ? booking.getTicket().getTicketNumber() : "N/A";

        String message = """
                *Goa Cruise Booking Confirmed!*
                
                Booking Ref: *%s*
                Ticket No: *%s*
                Cruise: %s
                Boarding Point: %s
                Date: %s
                Departure: %s
                Passengers: %d
                Amount Paid: INR %s
                
                Please arrive 30 minutes before departure and show this ticket message at the boarding counter. Have a great cruise!""".formatted(
                booking.getBookingReference(),
                ticketNumber,
                cruise.getName(),
                cruise.getDepartureLocation(),
                slot.getSlotDate().format(DATE_FMT),
                slot.getDepartureTime().format(TIME_FMT),
                booking.getPassengerCount(),
                booking.getTotalAmount().toPlainString()
        );

        whatsAppCloudClient.sendTextMessage(booking.getCustomer().getPhoneNumber(), message);
    }

    private String generateReference(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private BookingResponse toResponse(Booking b) {
        CruiseSlot slot = b.getCruiseSlot();
        Cruise cruise = slot.getCruise();
        Payment payment = b.getPayment();
        Ticket ticket = b.getTicket();

        List<BookingResponse.PassengerSummary> passengers = b.getPassengers().stream()
                .map(p -> new BookingResponse.PassengerSummary(p.getFullName(), p.getAge(), p.getGender()))
                .toList();

        return new BookingResponse(
                b.getId(),
                b.getBookingReference(),
                b.getCustomer().getPhoneNumber(),
                b.getCustomer().getName(),
                slot.getId(),
                cruise.getName(),
                cruise.getDepartureLocation(),
                slot.getSlotDate(),
                slot.getDepartureTime(),
                b.getPassengerCount(),
                b.getTotalAmount(),
                b.getStatus(),
                payment != null ? payment.getStatus() : null,
                payment != null ? payment.getMethod() : null,
                payment != null ? payment.getTransactionReference() : null,
                ticket != null ? ticket.getTicketNumber() : null,
                b.getCreatedAt(),
                b.getConfirmedAt(),
                passengers
        );
    }
}
