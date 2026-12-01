package com.example.rentcompare.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record ReservationRequest(
        @NotNull Long vehicleId,
        @NotBlank @Size(max = 50) String customerName,
        @NotNull LocalDateTime pickupAt,
        @NotNull LocalDateTime returnAt) {
}
