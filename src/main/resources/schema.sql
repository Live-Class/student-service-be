-- student-service schema (student_db). Runs on every start (spring.sql.init.mode=always),
-- so every statement must be idempotent. Move to Flyway/Liquibase once the schema starts changing.

-- One row per student (user id from the JWT). Created on first use, no approval needed.
CREATE TABLE IF NOT EXISTS students (
    user_id             UUID         PRIMARY KEY,
    display_name        VARCHAR(120),
    grade               VARCHAR(30),
    country             CHAR(2),
    language            VARCHAR(5)   NOT NULL DEFAULT 'en',
    time_zone           VARCHAR(60)  NOT NULL DEFAULT 'UTC',
    currency            CHAR(3),
    show_name_in_chat   BOOLEAN      NOT NULL DEFAULT TRUE,
    notification_prefs  TEXT,                         -- JSON, see NotificationPreferences
    created_at          TIMESTAMPTZ  NOT NULL,
    updated_at          TIMESTAMPTZ  NOT NULL
);

-- Local copy of the classes published by teacher-service (topic class.events). seats_taken is owned
-- here: confirmed enrolments plus seats held for students who are paying.
CREATE TABLE IF NOT EXISTS class_offerings (
    id                   UUID         PRIMARY KEY,
    version              BIGINT       NOT NULL,
    teacher_id           UUID         NOT NULL,
    teacher_name         VARCHAR(120) NOT NULL,
    title                VARCHAR(150) NOT NULL,
    description          VARCHAR(500),
    subject              VARCHAR(60)  NOT NULL,
    grade                VARCHAR(30),
    language             VARCHAR(5)   NOT NULL,
    starts_at            TIMESTAMPTZ  NOT NULL,
    duration_minutes     INT          NOT NULL CHECK (duration_minutes > 0),
    max_seats            INT          NOT NULL CHECK (max_seats > 0),
    seats_taken          INT          NOT NULL DEFAULT 0 CHECK (seats_taken >= 0),
    price_minor          BIGINT       NOT NULL CHECK (price_minor >= 0),
    currency             CHAR(3)      NOT NULL,
    refund_cutoff_hours  INT          NOT NULL DEFAULT 2,
    clips_allowed        BOOLEAN      NOT NULL DEFAULT FALSE,
    status               VARCHAR(20)  NOT NULL CHECK (status IN ('PUBLISHED', 'CANCELLED', 'COMPLETED')),
    updated_at           TIMESTAMPTZ  NOT NULL
);

CREATE INDEX IF NOT EXISTS class_offerings_browse_idx ON class_offerings (status, starts_at);
CREATE INDEX IF NOT EXISTS class_offerings_teacher_idx ON class_offerings (teacher_id, starts_at);

CREATE TABLE IF NOT EXISTS enrolments (
    id               UUID         PRIMARY KEY,
    class_id         UUID         NOT NULL REFERENCES class_offerings (id),
    student_id       UUID         NOT NULL,
    status           VARCHAR(20)  NOT NULL
                     CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'EXPIRED', 'PAYMENT_FAILED')),
    amount_minor     BIGINT       NOT NULL,
    currency         CHAR(3)      NOT NULL,
    hold_expires_at  TIMESTAMPTZ,
    payment_id       VARCHAR(100),
    confirmed_at     TIMESTAMPTZ,
    cancelled_at     TIMESTAMPTZ,
    cancelled_by     VARCHAR(10)  CHECK (cancelled_by IN ('STUDENT', 'TEACHER', 'SYSTEM')),
    refund_due       BOOLEAN      NOT NULL DEFAULT FALSE,
    attended_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);

-- A student holds at most one seat per class at a time.
CREATE UNIQUE INDEX IF NOT EXISTS enrolments_one_active_per_class
    ON enrolments (class_id, student_id) WHERE status IN ('PENDING_PAYMENT', 'CONFIRMED');
CREATE INDEX IF NOT EXISTS enrolments_student_idx ON enrolments (student_id, created_at);
CREATE INDEX IF NOT EXISTS enrolments_expiring_holds_idx
    ON enrolments (hold_expires_at) WHERE status = 'PENDING_PAYMENT';

CREATE TABLE IF NOT EXISTS waitlist_entries (
    id           UUID         PRIMARY KEY,
    class_id     UUID         NOT NULL REFERENCES class_offerings (id),
    student_id   UUID         NOT NULL,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('WAITING', 'NOTIFIED', 'LEFT', 'ENROLLED', 'CLOSED')),
    created_at   TIMESTAMPTZ  NOT NULL,
    notified_at  TIMESTAMPTZ
);

CREATE UNIQUE INDEX IF NOT EXISTS waitlist_one_active_per_class
    ON waitlist_entries (class_id, student_id) WHERE status IN ('WAITING', 'NOTIFIED');
CREATE INDEX IF NOT EXISTS waitlist_queue_idx ON waitlist_entries (class_id, status, created_at);

-- One review per attended enrolment.
CREATE TABLE IF NOT EXISTS reviews (
    id             UUID          PRIMARY KEY,
    enrolment_id   UUID          NOT NULL UNIQUE REFERENCES enrolments (id),
    class_id       UUID          NOT NULL REFERENCES class_offerings (id),
    teacher_id     UUID          NOT NULL,
    student_id     UUID          NOT NULL,
    reviewer_name  VARCHAR(60)   NOT NULL,         -- "Rohan K."
    rating         SMALLINT      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment        VARCHAR(1000),
    created_at     TIMESTAMPTZ   NOT NULL
);

CREATE INDEX IF NOT EXISTS reviews_teacher_idx ON reviews (teacher_id, created_at);

-- Kafka events already handled (Kafka may deliver an event more than once).
CREATE TABLE IF NOT EXISTS processed_events (
    event_id      VARCHAR(100)  PRIMARY KEY,
    processed_at  TIMESTAMPTZ   NOT NULL
);

-- New rows get their id from the database, so the service can save() entities without setting one.
-- (gen_random_uuid() is built into Postgres 13+.)
ALTER TABLE enrolments ALTER COLUMN id SET DEFAULT gen_random_uuid();
ALTER TABLE waitlist_entries ALTER COLUMN id SET DEFAULT gen_random_uuid();
ALTER TABLE reviews ALTER COLUMN id SET DEFAULT gen_random_uuid();
