package com.goa.goa_cruise_booking.entity;

/**
 * Tracks the current step of a customer's WhatsApp conversation.
 */
public enum ChatState {
    IDLE,
    AWAITING_CRUISE_SELECTION,
    AWAITING_DATE_SELECTION,
    AWAITING_SLOT_SELECTION,
    AWAITING_PASSENGER_COUNT,
    AWAITING_PASSENGER_NAMES,
    AWAITING_BOOKING_CONFIRMATION
}
