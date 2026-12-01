package com.example.rentcompare.provider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 업체별 요금 정책.
 * <ul>
 *   <li>대여일수 = 24시간 단위 올림 (최소 1일)</li>
 *   <li>토/일요일에 시작하는 대여일은 주말 할증</li>
 *   <li>longTermDays 이상이면 대여료에 장기 할인</li>
 *   <li>보험료는 1일 단위로 부과 (할인 대상 아님)</li>
 *   <li>최종 금액은 100원 단위 반올림</li>
 * </ul>
 */
public record PricingPolicy(
        BigDecimal weekendSurcharge,
        int longTermDays,
        BigDecimal longTermDiscount,
        long insurancePerDay) {

    public static int rentalDays(LocalDateTime pickupAt, LocalDateTime returnAt) {
        long minutes = Duration.between(pickupAt, returnAt).toMinutes();
        long days = (minutes + 24 * 60 - 1) / (24 * 60);
        return (int) Math.max(1, days);
    }

    public PriceBreakdown calculate(long dailyRate, LocalDateTime pickupAt, LocalDateTime returnAt) {
        int days = rentalDays(pickupAt, returnAt);
        BigDecimal daily = BigDecimal.valueOf(dailyRate);
        BigDecimal weekendDaily = daily.multiply(BigDecimal.ONE.add(weekendSurcharge));

        BigDecimal rentalFee = BigDecimal.ZERO;
        int weekendDays = 0;
        LocalDate start = pickupAt.toLocalDate();
        for (int i = 0; i < days; i++) {
            DayOfWeek dow = start.plusDays(i).getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                weekendDays++;
                rentalFee = rentalFee.add(weekendDaily);
            } else {
                rentalFee = rentalFee.add(daily);
            }
        }

        BigDecimal discount = days >= longTermDays
                ? rentalFee.multiply(longTermDiscount)
                : BigDecimal.ZERO;
        long insurance = insurancePerDay * days;

        long rentalFeeWon = roundTo100(rentalFee);
        long discountWon = roundTo100(discount);
        long total = rentalFeeWon - discountWon + insurance;
        return new PriceBreakdown(days, weekendDays, rentalFeeWon, discountWon, insurance, total);
    }

    private static long roundTo100(BigDecimal value) {
        return value.setScale(-2, RoundingMode.HALF_UP).longValueExact();
    }
}
