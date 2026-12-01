package com.example.rentcompare.provider;

/** 견적 금액 상세 (원 단위) */
public record PriceBreakdown(
        int rentalDays,
        int weekendDays,
        long rentalFee,
        long longTermDiscount,
        long insuranceFee,
        long total) {
}
