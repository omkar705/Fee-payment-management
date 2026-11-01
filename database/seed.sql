-- ============================================================
-- Fee Payment Management Platform — Seed Data
-- Milestone 1 & 2
--
-- Demo Credentials:
--   Admin:    admin@mmcoe.com     / Admin@123
--   Accounts: accounts@mmcoe.com  / Accounts@123
--   Student:  b25it2010@mmcoe.com / Student@123
-- ============================================================

-- Roles
INSERT INTO roles (name) VALUES
    ('ADMIN'),
    ('ACCOUNTS'),
    ('STUDENT')
ON CONFLICT (name) DO NOTHING;

-- ADMIN USER
INSERT INTO users (email, password, role_id, enabled) VALUES
(
    'admin@mmcoe.com',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    (SELECT id FROM roles WHERE name = 'ADMIN'),
    TRUE
)
ON CONFLICT (email) DO NOTHING;

-- ACCOUNTS OFFICER USER
INSERT INTO users (email, password, role_id, enabled) VALUES
(
    'accounts@mmcoe.com',
    '$2a$10$VElcNfQ1T6bPHJBb6V1RXe2Dy/RFVhQE1ypIHrEH5eLuijqmVRmZi',
    (SELECT id FROM roles WHERE name = 'ACCOUNTS'),
    TRUE
)
ON CONFLICT (email) DO NOTHING;

-- STUDENT USERS
INSERT INTO users (email, password, role_id, enabled) VALUES
('b25it2010@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('manantote2025.it@mmcoe.edu.in', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2001@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2002@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2003@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2004@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2005@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2006@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), FALSE),
('b25it2007@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2008@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE),
('b25it2009@mmcoe.com', '$2a$10$slQfSoJkR0X1IjBF5s2A3ezxCQhPblqOiGVOiZtEekRZ7StyQ6hYW', (SELECT id FROM roles WHERE name = 'STUDENT'), TRUE)
ON CONFLICT (email) DO NOTHING;

-- STUDENT RECORDS
INSERT INTO students (user_id, name, prn, email, mobile, department, course, academic_year, status, btech_year, caste, gender, annual_family_income, quota) VALUES
(
    (SELECT id FROM users WHERE email = 'b25it2010@mmcoe.com'),
    'Manan Tote', 'B25IT2010', 'b25it2010@mmcoe.com', '9876543210',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OPEN', 'Male', 450000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2001@mmcoe.com'),
    'Aarav Sharma', 'B25IT2001', 'b25it2001@mmcoe.com', '9876543201',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OPEN', 'Male', 600000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2002@mmcoe.com'),
    'Priya Desai', 'B25IT2002', 'b25it2002@mmcoe.com', '9876543202',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OBC', 'Female', 350000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2003@mmcoe.com'),
    'Rohan Kulkarni', 'B25IT2003', 'b25it2003@mmcoe.com', '9876543203',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OPEN', 'Male', 750000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2004@mmcoe.com'),
    'Sneha Patil', 'B25IT2004', 'b25it2004@mmcoe.com', '9876543204',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'EWS', 'Female', 400000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2005@mmcoe.com'),
    'Vikram Joshi', 'B25IT2005', 'b25it2005@mmcoe.com', '9876543205',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OPEN', 'Male', 850000.00, 'MANAGEMENT'
),
(
    (SELECT id FROM users WHERE email = 'b25it2006@mmcoe.com'),
    'Ananya Mehta', 'B25IT2006', 'b25it2006@mmcoe.com', '9876543206',
    'Information Technology', 'B.Tech', '2025-26', 'INACTIVE', '1st Year', 'OPEN', 'Female', 500000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2007@mmcoe.com'),
    'Karan Verma', 'B25IT2007', 'b25it2007@mmcoe.com', '9876543207',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'SC', 'Male', 200000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2008@mmcoe.com'),
    'Divya Nair', 'B25IT2008', 'b25it2008@mmcoe.com', '9876543208',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'OPEN', 'Female', 900000.00, 'CAP'
),
(
    (SELECT id FROM users WHERE email = 'b25it2009@mmcoe.com'),
    'Arjun Rao', 'B25IT2009', 'b25it2009@mmcoe.com', '9876543209',
    'Information Technology', 'B.Tech', '2025-26', 'ACTIVE', '1st Year', 'ST', 'Male', 180000.00, 'CAP'
)
ON CONFLICT (prn) DO UPDATE SET
    btech_year = EXCLUDED.btech_year,
    caste = EXCLUDED.caste,
    gender = EXCLUDED.gender,
    annual_family_income = EXCLUDED.annual_family_income,
    quota = EXCLUDED.quota;

