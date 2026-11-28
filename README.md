# Fee Payment Management System

A comprehensive, web-based fee payment management system designed for engineering colleges (BTech) to efficiently manage student fee structures, installment requests, online payments, receipts, and role-based administration.

**Tech Stack:** Java 21 • Spring Boot 3 • PostgreSQL • Vanilla JavaScript • Bootstrap 5 • Razorpay API

---

## 📌 Project Overview

Managing college fees manually or with fragmented systems often leads to discrepancies, delayed payments, and poor student experience. The **Fee Payment Management System** solves this by providing a unified digital platform where students can view their specific fee breakdown, request installment plans, and securely pay their dues online.

The system enforces structured business logic (such as calculating dynamic fees based on category, gender, quota, and family income) and maintains a robust transaction ledger. 

### Roles
The system operates on three primary user roles:
1. **Student:** Can view their applicable fee structure, request to pay in installments, execute online payments, and download receipts.
2. **Admin:** Responsible for core academic configurations. Can create dynamic fee structures, onboard new students, and analyze high-level reports.
3. **Accounts Officer:** Manages the financial workflows. Can review (approve/reject) student installment requests, monitor the real-time transaction ledger, and oversee payment settlements.

---

## ✨ Key Features

### 🎓 Student
* **Secure Login:** JWT-based authentication for secure session management.
* **Student Profile & Dashboard:** Live overview of applicable fees, paid amounts, and pending dues.
* **Detailed Fee Structure:** Transparent breakdown of fees (Tuition, Development, Exam, University, Library, Laboratory, Insurance, etc.).
* **Two-Installment Plan:** Ability to formally request to split the total academic fee into two equal installments.
* **Online Fee Payment:** Secure payment gateway integration (Razorpay) for processing transactions.
* **Payment History:** Chronological log of all successful and failed payment attempts.
* **Digital Receipts:** Instantly generated receipts for successful transactions.

### 🛡️ Admin
* **Executive Dashboard:** Live KPIs showing total students, total collected fees, and total pending dues across the college.
* **Student Management:** Interface to securely onboard and register new students.
* **Dynamic Fee Structure Management:** Create detailed fee structures customized by Department, BTech Year, Category (Open/Caste), Gender, Income Limit, and Quota.
* **Analytical Reports:** View overarching financial and demographic reports.

### 💰 Accounts Officer
* **Financial Dashboard:** Overview of recent transactions and pending financial requests.
* **Installment Request Review:** Dedicated workflow to evaluate, approve, or reject student requests for installment-based payments.
* **Transaction Ledger:** Live, comprehensive log of all college-wide transactions and Razorpay gateway logs.

---

## 📸 Screenshots

### Student View
*Dashboard showing fee breakdown, payment progress, and active installment schedules.*
![Student Dashboard](docs/screenshots/student-dashboard.png)

*Detailed transaction history and receipt download.*
![Payment Receipt](docs/screenshots/payment-receipt.png)

### Admin View
*Executive dashboard with financial KPIs.*
![Admin Dashboard](docs/screenshots/admin-dashboard.png)

*Dynamic fee structure creation modal.*
![Admin Fee Structure](docs/screenshots/admin-fee-structure.png)

### Accounts Officer View
*Dashboard displaying pending installment requests and ledger.*
![Accounts Dashboard](docs/screenshots/accounts-dashboard.png)

*Analytical reports and aggregated data.*
![Reports Overview](docs/screenshots/reports-dashboard.png)

---

## 🏗️ System Architecture

The application is built using a clean, layered architecture separating the frontend client from the robust Spring Boot backend. Database interactions are optimized using pure JDBC (`JdbcTemplate`) to avoid JPA overhead, maximizing query performance and control.

```mermaid
flowchart TD
    A[Frontend Client\nHTML, CSS, Bootstrap, Vanilla JS] -->|REST API over HTTP/JSON| B[Spring Boot REST API]
    B --> C[Controller Layer\nAPI Endpoints, Validation]
    C --> D[Service Layer\nBusiness Logic, Auth, Calculations]
    D --> E[Repository Layer\nSpring JdbcTemplate]
    E --> F[(PostgreSQL / Supabase)]
    
    %% Gateway Integration
    D -.->|Payment Intents| G[Razorpay API]
```

---

## 🚀 Getting Started

### Prerequisites
- **Java 21**
- **Maven**
- **PostgreSQL** (Local or Cloud like Supabase)
- **Razorpay Account** (Test API Keys)

### Setup & Run
1. **Configure Database:**
   Update `backend/src/main/resources/application.properties` with your PostgreSQL credentials.

2. **Configure Razorpay:**
   Add your test keys in `backend/src/main/resources/application.properties`.

3. **Run the Backend:**
   Navigate to the `backend` folder and run the Spring Boot application.
   ```bash
   cd backend
   mvn spring-boot:run
   ```

4. **Access the Application:**
   Open your browser and navigate to:
   ```
   http://localhost:8080
   ```

### Email OTP login and secrets

When an administrator registers a student, the system sends a one-time code to the student's registered email. The student enters their unique initial password and that code to complete first sign-in and verify the email. Every later sign-in also requires a fresh code after the password. Codes expire after five minutes, are stored as BCrypt hashes, allow five attempts, and are throttled for resend and repeated login requests. A JWT is created only after successful code verification. SMTP must be configured; delivery failures do not fall back to exposing codes in logs or API responses.

Password recovery uses the same SMTP settings. The application emails a one-use reset link that expires after 30 minutes; only a SHA-256 hash of the link token is stored. Set `APP_PUBLIC_BASE_URL` to the deployed HTTPS origin so reset links point to the live website (it defaults to `http://localhost:8080` for local development). The new password must be at least 12 characters and include uppercase, lowercase, a number, and a symbol.

1. Apply the database migrations in order (`V1__create_login_otps.sql`, then `V2__extend_students_and_repair_audit_sequence.sql`) to an existing database. V2 adds student profile columns used by registration and fixes the audit ID sequence. For a new database, `backend/src/main/resources/schema.sql` includes the student profile and OTP tables.
2. Copy `backend/.env.example` to `backend/.env` and fill in the values. The local `.env` file is ignored by Git. For Gmail, use a Google App Password; never use your normal account password.
3. Set a long random `APP_JWT_SECRET` and keep it identical across all running instances. On an empty database, configure unique `SEED_ADMIN_EMAIL` and a strong `SEED_ADMIN_PASSWORD` to create the initial administrator; the optional accounts role uses `SEED_ACCOUNTS_EMAIL` and `SEED_ACCOUNTS_PASSWORD`. Bootstrap credentials are never reset on application restart.

The previous database, Razorpay, and JWT values were committed in an earlier version of this repository. The original Git remote also contained an embedded GitHub access token; that token has been removed from this checkout's remote URL. Treat all of these credentials as exposed: revoke/rotate them in their providers and set replacements through environment variables before deployment. The `.env.example` file contains placeholders only.
