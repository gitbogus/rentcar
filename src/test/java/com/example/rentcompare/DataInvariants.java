package com.example.rentcompare;

import com.example.rentcompare.compare.ComparisonResult;
import com.example.rentcompare.compare.ModelQuote;
import com.example.rentcompare.compare.ProviderOffer;
import com.example.rentcompare.domain.QuoteRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 서비스 결과를 서비스 코드와 독립적인 SQL로 다시 계산해 비교하는 검증 모음.
 * 통합 테스트와 대량 데이터 테스트에서 함께 사용한다.
 */
final class DataInvariants {

    private DataInvariants() {
    }

    static void verify(JdbcTemplate jdbc, ComparisonResult result) {
        QuoteRequest req = result.request();

        // 1) 예약 가능 대수 합계 == 독립 SQL로 센 예약 가능 차량 수
        String classFilter = req.carClass() == null ? "" : " AND v.car_class = '" + req.carClass().name() + "'";
        Integer expected = jdbc.queryForObject("""
                SELECT COUNT(*) FROM vehicle v JOIN branch b ON b.id = v.branch_id
                 WHERE b.region = ?""" + classFilter + """
                   AND v.id NOT IN (SELECT r.vehicle_id FROM reservation r
                                     WHERE r.status = 'ACTIVE' AND r.start_at < ? AND r.end_at > ?)
                """, Integer.class, req.region().name(), req.returnAt(), req.pickupAt());
        assertThat(result.totalAvailableVehicles()).as("예약 가능 대수 합계").isEqualTo(expected);

        List<Long> vehicleIds = new ArrayList<>();
        for (ModelQuote m : result.models()) {
            // 2) 모델 내 업체 견적은 가격 오름차순, 최저/최고가 일치
            assertThat(m.offers()).isSortedAccordingTo(
                    (a, b) -> Long.compare(a.price().total(), b.price().total()));
            assertThat(m.lowestPrice()).isEqualTo(m.offers().getFirst().price().total());
            assertThat(m.highestPrice()).isEqualTo(m.offers().getLast().price().total());
            // 3) 업체당 한 줄
            assertThat(m.offers()).extracting(ProviderOffer::providerId).doesNotHaveDuplicates();
            if (req.carClass() != null) {
                assertThat(m.carClass()).isEqualTo(req.carClass());
            }
            m.offers().forEach(o -> vehicleIds.add(o.vehicleId()));
        }

        // 4) 대표 차량은 실제로 요청 지역에 있고, 해당 업체 소속이며, 기간 내 예약이 없어야 함
        for (ModelQuote m : result.models()) {
            for (ProviderOffer o : m.offers()) {
                Map<String, Object> row = jdbc.queryForMap("""
                        SELECT v.provider_id, v.model_name, b.region,
                               (SELECT COUNT(*) FROM reservation r WHERE r.vehicle_id = v.id AND r.status = 'ACTIVE'
                                  AND r.start_at < ? AND r.end_at > ?) AS overlaps
                          FROM vehicle v JOIN branch b ON b.id = v.branch_id WHERE v.id = ?
                        """, req.returnAt(), req.pickupAt(), o.vehicleId());
                assertThat(row.get("PROVIDER_ID")).isEqualTo(o.providerId());
                assertThat(row.get("MODEL_NAME")).isEqualTo(m.modelName());
                assertThat(row.get("REGION")).isEqualTo(req.region().name());
                assertThat(((Number) row.get("OVERLAPS")).longValue()).as("vehicle %d 중복 예약", o.vehicleId()).isZero();
            }
        }
        assertThat(vehicleIds).doesNotHaveDuplicates();
    }
}
