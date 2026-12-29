package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.Passenger;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PassengerRepository extends JpaRepository<Passenger, Long> {
}
