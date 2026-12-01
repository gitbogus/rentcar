package com.example.rentcompare.compare;

import com.example.rentcompare.domain.QuoteRequest;

import java.util.List;

public record ComparisonResult(
        QuoteRequest request,
        List<ModelQuote> models,
        List<ProviderStatus> providers) {

    public int totalAvailableVehicles() {
        return models.stream()
                .flatMap(m -> m.offers().stream())
                .mapToInt(ProviderOffer::availableCount)
                .sum();
    }
}
