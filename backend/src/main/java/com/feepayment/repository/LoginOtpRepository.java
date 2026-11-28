package com.feepayment.repository;

import com.feepayment.model.LoginOtp;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class LoginOtpRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<LoginOtp> rowMapper = (rs, rowNum) -> {
        LoginOtp o = new LoginOtp();
        o.setId(rs.getLong("id"));
        o.setUserId(rs.getLong("user_id"));
        o.setEmail(rs.getString("email"));
        o.setRole(rs.getString("role"));
        o.setHashedOtp(rs.getString("hashed_otp"));
        o.setPreAuthToken(rs.getString("pre_auth_token"));
        o.setAttempts(rs.getInt("attempts"));
        o.setMaxAttempts(rs.getInt("max_attempts"));
        o.setUsed(rs.getBoolean("used"));
        o.setLocked(rs.getBoolean("locked"));

        Timestamp cTs = rs.getTimestamp("created_at");
        o.setCreatedAt(cTs != null ? cTs.toLocalDateTime() : null);

        Timestamp eTs = rs.getTimestamp("expires_at");
        o.setExpiresAt(eTs != null ? eTs.toLocalDateTime() : null);

        Timestamp rTs = rs.getTimestamp("last_resend_at");
        o.setLastResendAt(rTs != null ? rTs.toLocalDateTime() : null);

        o.setResendCount(rs.getInt("resend_count"));
        return o;
    };

    public void save(LoginOtp otp) {
        String sql = """
            INSERT INTO login_otps (
                user_id, email, role, hashed_otp, pre_auth_token,
                attempts, max_attempts, used, locked, created_at,
                expires_at, last_resend_at, resend_count
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        jdbc.update(sql,
                otp.getUserId(),
                otp.getEmail(),
                otp.getRole(),
                otp.getHashedOtp(),
                otp.getPreAuthToken(),
                otp.getAttempts(),
                otp.getMaxAttempts(),
                otp.isUsed(),
                otp.isLocked(),
                Timestamp.valueOf(otp.getCreatedAt() != null ? otp.getCreatedAt() : LocalDateTime.now()),
                Timestamp.valueOf(otp.getExpiresAt()),
                Timestamp.valueOf(otp.getLastResendAt() != null ? otp.getLastResendAt() : LocalDateTime.now()),
                otp.getResendCount()
        );
    }

    public Optional<LoginOtp> findByPreAuthToken(String token) {
        String sql = "SELECT * FROM login_otps WHERE pre_auth_token = ? LIMIT 1";
        return jdbc.query(sql, rowMapper, token).stream().findFirst();
    }

    public Optional<LoginOtp> findActiveForUser(Long userId, LocalDateTime now) {
        String sql = "SELECT * FROM login_otps WHERE user_id = ? AND used = FALSE AND locked = FALSE AND expires_at > ? ORDER BY created_at DESC LIMIT 1";
        return jdbc.query(sql, rowMapper, userId, Timestamp.valueOf(now)).stream().findFirst();
    }

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void incrementAttempts(String token) {
        String sql = "UPDATE login_otps SET attempts = attempts + 1 WHERE pre_auth_token = ?";
        jdbc.update(sql, token);
    }

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void lockSession(String token) {
        String sql = "UPDATE login_otps SET locked = TRUE WHERE pre_auth_token = ?";
        jdbc.update(sql, token);
    }

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public boolean markUsed(String token, LocalDateTime now) {
        String sql = "UPDATE login_otps SET used = TRUE WHERE pre_auth_token = ? AND used = FALSE AND locked = FALSE AND expires_at > ?";
        return jdbc.update(sql, token, Timestamp.valueOf(now)) == 1;
    }

    public void updateForResend(String token, String newHashedOtp, LocalDateTime newExpiry, LocalDateTime resendAt) {
        String sql = """
            UPDATE login_otps
            SET hashed_otp = ?,
                expires_at = ?,
                last_resend_at = ?,
                resend_count = resend_count + 1,
                attempts = 0
            WHERE pre_auth_token = ?
        """;
        jdbc.update(sql,
                newHashedOtp,
                Timestamp.valueOf(newExpiry),
                Timestamp.valueOf(resendAt),
                token
        );
    }

    public void invalidateExistingSessionsForUser(Long userId) {
        String sql = "UPDATE login_otps SET locked = TRUE WHERE user_id = ? AND used = FALSE AND locked = FALSE";
        jdbc.update(sql, userId);
    }

    public int countRecentSessionsForUser(Long userId, LocalDateTime since) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM login_otps WHERE user_id = ? AND created_at >= ?",
                Integer.class, userId, Timestamp.valueOf(since));
        return count == null ? 0 : count;
    }
}
