package com.example.rentcompare.reservation;

public class ReservationConflictException extends RuntimeException {
    public ReservationConflictException(String message) { super(message); }
}
