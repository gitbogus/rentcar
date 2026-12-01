package com.example.rentcompare.provider;

import com.example.rentcompare.domain.CarClass;

/** 업체가 응답한 개별 차량 견적 */
public record VehicleOffer(
        String providerId,
        String providerName,
        long vehicleId,
        String modelName,
        CarClass carClass,
        int seats,
        String fuelType,
        String branchName,
        PriceBreakdown price) {
}
