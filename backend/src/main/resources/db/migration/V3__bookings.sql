CREATE SEQUENCE booking_reference_seq START WITH 100001;

CREATE TABLE bookings (
    id                     uuid           PRIMARY KEY,
    reference              varchar(20)    NOT NULL,
    customer_id            uuid           NOT NULL REFERENCES users (id),
    service_code           varchar(40)    NOT NULL REFERENCES service_categories (code),
    description            varchar(2000)  NOT NULL,
    urgency                varchar(20)    NOT NULL CHECK (urgency IN ('STANDARD', 'URGENT')),
    status                 varchar(30)    NOT NULL CHECK (status IN (
                               'REQUESTED', 'MATCHING', 'OFFERED', 'CONFIRMED', 'IN_PROGRESS',
                               'COMPLETED', 'UNASSIGNED', 'CANCELLED', 'EXPIRED')),
    arrival_window_start   timestamptz    NOT NULL,
    arrival_window_end     timestamptz    NOT NULL,
    estimated_duration_min integer        NOT NULL CHECK (estimated_duration_min > 0),
    -- Address snapshot: later edits elsewhere never change where a past job took place.
    postcode               varchar(6)     NOT NULL,
    house_number           integer        NOT NULL CHECK (house_number > 0),
    house_number_addition  varchar(10),
    street                 varchar(120)   NOT NULL,
    city                   varchar(80)    NOT NULL,
    latitude               double precision NOT NULL,
    longitude              double precision NOT NULL,
    -- Price estimate at the time of booking, in EUR.
    price_net              numeric(10, 2) NOT NULL,
    price_vat              numeric(10, 2) NOT NULL,
    price_total            numeric(10, 2) NOT NULL,
    price_low              numeric(10, 2) NOT NULL,
    price_high             numeric(10, 2) NOT NULL,
    assigned_worker_id     uuid           REFERENCES users (id),
    idempotency_key        varchar(64)    NOT NULL,
    created_at             timestamptz    NOT NULL,
    updated_at             timestamptz    NOT NULL,
    version                bigint         NOT NULL,
    CONSTRAINT uk_bookings_reference UNIQUE (reference),
    CONSTRAINT uk_bookings_customer_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT ck_bookings_window CHECK (arrival_window_end > arrival_window_start)
);

CREATE INDEX idx_bookings_customer_created ON bookings (customer_id, created_at DESC);
CREATE INDEX idx_bookings_status ON bookings (status);

CREATE TABLE booking_status_history (
    id          bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id  uuid         NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    from_status varchar(30),
    to_status   varchar(30)  NOT NULL,
    actor_id    uuid,
    reason      varchar(500),
    occurred_at timestamptz  NOT NULL
);

CREATE INDEX idx_booking_status_history_booking ON booking_status_history (booking_id, occurred_at);
