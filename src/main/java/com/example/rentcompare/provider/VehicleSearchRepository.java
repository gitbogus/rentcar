package com.example.rentcompare.provider;

import com.example.rentcompare.domain.CarClass;
import com.example.rentcompare.domain.Region;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class VehicleSearchRepository {

    private final JdbcTemplate jdbc;

    public VehicleSearchRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** 기간 내 ACTIVE 예약과 겹치지 않는 차량 조회 */
    public List<AvailableVehicle> findAvailable(String providerId, Region region, CarClass carClass,
                                                LocalDateTime pickupAt, LocalDateTime returnAt) {
        StringBuilder sql = new StringBuilder("""
                SELECT v.id, v.model_name, v.car_class, v.seats, v.fuel_type, v.daily_rate, b.name AS branch_name
                  FROM vehicle v
                  JOIN branch b ON b.id = v.branch_id
                 WHERE v.provider_id = ?
                   AND b.region = ?
                """);
        List<Object> args = new ArrayList<>(List.of(providerId, region.name()));
        if (carClass != null) {
            sql.append(" AND v.car_class = ?");
            args.add(carClass.name());
        }
        sql.append("""
                   AND NOT EXISTS (
                       SELECT 1 FROM reservation r
                        WHERE r.vehicle_id = v.id
                          AND r.status = 'ACTIVE'
                          AND r.start_at < ?
                          AND r.end_at > ?)
                """);
        args.add(returnAt);
        args.add(pickupAt);

        return jdbc.query(sql.toString(), (rs, i) -> new AvailableVehicle(
                rs.getLong("id"),
                rs.getString("model_name"),
                CarClass.valueOf(rs.getString("car_class")),
                rs.getInt("seats"),
                rs.getString("fuel_type"),
                rs.getLong("daily_rate"),
                rs.getString("branch_name")), args.toArray());
    }
}
