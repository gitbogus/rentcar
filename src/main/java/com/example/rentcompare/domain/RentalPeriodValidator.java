package com.example.rentcompare.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/** 대여 기간 공통 검증 (견적 조회, 예약에서 함께 사용) */
public class RentalPeriodValidator {

    public static final Duration MAX_RENTAL = Duration.ofDays(30);
    public static final Duration MAX_ADVANCE = Duration.ofDays(180);

    private final Clock clock;

    public RentalPeriodValidator(Clock clock) { this.clock = clock; }

    public void validate(LocalDateTime pickupAt, LocalDateTime returnAt) {
        if (pickupAt == null || returnAt == null) {
            throw new InvalidRequestException("대여 일시와 반납 일시는 필수입니다.");
        }
        if (!returnAt.isAfter(pickupAt)) {
            throw new InvalidRequestException("반납 일시는 대여 일시 이후여야 합니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (pickupAt.isBefore(now)) {
            throw new InvalidRequestException("과거 일시로는 조회하거나 예약할 수 없습니다.");
        }
        if (pickupAt.isAfter(now.plus(MAX_ADVANCE))) {
            throw new InvalidRequestException("대여는 최대 180일 이후까지만 가능합니다.");
        }
        if (Duration.between(pickupAt, returnAt).compareTo(MAX_RENTAL) > 0) {
            throw new InvalidRequestException("최대 30일까지 대여할 수 있습니다.");
        }
    }

    public void validate(QuoteRequest request) {
        if (request.region() == null) {
            throw new InvalidRequestException("지역은 필수입니다.");
        }
        validate(request.pickupAt(), request.returnAt());
    }
}
