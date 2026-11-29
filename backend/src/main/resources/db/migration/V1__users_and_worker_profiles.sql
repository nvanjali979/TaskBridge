CREATE TABLE users (
    id            uuid         PRIMARY KEY,
    email         varchar(254) NOT NULL,
    password_hash varchar(100) NOT NULL,
    full_name     varchar(100) NOT NULL,
    phone         varchar(20),
    role          varchar(20)  NOT NULL CHECK (role IN ('CUSTOMER', 'WORKER', 'ADMIN')),
    status        varchar(20)  NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at    timestamptz  NOT NULL,
    version       bigint       NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE worker_profiles (
    user_id    uuid        PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    status     varchar(30) NOT NULL CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'SUSPENDED')),
    created_at timestamptz NOT NULL,
    version    bigint      NOT NULL
);

CREATE INDEX idx_worker_profiles_status ON worker_profiles (status);
