package com.example.rentcompare.reservation;

import com.example.rentcompare.domain.RentalPeriodValidator;
import com.example.rentcompare.provider.PricingPolicy;
import com.example.rentcompare.provider.ProviderRegistry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class ReservationService {

    private final JdbcTemplate jdbc;
    private final ProviderRegistry registry;
    private final RentalPeriodValidator validator;
    private final Clock clock;

    public ReservationService(JdbcTemplate jdbc, ProviderRegistry registry,
                              RentalPeriodValidator validator, Clock clock) {
        this.jdbc = jdbc;
        this.registry = registry;
        this.validator = validator;
        this.clock = clock;
    }

    /**
     * 차량 행을 FOR UPDATE 로 잠근 뒤 기간 중복을 확인한다.
     * 같은 차량에 대한 동시 예약 요청은 직렬화되어 하나만 성공한다.
     */
    @Transactional
    public Reservation reserve(ReservationRequest req) {
        validator.validate(req.pickupAt(), req.returnAt());

        List<VehicleRow> rows = jdbc.query(
                "SELECT id, provider_id, daily_rate FROM vehicle WHERE id = ? FOR UPDATE",
                (rs, i) -> new VehicleRow(rs.getLong(1), rs.getString(2), rs.getLong(3)),
                req.vehicleId());
        if (rows.isEmpty()) {
            throw new NotFoundException("차량을 찾을 수 없습니다: " + req.vehicleId());
        }
        VehicleRow vehicle = rows.getFirst();

        Integer overlaps = jdbc.queryForObject("""
                SELECT COUNT(*) FROM reservation
                 WHERE vehicle_id = ? AND status = 'ACTIVE' AND start_at < ? AND end_at > ?
                """, Integer.class, vehicle.id(), req.returnAt(), req.pickupAt());
        if (overlaps != null && overlaps > 0) {
            throw new ReservationConflictException("해당 기간에 이미 예약된 차량입니다.");
        }

        PricingPolicy policy = registry.properties(vehicle.providerId())
                .orElseThrow(() -> new IllegalStateException("알 수 없는 업체: " + vehicle.providerId()))
                .pricingPolicy();
        long total = policy.calculate(vehicle.dailyRate(), req.pickupAt(), req.returnAt()).total();

        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO reservation (vehicle_id, customer_name, start_at, end_at, total_price, status, created_at)
                    VALUES (?, ?, ?, ?, ?, 'ACTIVE', ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, vehicle.id());
            ps.setString(2, req.customerName());
            ps.setTimestamp(3, Timestamp.valueOf(req.pickupAt()));
            ps.setTimestamp(4, Timestamp.valueOf(req.returnAt()));
            ps.setLong(5, total);
            ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now(clock)));
            return ps;
        }, keyHolder);

        long id = Objects.requireNonNull(keyHolder.getKey()).longValue();
        return new Reservation(id, vehicle.id(), vehicle.providerId(), req.customerName(),
                req.pickupAt(), req.returnAt(), total, "ACTIVE");
    }

    @Transactional
    public void cancel(long reservationId) {
        int updated = jdbc.update(
                "UPDATE reservation SET status = 'CANCELLED' WHERE id = ? AND status = 'ACTIVE'", reservationId);
        if (updated == 0) {
            throw new NotFoundException("취소할 수 있는 예약이 없습니다: " + reservationId);
        }
    }

    private record VehicleRow(long id, String providerId, long dailyRate) {
    }
}
