package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.CruiseSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CruiseSlotRepository extends JpaRepository<CruiseSlot, Long> {

    @Query("""
            SELECT s FROM CruiseSlot s
            JOIN FETCH s.cruise c
            WHERE s.active = true
              AND c.active = true
              AND s.slotDate >= :fromDate
              AND (s.totalCapacity - s.bookedSeats) > 0
            ORDER BY s.slotDate ASC, s.departureTime ASC
            """)
    List<CruiseSlot> findAvailableSlots(@Param("fromDate") LocalDate fromDate);

    @Query("""
            SELECT s FROM CruiseSlot s
            JOIN FETCH s.cruise c
            WHERE s.active = true
              AND c.active = true
              AND s.slotDate = :date
              AND (s.totalCapacity - s.bookedSeats) > 0
            ORDER BY s.departureTime ASC
            """)
    List<CruiseSlot> findAvailableSlotsByDate(@Param("date") LocalDate date);

    @Query("""
            SELECT s FROM CruiseSlot s
            JOIN FETCH s.cruise c
            WHERE s.active = true
              AND c.id = :cruiseId
              AND s.slotDate = :date
              AND (s.totalCapacity - s.bookedSeats) > 0
            ORDER BY s.departureTime ASC
            """)
    List<CruiseSlot> findAvailableSlotsByCruiseAndDate(@Param("cruiseId") Long cruiseId,
                                                       @Param("date") LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM CruiseSlot s JOIN FETCH s.cruise WHERE s.id = :id")
    Optional<CruiseSlot> findByIdWithLock(@Param("id") Long id);
}
