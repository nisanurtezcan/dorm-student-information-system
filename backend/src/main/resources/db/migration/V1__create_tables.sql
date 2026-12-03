-- Tables of the Dormitory Student Information System (PostgreSQL).
-- Flyway runs this file once on an empty database. Hibernate only validates the tables (ddl-auto=validate).

-- Accounts and students ------------------------------------------------------------

CREATE TABLE app_user (
    id             BIGSERIAL PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password_hash  VARCHAR(100),                       -- empty until the student accepts the invitation
    role           VARCHAR(20)  NOT NULL,              -- MANAGER or STUDENT
    created_at     TIMESTAMP    NOT NULL DEFAULT now(),
    invited_at     TIMESTAMP,
    activated_at   TIMESTAMP,
    token_version  INTEGER      NOT NULL DEFAULT 0     -- raised on logout and password change
);

CREATE TABLE student (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL UNIQUE REFERENCES app_user (id),
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    phone       VARCHAR(50),
    address     VARCHAR(500),
    student_no  VARCHAR(50)  UNIQUE,
    gender      VARCHAR(10),
    status      VARCHAR(20)  NOT NULL DEFAULT 'PROSPECT',
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE invitation_token (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,           -- SHA-256 of the token, the token itself is not stored
    expires_at  TIMESTAMP   NOT NULL,
    used_at     TIMESTAMP
);

-- Dorm structure ----------------------------------------------------------------

CREATE TABLE dorm (
    id    BIGSERIAL PRIMARY KEY,
    name  VARCHAR(150) NOT NULL
);

CREATE TABLE building (
    id           BIGSERIAL PRIMARY KEY,
    dorm_id      BIGINT      NOT NULL REFERENCES dorm (id) ON DELETE CASCADE,
    name         VARCHAR(50) NOT NULL,
    floor_count  INTEGER     NOT NULL
);

CREATE TABLE room_type (
    id           BIGSERIAL PRIMARY KEY,
    name         VARCHAR(100) NOT NULL UNIQUE,
    capacity     INTEGER      NOT NULL CHECK (capacity BETWEEN 1 AND 8),
    description  VARCHAR(500)
);

-- price per person, depending on how many people share the room
CREATE TABLE room_type_price (
    id             BIGSERIAL PRIMARY KEY,
    room_type_id   BIGINT        NOT NULL REFERENCES room_type (id) ON DELETE CASCADE,
    occupants      INTEGER       NOT NULL CHECK (occupants BETWEEN 1 AND 8),
    monthly_price  NUMERIC(10,2) NOT NULL,
    deposit        NUMERIC(10,2) NOT NULL DEFAULT 0,
    CONSTRAINT uq_room_type_price UNIQUE (room_type_id, occupants)
);

CREATE TABLE room (
    id               BIGSERIAL PRIMARY KEY,
    building_id      BIGINT      NOT NULL REFERENCES building (id) ON DELETE CASCADE,
    floor_no         INTEGER     NOT NULL,
    room_number      VARCHAR(20) NOT NULL,
    capacity         INTEGER     NOT NULL,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    inactive_reason  VARCHAR(255),
    room_type_id     BIGINT      NOT NULL REFERENCES room_type (id),
    CONSTRAINT uq_room UNIQUE (building_id, room_number)
);

-- Contracts and rent -------------------------------------------------------------

CREATE TABLE contract (
    id                   BIGSERIAL PRIMARY KEY,
    student_id           BIGINT        NOT NULL REFERENCES student (id),
    room_id              BIGINT        NOT NULL REFERENCES room (id),
    start_date           DATE          NOT NULL,
    end_date             DATE          NOT NULL,     -- last day of the stay (inclusive)
    monthly_rent         NUMERIC(10,2) NOT NULL,
    deposit_amount       NUMERIC(10,2) NOT NULL DEFAULT 0,
    status               VARCHAR(20)   NOT NULL,     -- DRAFT, ACTIVE, COMPLETED, TERMINATED, TRANSFERRED, CANCELLED
    signed_date          DATE,
    terminated_at        DATE,
    created_at           TIMESTAMP     NOT NULL DEFAULT now(),
    transferred_from_id  BIGINT        REFERENCES contract (id),
    mixed_gender         BOOLEAN       NOT NULL DEFAULT FALSE,
    occupancy_level      INTEGER       NOT NULL,     -- the price tier (number of people) of the contract
    CONSTRAINT chk_contract_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_contract_student      ON contract (student_id);
CREATE INDEX idx_contract_room_dates   ON contract (room_id, start_date, end_date);
CREATE INDEX idx_contract_status_created ON contract (status, created_at);

CREATE TABLE rent_installment (
    id            BIGSERIAL PRIMARY KEY,
    contract_id   BIGINT        NOT NULL REFERENCES contract (id),
    period_start  DATE          NOT NULL,
    period_end    DATE          NOT NULL,
    due_date      DATE          NOT NULL,
    amount        NUMERIC(10,2) NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'UNPAID',
    paid_at       DATE,
    paid_by       VARCHAR(150),                     -- the person who paid (requested by the dorm manager)
    method        VARCHAR(20),
    note          VARCHAR(255),
    created_at    TIMESTAMP     NOT NULL DEFAULT now(),
    received_by   VARCHAR(255),
    CONSTRAINT uq_installment UNIQUE (contract_id, period_start)
);

CREATE INDEX idx_installment_contract   ON rent_installment (contract_id);
CREATE INDEX idx_installment_period     ON rent_installment (period_start);
CREATE INDEX idx_installment_unpaid_due ON rent_installment (due_date) WHERE status = 'UNPAID';

-- Housing requests ----------------------------------------------------------------------

CREATE TABLE housing_request (
    id                  BIGSERIAL PRIMARY KEY,
    student_id          BIGINT       NOT NULL REFERENCES student (id),
    start_date          DATE         NOT NULL,
    end_date            DATE         NOT NULL,
    room_type_id        BIGINT       REFERENCES room_type (id) ON DELETE SET NULL,
    note                VARCHAR(500),
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    contract_id         BIGINT       REFERENCES contract (id) ON DELETE SET NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT now(),
    occupancy_level     INTEGER,
    created_by_student  BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_request_dates CHECK (end_date > start_date)
);

CREATE INDEX idx_request_student ON housing_request (student_id);
CREATE INDEX idx_request_status  ON housing_request (status, created_at DESC);
-- a student can have only one pending request
CREATE UNIQUE INDEX uq_request_pending_student ON housing_request (student_id) WHERE status = 'PENDING';

CREATE TABLE housing_request_roommate (
    request_id  BIGINT NOT NULL REFERENCES housing_request (id) ON DELETE CASCADE,
    student_id  BIGINT NOT NULL REFERENCES student (id),
    PRIMARY KEY (request_id, student_id)
);

-- Student information -------------------------------------------------------------------------------

CREATE TABLE announcement (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(200)  NOT NULL,
    body        VARCHAR(4000) NOT NULL,
    created_at  TIMESTAMP     NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP     NOT NULL DEFAULT now(),
    created_by  VARCHAR(255)
);

CREATE TABLE info_item (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(200)  NOT NULL,
    body        VARCHAR(4000) NOT NULL,
    updated_at  TIMESTAMP     NOT NULL DEFAULT now()
);

CREATE TABLE bedding_change (
    id           BIGSERIAL PRIMARY KEY,
    change_date  DATE         NOT NULL,
    note         VARCHAR(500),
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_bedding_date ON bedding_change (change_date);

CREATE TABLE maintenance_request (
    id            BIGSERIAL PRIMARY KEY,
    student_id    BIGINT        NOT NULL REFERENCES student (id),
    room_id       BIGINT        REFERENCES room (id) ON DELETE SET NULL,
    location      VARCHAR(100),
    description   VARCHAR(1000) NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'PROCESSING',   -- PROCESSING or FIXED
    manager_note  VARCHAR(500),
    created_at    TIMESTAMP     NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP     NOT NULL DEFAULT now(),
    fixed_at      TIMESTAMP
);

CREATE INDEX idx_maint_student        ON maintenance_request (student_id, created_at DESC);
CREATE INDEX idx_maint_status_created ON maintenance_request (status, created_at DESC);
