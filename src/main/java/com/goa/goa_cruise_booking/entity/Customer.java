package com.goa.goa_cruise_booking.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String phoneNumber;

    @Column(length = 120)
    private String name;

    @Column(length = 150)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    @Builder.Default
    private ChatState chatState = ChatState.IDLE;

    private Long pendingCruiseId;

    private LocalDate pendingDate;

    private Long pendingSlotId;

    private Integer pendingPassengerCount;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.chatState == null) {
            this.chatState = ChatState.IDLE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public void resetChatFlow() {
        this.chatState = ChatState.IDLE;
        this.pendingCruiseId = null;
        this.pendingDate = null;
        this.pendingSlotId = null;
        this.pendingPassengerCount = null;
    }
}
