-- ============================================================
-- Fee Payment Management Platform — Database Schema
-- Complete and Unified Schema
-- ============================================================

DROP TABLE IF EXISTS audit_logs CASCADE;
DROP TABLE IF EXISTS installment_requests CASCADE;
DROP TABLE IF EXISTS fee_structures CASCADE;
DROP TABLE IF EXISTS payment_settlements CASCADE;
DROP TABLE IF EXISTS receipts CASCADE;
DROP TABLE IF EXISTS payment_gateway_logs CASCADE;
DROP TABLE IF EXISTS transactions CASCADE;
DROP TABLE IF EXISTS fee_payments CASCADE;
DROP TABLE IF EXISTS password_reset_tokens CASCADE;
DROP TABLE IF EXISTS students CASCADE;
DROP TABLE IF EXISTS users CASCADE;
DROP TABLE IF EXISTS roles CASCADE;

-- ============================================================
-- TABLE: roles
-- ============================================================
CREATE TABLE roles (
    id   SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE
);

-- ============================================================
-- TABLE: users
-- ============================================================
CREATE TABLE users (
    id         SERIAL PRIMARY KEY,
    email      VARCHAR(255) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    role_id    INTEGER      NOT NULL REFERENCES roles(id),
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- ============================================================
-- TABLE: students
-- ============================================================
CREATE TABLE students (
    id                   SERIAL PRIMARY KEY,
    user_id              INTEGER      NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    name                 VARCHAR(255) NOT NULL,
    prn                  VARCHAR(20)  NOT NULL UNIQUE,
    email                VARCHAR(255) NOT NULL UNIQUE,
    mobile               VARCHAR(15)  NOT NULL,
    department           VARCHAR(100) NOT NULL,
    course               VARCHAR(100) NOT NULL,
    academic_year        VARCHAR(20)  NOT NULL,
    status               VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                         CHECK (status IN ('ACTIVE', 'INACTIVE', 'PENDING')),
    created_at           TIMESTAMP    NOT NULL DEFAULT NOW(),
    btech_year           VARCHAR(20)  DEFAULT '1st Year',
    caste                VARCHAR(50)  DEFAULT 'OPEN',
    gender               VARCHAR(20)  DEFAULT 'Male',
    annual_family_income NUMERIC(12, 2) DEFAULT 800000.00,
    quota                VARCHAR(50)  DEFAULT 'CAP'
);

-- ============================================================
-- TABLE: password_reset_tokens
-- ============================================================
CREATE TABLE password_reset_tokens (
    id          SERIAL PRIMARY KEY,
    user_id     INTEGER      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token       VARCHAR(255) NOT NULL UNIQUE,
    expiry_date TIMESTAMP    NOT NULL,
    used        BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- ============================================================
-- TABLE: fee_payments
-- ============================================================
CREATE TABLE fee_payments (
    payment_id     BIGSERIAL PRIMARY KEY,
    student_id     BIGINT       NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    amount_paid    NUMERIC(12, 2) NOT NULL,
    payment_method VARCHAR(50)  NOT NULL DEFAULT 'RAZORPAY',
    status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    payment_date   DATE,
    description    VARCHAR(255),
    created_at     TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- ============================================================
-- TABLE: transactions
-- ============================================================
CREATE TABLE transactions (
    transaction_id        BIGSERIAL PRIMARY KEY,
    payment_id            BIGINT,
    student_id            BIGINT REFERENCES students(id) ON DELETE SET NULL,
    order_id              VARCHAR(255),
    transaction_reference VARCHAR(255) NOT NULL UNIQUE,
    gateway_name          VARCHAR(100) NOT NULL DEFAULT 'RAZORPAY',
    transaction_status    VARCHAR(50)  NOT NULL DEFAULT 'SUCCESS',
    transaction_date      TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    amount                NUMERIC(12, 2) NOT NULL,
    currency              VARCHAR(10)   NOT NULL DEFAULT 'INR',
    verified_by           VARCHAR(100),
    version               BIGINT       NOT NULL DEFAULT 1,
    created_at            TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- TABLE: payment_gateway_logs
-- ============================================================
CREATE TABLE payment_gateway_logs (
    gateway_log_id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT REFERENCES transactions(transaction_id) ON DELETE CASCADE,
    gateway_name   VARCHAR(100) NOT NULL,
    request_data   TEXT,
    response_data  TEXT,
    status         VARCHAR(50) NOT NULL,
    log_time       TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- TABLE: receipts
-- ============================================================
CREATE TABLE receipts (
    receipt_id     BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL UNIQUE REFERENCES transactions(transaction_id) ON DELETE CASCADE,
    student_id     BIGINT REFERENCES students(id) ON DELETE SET NULL,
    generated_date TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    receipt_url    VARCHAR(500),
    receipt_number VARCHAR(100) NOT NULL UNIQUE
);

-- ============================================================
-- TABLE: payment_settlements
-- ============================================================
CREATE TABLE payment_settlements (
    settlement_id     BIGSERIAL PRIMARY KEY,
    transaction_id    BIGINT REFERENCES transactions(transaction_id),
    merchant_account  VARCHAR(100) NOT NULL,
    settled_amount    NUMERIC(12, 2) NOT NULL,
    commission_fee    NUMERIC(10, 2) DEFAULT 0.00,
    settlement_status VARCHAR(50)   DEFAULT 'PENDING' CHECK (settlement_status IN ('PENDING', 'PROCESSED', 'FAILED', 'ON_HOLD')),
    settlement_date   TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_at        TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- TABLE: fee_structures
-- ============================================================
CREATE TABLE fee_structures (
    id              SERIAL PRIMARY KEY,
    department      VARCHAR(100) NOT NULL,
    category        VARCHAR(50)  NOT NULL DEFAULT 'OPEN',
    tuition_fee     NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    development_fee NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    exam_fee        NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    university_fee  NUMERIC(10, 2) DEFAULT 0.00,
    library_fee     NUMERIC(10, 2) DEFAULT 0.00,
    laboratory_fee  NUMERIC(10, 2) DEFAULT 0.00,
    insurance_fee   NUMERIC(10, 2) DEFAULT 0.00,
    other_fee       NUMERIC(10, 2) DEFAULT 0.00,
    total_amount    NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    academic_year   VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    btech_year      VARCHAR(20)  DEFAULT '1st Year',
    gender          VARCHAR(20)  DEFAULT 'Male',
    income_limit    VARCHAR(50)  DEFAULT '<=5L',
    quota           VARCHAR(50)  DEFAULT 'CAP'
);

-- ============================================================
-- TABLE: installment_requests
-- ============================================================
CREATE TABLE installment_requests (
    id            SERIAL PRIMARY KEY,
    student_id    BIGINT       NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    academic_year VARCHAR(20)  NOT NULL,
    reason        VARCHAR(255),
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    applied_date  TIMESTAMP    NOT NULL DEFAULT NOW(),
    reviewed_by   VARCHAR(100),
    reviewed_date TIMESTAMP
);

-- ============================================================
-- TABLE: audit_logs
-- ============================================================
CREATE TABLE audit_logs (
    audit_id    BIGSERIAL PRIMARY KEY,
    username    VARCHAR(100),
    action      VARCHAR(100) NOT NULL,
    entity_name VARCHAR(100),
    entity_id   VARCHAR(100),
    details     TEXT,
    ip_address  VARCHAR(50),
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- INDEXES
-- ============================================================
CREATE INDEX idx_users_email              ON users(email);
CREATE INDEX idx_users_role_id            ON users(role_id);
CREATE INDEX idx_students_prn             ON students(prn);
CREATE INDEX idx_students_user_id         ON students(user_id);
CREATE INDEX idx_students_status          ON students(status);
CREATE INDEX idx_prt_token                ON password_reset_tokens(token);
CREATE INDEX idx_fee_payments_student     ON fee_payments(student_id);
CREATE INDEX idx_fee_payments_status      ON fee_payments(status);
CREATE INDEX idx_transactions_student     ON transactions(student_id);
CREATE INDEX idx_transactions_reference   ON transactions(transaction_reference);
CREATE INDEX idx_transactions_status      ON transactions(transaction_status);
CREATE INDEX idx_gateway_logs_txn         ON payment_gateway_logs(transaction_id);
CREATE INDEX idx_receipts_student         ON receipts(student_id);
CREATE INDEX idx_receipts_number          ON receipts(receipt_number);
CREATE INDEX idx_settlements_transaction  ON payment_settlements(transaction_id);
CREATE INDEX idx_fee_structures_dept      ON fee_structures(department);
CREATE INDEX idx_installment_requests_student ON installment_requests(student_id);

-- ============================================================
-- 15. LOGIN OTPS (2-Step Verification)
-- ============================================================
CREATE TABLE IF NOT EXISTS login_otps (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    hashed_otp VARCHAR(255) NOT NULL,
    pre_auth_token VARCHAR(255) UNIQUE NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMP NOT NULL,
    last_resend_at TIMESTAMP DEFAULT NOW(),
    resend_count INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_login_otps_pre_auth ON login_otps(pre_auth_token);
CREATE INDEX IF NOT EXISTS idx_login_otps_user ON login_otps(user_id);

