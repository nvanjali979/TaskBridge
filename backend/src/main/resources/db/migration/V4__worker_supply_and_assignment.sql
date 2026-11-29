-- Needed for the exclusion constraint that prevents double-booking (uuid equality + range overlap).
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------------
-- Worker profile: base location, limits and rating aggregate
-- ---------------------------------------------------------------------------
ALTER TABLE worker_profiles
    ADD COLUMN base_postcode     varchar(6),
    ADD COLUMN base_house_number integer,
    ADD COLUMN base_addition     varchar(10),
    ADD COLUMN base_street       varchar(120),
    ADD COLUMN base_city         varchar(80),
    ADD COLUMN base_latitude     double precision,
    ADD COLUMN base_longitude    double precision,
    ADD COLUMN max_travel_km     integer NOT NULL DEFAULT 15 CHECK (max_travel_km BETWEEN 1 AND 100),
    ADD COLUMN max_daily_jobs    integer NOT NULL DEFAULT 4 CHECK (max_daily_jobs BETWEEN 1 AND 10),
    ADD COLUMN rating_sum        bigint  NOT NULL DEFAULT 0,
    ADD COLUMN rating_count      integer NOT NULL DEFAULT 0,
    ADD COLUMN updated_at        timestamptz;

CREATE TABLE worker_skills (
    worker_id         uuid        NOT NULL REFERENCES worker_profiles (user_id) ON DELETE CASCADE,
    service_code      varchar(40) NOT NULL REFERENCES service_categories (code),
    experience_level  varchar(20) NOT NULL CHECK (experience_level IN ('JUNIOR', 'SKILLED', 'EXPERT')),
    certification_ref varchar(60),
    PRIMARY KEY (worker_id, service_code)
);

CREATE INDEX idx_worker_skills_service ON worker_skills (service_code);

-- One working interval per weekday (ISO: 1 = Monday ... 7 = Sunday), in Dutch local time.
CREATE TABLE working_hours (
    worker_id   uuid     NOT NULL REFERENCES worker_profiles (user_id) ON DELETE CASCADE,
    day_of_week smallint NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  time     NOT NULL,
    end_time    time     NOT NULL,
    PRIMARY KEY (worker_id, day_of_week),
    CHECK (end_time > start_time)
);

-- ---------------------------------------------------------------------------
-- Assignment: reservations (time blocked in a worker's diary) and offers
-- ---------------------------------------------------------------------------
CREATE TABLE worker_reservations (
    id         uuid        PRIMARY KEY,
    worker_id  uuid        NOT NULL REFERENCES worker_profiles (user_id),
    booking_id uuid        NOT NULL REFERENCES bookings (id),
    slot       tstzrange   NOT NULL,
    status     varchar(20) NOT NULL CHECK (status IN ('HELD', 'CONFIRMED', 'RELEASED')),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    -- The database guarantees a worker never holds two overlapping active reservations,
    -- however concurrent transactions interleave.
    CONSTRAINT no_overlapping_jobs
        EXCLUDE USING gist (worker_id WITH =, slot WITH &&) WHERE (status IN ('HELD', 'CONFIRMED'))
);

CREATE INDEX idx_worker_reservations_booking ON worker_reservations (booking_id);

CREATE TABLE assignment_offers (
    id                 uuid          PRIMARY KEY,
    booking_id         uuid          NOT NULL REFERENCES bookings (id),
    worker_id          uuid          NOT NULL REFERENCES worker_profiles (user_id),
    attempt_no         integer       NOT NULL CHECK (attempt_no > 0),
    status             varchar(20)   NOT NULL CHECK (status IN ('OFFERED', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN')),
    strategy           varchar(30)   NOT NULL,
    score_total        numeric(5, 2) NOT NULL,
    score_skill        numeric(5, 2) NOT NULL,
    score_availability numeric(5, 2) NOT NULL,
    score_distance     numeric(5, 2) NOT NULL,
    score_rating       numeric(5, 2) NOT NULL,
    score_workload     numeric(5, 2) NOT NULL,
    distance_km        numeric(6, 2) NOT NULL,
    offered_at         timestamptz   NOT NULL,
    expires_at         timestamptz   NOT NULL,
    responded_at       timestamptz,
    version            bigint        NOT NULL,
    CONSTRAINT uk_assignment_offers_attempt UNIQUE (booking_id, attempt_no)
);

-- At most one open offer per booking.
CREATE UNIQUE INDEX uk_assignment_offers_open ON assignment_offers (booking_id) WHERE status = 'OFFERED';
CREATE INDEX idx_assignment_offers_worker ON assignment_offers (worker_id, offered_at DESC);
CREATE INDEX idx_assignment_offers_expiry ON assignment_offers (expires_at) WHERE status = 'OFFERED';
