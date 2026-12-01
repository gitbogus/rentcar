package com.example.rentcompare.compare;

import com.example.rentcompare.domain.CarClass;

import java.util.List;

/** 같은 차량 모델에 대한 업체별 견적 비교 (offers 는 가격 오름차순) */
public record ModelQuote(
        String modelName,
        CarClass carClass,
        int seats,
        String fuelType,
        long lowestPrice,
        long highestPrice,
        List<ProviderOffer> offers) {

    public long savings() { return highestPrice - lowestPrice; }
}
