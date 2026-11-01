package com.feepayment.config;

import com.feepayment.model.Role;
import com.feepayment.model.Student;
import com.feepayment.model.User;
import com.feepayment.repository.RoleRepository;
import com.feepayment.repository.StudentRepository;
import com.feepayment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * DataSeeder — Seeds initial demo data on application startup if not present.
 * Uses JdbcTemplate Repositories (no JPA).
 *
 * Demo Credentials (development only — NOT for production):
 *   Admin:    admin@mmcoe.com     / Admin@123
 *   Accounts: accounts@mmcoe.com  / Accounts@123
 *   Student:  b25it2010@mmcoe.com / Student@123
 */
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Override
    public void run(String... args) {
        try {
            ensureTablesExist();
        } catch (Exception e) {
            log.warn("Table verification warning: {}", e.getMessage());
        }

        try {
            seedRoles();
            seedUsers();
            log.info("=== Application initialization complete ===");
        } catch (Exception e) {
            log.error("Application initialization failed: {}", e.getMessage(), e);
            throw e;
        }
    }

    private void ensureTablesExist() {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS fee_structures (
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
        """);

        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS installment_requests (
                id            SERIAL PRIMARY KEY,
                student_id    BIGINT       NOT NULL REFERENCES students(id) ON DELETE CASCADE,
                academic_year VARCHAR(20)  NOT NULL,
                reason        VARCHAR(255),
                status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
                applied_date  TIMESTAMP    NOT NULL DEFAULT NOW(),
                reviewed_by   VARCHAR(100),
                reviewed_date TIMESTAMP
            );
        """);

        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS audit_logs (
                audit_id    BIGSERIAL PRIMARY KEY,
                username    VARCHAR(100),
                action      VARCHAR(100) NOT NULL,
                entity_name VARCHAR(100),
                entity_id   VARCHAR(100),
                details     TEXT,
                ip_address  VARCHAR(50),
                created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
        """);

        jdbc.execute("""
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
        """);
    }

    // Removed seedFeeStructures as the user will manually create them

    private void seedRoles() {
        for (String name : new String[]{"ADMIN", "ACCOUNTS", "STUDENT"}) {
            roleRepository.insertIfAbsent(name);
            log.info("Role ensured: {}", name);
        }
    }

    private void seedUsers() {
        createUserIfNotExists("admin@mmcoe.com",    "Admin@123",    "ADMIN");
        createUserIfNotExists("accounts@mmcoe.com", "Accounts@123", "ACCOUNTS");
        for (int i = 1; i <= 10; i++) {
            String email = String.format("b25it20%02d@mmcoe.com", i);
            createUserIfNotExists(email, "Student@123", "STUDENT");
        }
        createUserIfNotExists("manantote2025.it@mmcoe.edu.in", "Student@123", "STUDENT");
    }

    private void createUserIfNotExists(String email, String rawPassword, String roleName) {
        if (userRepository.existsByEmail(email)) {
            userRepository.findByEmail(email).ifPresent(user -> {
                userRepository.updatePassword(user.getId(), passwordEncoder.encode(rawPassword));
            });
            return;
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Role not found: " + roleName));

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        // Ananya Mehta (b25it2006) starts as inactive
        user.setEnabled(!"b25it2006@mmcoe.com".equals(email));
        userRepository.save(user);
        log.info("Created user: {} ({})", email, roleName);
    }

    // Removed seedStudents as the user will manually create them
}
