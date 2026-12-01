# rent-compare: 렌터카 비교견적 사이트 (Spring Boot)

여러 렌터카 업체에 **병렬로 견적을 요청**하고, **차량 모델별로 업체 가격을 비교**해 보여줍니다.
대량 데이터로 자동화 테스트를 연습할 수 있게 만들었습니다.

> 등록된 업체 5곳은 모두 **가상 업체**이고 데이터도 가상입니다.
> 실제 렌터카사 가격은 크롤링하지 말고, 제휴 API를 받아 `RentalProvider` 구현체로 연동하세요.

## 실행

```bash
mvn spring-boot:run           # http://localhost:8080
```
- 실행할 때 차량 2만 대와 예약 약 15만 건을 자동으로 생성합니다(`app.seed.*`).
- H2 콘솔: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:rentcompare`, 사용자 `sa`)

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/quotes?region=JEJU&pickupAt=2026-12-10T10:00&returnAt=2026-12-13T10:00&carClass=SUV&sort=PRICE_ASC` | 비교견적 |
| GET | `/api/providers` | 업체 목록 |
| POST | `/api/reservations` `{vehicleId, customerName, pickupAt, returnAt}` | 예약 (201 / 409 중복 / 404) |
| DELETE | `/api/reservations/{id}` | 예약 취소 |

- `region`: SEOUL, BUSAN, JEJU, DAEGU, GWANGJU, GANGNEUNG
- `carClass`: COMPACT, SMALL, MID, LARGE, SUV, VAN, EV (생략하면 전체)
- `sort`: PRICE_ASC, PRICE_DESC, SAVINGS_DESC (업체 간 가격 차이가 큰 순)

## 구조

```
provider/   RentalProvider (업체 연동 인터페이스), PricingPolicy (업체별 요금 정책)
compare/    QuoteComparisonService: 가상 스레드로 병렬 호출, 업체별 타임아웃,
            일부 업체가 실패해도 나머지 결과 반환, 모델별 그룹핑과 정렬
reservation/ 차량 행 잠금(SELECT ... FOR UPDATE)으로 동시 예약 중복 방지
seed/       DataSeeder: random-seed 기반 재현 가능한 대량 데이터 생성
```

요금 규칙: 24시간 단위로 올림(최소 1일), 토·일 할증, N일 이상이면 장기 할인, 보험료는 1일 단위, 100원 단위 반올림.

## 테스트

```bash
mvn test            # 단위 + 통합 테스트 38개 (차량 3천 대, 예약 약 1.5만 건)
mvn test -Plarge    # 대량 데이터: 차량 5만 대, 예약 약 50만 건, 무작위 시나리오 500개
```

| 테스트 | 검증 내용 |
|---|---|
| `PricingPolicyTest` | CSV 기반 요금 계산 경계값 (올림, 주말, 장기할인, 반올림) |
| `RentalPeriodValidatorTest` | 과거, 역순, 30일 초과, 180일 이후 거부 |
| `QuoteComparisonServiceTest` | 그룹핑과 정렬, 업체 장애나 타임아웃 시 부분 결과 반환 |
| `QuoteApiIntegrationTest` | 6개 지역 × 8가지 차종 조건 결과를 **독립 SQL과 대조**, 잘못된 입력 7종에 400 응답 |
| `ReservationIntegrationTest` | 예약, 중복 시 409, 연속 예약 허용, 취소, **30개 스레드 동시 예약 시 1건만 성공** |
| `LargeDataQuoteTest` | 50만 건 데이터에서 무작위 조건 500개를 검증하고 응답시간 p50/p95 출력 |

`DataInvariants`는 서비스 코드를 거치지 않고 SQL로 정답을 다시 계산합니다.
예약 가능 대수 합계, 대표 차량의 지역·업체·예약 중복 여부, 정렬 상태를 비교합니다.
