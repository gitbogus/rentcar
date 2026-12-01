package com.example.rentcompare.compare;

public record ProviderStatus(
        String providerId,
        String providerName,
        Status status,
        int offerCount,
        long elapsedMs,
        String message) {

    public enum Status { SUCCESS, FAILED, TIMEOUT }
}
