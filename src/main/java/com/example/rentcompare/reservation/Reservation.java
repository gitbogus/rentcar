package com.example.rentcompare.reservation;

import java.time.LocalDateTime;

public record Reservation(
        long id,
        long vehicleId,
        String providerId,
        String customerName,
        LocalDateTime pickupAt,
        LocalDateTime returnAt,
        long totalPrice,
        String status) {
}
