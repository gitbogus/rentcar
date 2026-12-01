package com.example.rentcompare.domain;

import java.time.LocalDateTime;

/** 견적 조회 조건. carClass 가 null 이면 전체 차종. */
public record QuoteRequest(Region region, LocalDateTime pickupAt, LocalDateTime returnAt, CarClass carClass) {
}
