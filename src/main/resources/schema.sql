DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS vehicle;
DROP TABLE IF EXISTS branch;
DROP TABLE IF EXISTS provider;

CREATE TABLE provider (
    id   VARCHAR(30) PRIMARY KEY,
    name VARCHAR(50) NOT NULL
);

CREATE TABLE branch (
    id          BIGINT PRIMARY KEY,
    provider_id VARCHAR(30)  NOT NULL REFERENCES provider (id),
    region      VARCHAR(20)  NOT NULL,
    name        VARCHAR(100) NOT NULL
);
CREATE INDEX idx_branch_provider_region ON branch (provider_id, region);

CREATE TABLE vehicle (
    id          BIGINT PRIMARY KEY,
    provider_id VARCHAR(30) NOT NULL REFERENCES provider (id),
    branch_id   BIGINT      NOT NULL REFERENCES branch (id),
    model_name  VARCHAR(50) NOT NULL,
    car_class   VARCHAR(20) NOT NULL,
    seats       INT         NOT NULL,
    fuel_type   VARCHAR(20) NOT NULL,
    daily_rate  BIGINT      NOT NULL
);
CREATE INDEX idx_vehicle_provider_class ON vehicle (provider_id, car_class);
CREATE INDEX idx_vehicle_branch ON vehicle (branch_id);

CREATE TABLE reservation (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_id    BIGINT      NOT NULL REFERENCES vehicle (id),
    customer_name VARCHAR(50) NOT NULL,
    start_at      TIMESTAMP   NOT NULL,
    end_at        TIMESTAMP   NOT NULL,
    total_price   BIGINT      NOT NULL,
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP   NOT NULL,
    CONSTRAINT chk_period CHECK (end_at > start_at)
);
CREATE INDEX idx_reservation_vehicle_period ON reservation (vehicle_id, start_at, end_at);
