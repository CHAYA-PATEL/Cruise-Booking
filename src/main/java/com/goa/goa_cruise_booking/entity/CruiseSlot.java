package com.goa.goa_cruise_booking.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "cruise_slots")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CruiseSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cruise_id", nullable = false)
    private Cruise cruise;

    @Column(nullable = false)
    private LocalDate slotDate;

    @Column(nullable = false)
    private LocalTime departureTime;

    @Column(nullable = false)
    private Integer totalCapacity;

    @Column(nullable = false)
    @Builder.Default
    private Integer bookedSeats = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    public int getAvailableSeats() {
        int booked = bookedSeats == null ? 0 : bookedSeats;
        int total = totalCapacity == null ? 0 : totalCapacity;
        return Math.max(0, total - booked);
    }
}
