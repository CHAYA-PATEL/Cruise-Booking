package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.FAQ;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FaqRepository extends JpaRepository<FAQ, Long> {
    List<FAQ> findByActiveTrueOrderByIdAsc();
}
