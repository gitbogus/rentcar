package com.example.rentcompare.provider;

import com.example.rentcompare.domain.QuoteRequest;

import java.util.List;

/**
 * 렌터카 업체 연동 인터페이스.
 * 실제 업체와 제휴하면 해당 업체 API를 호출하는 구현체를 추가하면 된다.
 */
public interface RentalProvider {

    String id();

    String name();

    /** 조건에 맞는 예약 가능 차량 견적 목록 */
    List<VehicleOffer> search(QuoteRequest request);
}