-- FEE STRUCTURES
INSERT INTO fee_structures (
    department, category, tuition_fee, development_fee, exam_fee,
    university_fee, library_fee, laboratory_fee, insurance_fee, other_fee,
    total_amount, academic_year, status, btech_year, gender, income_limit, quota
) VALUES
(
    'Information Technology', 'OPEN', 95000.00, 15000.00, 5000.00,
    2000.00, 1500.00, 1000.00, 500.00, 0.00,
    120000.00, '2025-26', 'ACTIVE', '1st Year', 'Male', '<=5L', 'CAP'
),
(
    'Information Technology', 'OBC', 47500.00, 15000.00, 5000.00,
    2000.00, 1500.00, 1000.00, 500.00, 0.00,
    72500.00, '2025-26', 'ACTIVE', '1st Year', 'Female', '<=5L', 'CAP'
),
(
    'Computer Science', 'OPEN', 95000.00, 15000.00, 5000.00,
    2000.00, 1500.00, 1000.00, 500.00, 0.00,
    120000.00, '2025-26', 'ACTIVE', '1st Year', 'Male', '<=5L', 'CAP'
),
(
    'Mechanical', 'OPEN', 85000.00, 15000.00, 5000.00,
    2000.00, 1500.00, 1000.00, 500.00, 0.00,
    110000.00, '2025-26', 'ACTIVE', '1st Year', 'Male', '<=5L', 'CAP'
);

-- INITIAL TRANSACTIONS & RECEIPTS FOR DEMO / AUDIT
INSERT INTO transactions (
    payment_id, student_id, order_id, transaction_reference,
    gateway_name, transaction_status, amount, currency, verified_by, created_at
) VALUES
(
    1,
    (SELECT id FROM students WHERE prn = 'B25IT2010'),
    'order_test_demo_01',
    'pay_demo_b25it2010_inst1',
    'RAZORPAY',
    'SUCCESS',
    60000.00,
    'INR',
    'RAZORPAY_SIGNATURE_VERIFIED',
    NOW() - INTERVAL '20 days'
),
(
    2,
    (SELECT id FROM students WHERE prn = 'B25IT2002'),
    'order_test_demo_02',
    'pay_demo_b25it2002_inst1',
    'RAZORPAY',
    'SUCCESS',
    36250.00,
    'INR',
    'RAZORPAY_SIGNATURE_VERIFIED',
    NOW() - INTERVAL '15 days'
)
ON CONFLICT (transaction_reference) DO NOTHING;

INSERT INTO receipts (
    transaction_id, student_id, receipt_number, receipt_url, generated_date
) VALUES
(
    (SELECT transaction_id FROM transactions WHERE transaction_reference = 'pay_demo_b25it2010_inst1'),
    (SELECT id FROM students WHERE prn = 'B25IT2010'),
    'REC-20250917-0022',
    'receipt.html?transactionId=1',
    NOW() - INTERVAL '20 days'
),
(
    (SELECT transaction_id FROM transactions WHERE transaction_reference = 'pay_demo_b25it2002_inst1'),
    (SELECT id FROM students WHERE prn = 'B25IT2002'),
    'REC-20250921-0023',
    'receipt.html?transactionId=2',
    NOW() - INTERVAL '15 days'
)
ON CONFLICT (receipt_number) DO NOTHING;
