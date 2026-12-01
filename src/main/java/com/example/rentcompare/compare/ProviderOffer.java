package com.example.rentcompare.compare;

import com.example.rentcompare.provider.PriceBreakdown;

/** 한 업체가 특정 모델에 대해 제시하는 최저가 견적 */
public record ProviderOffer(
        String providerId,
        String providerName,
        long vehicleId,
        String branchName,
        int availableCount,
        PriceBreakdown price) {
}
