package com.goa.goa_cruise_booking.repository;

import com.goa.goa_cruise_booking.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
}
