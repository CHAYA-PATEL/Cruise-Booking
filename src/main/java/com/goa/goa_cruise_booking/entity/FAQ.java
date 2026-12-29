package com.goa.goa_cruise_booking.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "faqs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FAQ {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 300)
    private String question;

    /**
     * Comma-separated keywords/phrases matched against incoming WhatsApp messages.
     */
    @Column(nullable = false, length = 500)
    private String keywords;

    @Column(nullable = false, length = 2000)
    private String answer;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;
}
