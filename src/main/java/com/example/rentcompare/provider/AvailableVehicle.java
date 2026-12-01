package com.example.rentcompare.provider;

import com.example.rentcompare.domain.CarClass;

public record AvailableVehicle(
        long id, String modelName, CarClass carClass, int seats, String fuelType, long dailyRate, String branchName) {
}
