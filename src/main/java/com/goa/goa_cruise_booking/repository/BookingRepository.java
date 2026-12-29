package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.Booking;
import com.goa.goa_cruise_booking.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            SELECT DISTINCT b FROM Booking b
            JOIN FETCH b.customer
            JOIN FETCH b.cruiseSlot s
            JOIN FETCH s.cruise
            LEFT JOIN FETCH b.passengers
            LEFT JOIN FETCH b.payment
            LEFT JOIN FETCH b.ticket
            WHERE b.id = :id
            """)
    Optional<Booking> findDetailedById(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT b FROM Booking b
            JOIN FETCH b.customer
            JOIN FETCH b.cruiseSlot s
            JOIN FETCH s.cruise
            LEFT JOIN FETCH b.payment
            LEFT JOIN FETCH b.ticket
            WHERE (:status IS NULL OR b.status = :status)
            ORDER BY b.createdAt DESC
            """)
    List<Booking> findAllByStatusOrderByCreatedAtDesc(@Param("status") BookingStatus status);

    Optional<Booking> findByBookingReference(String bookingReference);
}
