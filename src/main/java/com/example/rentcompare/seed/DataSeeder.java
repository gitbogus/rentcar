package com.example.rentcompare.seed;

import com.example.rentcompare.config.AppProperties;
import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.Region;
import com.example.rentcompare.provider.PricingPolicy;
import com.example.rentcompare.provider.ProviderProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 대량의 가상 데이터를 생성한다. 같은 random-seed 면 항상 같은 데이터가 만들어진다.
 * 차량별 예약은 시간순으로 겹치지 않게 생성한다.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final int BATCH = 10_000;
    private static final String[] BRANCH_SUFFIX = {"공항점", "역점", "시내점"};

    record ModelSpec(String name, CarClass carClass, int seats, String fuel) {
    }

    static final List<ModelSpec> MODELS = List.of(
            new ModelSpec("모닝", CarClass.COMPACT, 5, "가솔린"),
            new ModelSpec("레이", CarClass.COMPACT, 5, "가솔린"),
            new ModelSpec("캐스퍼", CarClass.COMPACT, 4, "가솔린"),
            new ModelSpec("아반떼", CarClass.SMALL, 5, "가솔린"),
            new ModelSpec("K3", CarClass.SMALL, 5, "가솔린"),
            new ModelSpec("쏘나타", CarClass.MID, 5, "가솔린"),
            new ModelSpec("K5", CarClass.MID, 5, "LPG"),
            new ModelSpec("그랜저", CarClass.LARGE, 5, "가솔린"),
            new ModelSpec("K8", CarClass.LARGE, 5, "하이브리드"),
            new ModelSpec("투싼", CarClass.SUV, 5, "디젤"),
            new ModelSpec("스포티지", CarClass.SUV, 5, "하이브리드"),
            new ModelSpec("쏘렌토", CarClass.SUV, 7, "디젤"),
            new ModelSpec("싼타페", CarClass.SUV, 7, "가솔린"),
            new ModelSpec("카니발", CarClass.VAN, 9, "디젤"),
            new ModelSpec("스타리아", CarClass.VAN, 11, "디젤"),
            new ModelSpec("아이오닉5", CarClass.EV, 5, "전기"),
            new ModelSpec("EV6", CarClass.EV, 5, "전기"),
            new ModelSpec("코나 일렉트릭", CarClass.EV, 5, "전기"));

    private final JdbcTemplate jdbc;
    private final AppProperties props;
    private final Clock clock;

    public DataSeeder(JdbcTemplate jdbc, AppProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        long started = System.currentTimeMillis();
        AppProperties.Seed seed = props.seed();
        Random rnd = new Random(seed.randomSeed());

        // 1. 업체
        List<Object[]> providerRows = props.providers().stream()
                .map(p -> new Object[]{p.id(), p.name()}).toList();
        jdbc.batchUpdate("INSERT INTO provider (id, name) VALUES (?, ?)", providerRows);

        // 2. 지점: 업체 x 지역마다 1~3개
        Map<String, List<Long>> branchesByProvider = new HashMap<>();
        List<Object[]> branchRows = new ArrayList<>();
        long branchId = 1;
        for (ProviderProperties p : props.providers()) {
            List<Long> ids = new ArrayList<>();
            for (Region region : Region.values()) {
                int count = 1 + rnd.nextInt(BRANCH_SUFFIX.length);
                for (int i = 0; i < count; i++) {
                    branchRows.add(new Object[]{branchId, p.id(), region.name(), region.label() + BRANCH_SUFFIX[i]});
                    ids.add(branchId++);
                }
            }
            branchesByProvider.put(p.id(), ids);
        }
        jdbc.batchUpdate("INSERT INTO branch (id, provider_id, region, name) VALUES (?, ?, ?, ?)", branchRows);

        // 3. 차량 + 4. 예약
        LocalDateTime base = LocalDateTime.now(clock).truncatedTo(ChronoUnit.DAYS).minusDays(30).withHour(9);
        List<Object[]> vehicleRows = new ArrayList<>(BATCH);
        List<Object[]> reservationRows = new ArrayList<>(BATCH);
        long reservationCount = 0;

        for (long vehicleId = 1; vehicleId <= seed.vehicles(); vehicleId++) {
            ProviderProperties provider = props.providers().get(rnd.nextInt(props.providers().size()));
            List<Long> branches = branchesByProvider.get(provider.id());
            ModelSpec model = MODELS.get(rnd.nextInt(MODELS.size()));
            long dailyRate = roundTo100(BigDecimal.valueOf(model.carClass().baseDailyRate())
                    .multiply(provider.priceFactor())
                    .multiply(BigDecimal.valueOf(0.9 + rnd.nextDouble() * 0.2)));

            vehicleRows.add(new Object[]{vehicleId, provider.id(), branches.get(rnd.nextInt(branches.size())),
                    model.name(), model.carClass().name(), model.seats(), model.fuel(), dailyRate});

            PricingPolicy policy = provider.pricingPolicy();
            int reservations = seed.maxReservationsPerVehicle() == 0 ? 0 : rnd.nextInt(seed.maxReservationsPerVehicle() + 1);
            LocalDateTime cursor = base;
            for (int r = 0; r < reservations; r++) {
                LocalDateTime start = cursor.plusHours(rnd.nextInt(73));
                LocalDateTime end = start.plusHours(12 + rnd.nextInt(229));
                cursor = end;
                String status = rnd.nextInt(10) == 0 ? "CANCELLED" : "ACTIVE";
                reservationRows.add(new Object[]{vehicleId, "고객" + (reservationCount + 1),
                        Timestamp.valueOf(start), Timestamp.valueOf(end),
                        policy.calculate(dailyRate, start, end).total(), status, Timestamp.valueOf(start.minusDays(3))});
                reservationCount++;
            }

            if (vehicleRows.size() >= BATCH) flushVehicles(vehicleRows);
            if (reservationRows.size() >= BATCH) {
                flushVehicles(vehicleRows); // FK 때문에 차량 먼저
                flushReservations(reservationRows);
            }
        }
        flushVehicles(vehicleRows);
        flushReservations(reservationRows);

        log.info("시드 데이터 생성 완료: 업체 {}, 지점 {}, 차량 {}, 예약 {} ({}ms)",
                providerRows.size(), branchRows.size(), seed.vehicles(), reservationCount,
                System.currentTimeMillis() - started);
    }

    private void flushVehicles(List<Object[]> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO vehicle (id, provider_id, branch_id, model_name, car_class, seats, fuel_type, daily_rate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, rows);
        rows.clear();
    }

    private void flushReservations(List<Object[]> rows) {
        if (rows.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO reservation (vehicle_id, customer_name, start_at, end_at, total_price, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, rows);
        rows.clear();
    }

    private static long roundTo100(BigDecimal v) {
        return v.setScale(-2, RoundingMode.HALF_UP).longValueExact();
    }
}
