package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.Cruise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CruiseRepository extends JpaRepository<Cruise, Long> {
    List<Cruise> findByActiveTrueOrderByIdAsc();
}
