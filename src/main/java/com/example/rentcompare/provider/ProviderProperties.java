package com.example.rentcompare.provider;

import java.math.BigDecimal;
import java.time.Duration;

/** application.yml 의 app.providers[*] */
public record ProviderProperties(
        String id,
        String name,
        BigDecimal priceFactor,
        BigDecimal weekendSurcharge,
        int longTermDays,
        BigDecimal longTermDiscount,
        long insurancePerDay,
        Duration latency) {

    public PricingPolicy pricingPolicy() {
        return new PricingPolicy(weekendSurcharge, longTermDays, longTermDiscount, insurancePerDay);
    }
}
