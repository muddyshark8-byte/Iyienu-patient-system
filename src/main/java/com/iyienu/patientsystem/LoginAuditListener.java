package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class LoginAuditListener {

    private static final int MAX_ATTEMPTS = 5;

    private final AuditService audit;
    private final JdbcTemplate jdbc;

    public LoginAuditListener(AuditService audit, JdbcTemplate jdbc) {
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        String username = event.getAuthentication().getName();
        jdbc.update("UPDATE users SET failed_attempts = 0, locked_until = NULL, last_login = NOW() WHERE username = ?", username);
        audit.logFor(username, "LOGIN", null, null);
    }

    @EventListener
    public void onBadCredentials(AuthenticationFailureBadCredentialsEvent event) {
        String username = event.getAuthentication().getName();
        audit.logFor(username, "LOGIN_FAILED", null, null);
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT failed_attempts FROM users WHERE username = ? AND active = TRUE", username);
        if (rows.isEmpty()) return;
        int before = ((Number) rows.get(0).get("failed_attempts")).intValue();
        jdbc.update(
            "UPDATE users SET "
            + "locked_until = CASE WHEN failed_attempts + 1 >= ? THEN DATE_ADD(NOW(), INTERVAL 15 MINUTE) ELSE locked_until END, "
            + "failed_attempts = CASE WHEN failed_attempts + 1 >= ? THEN 0 ELSE failed_attempts + 1 END "
            + "WHERE username = ? AND active = TRUE", MAX_ATTEMPTS, MAX_ATTEMPTS, username);
        if (before + 1 >= MAX_ATTEMPTS) {
            audit.logFor(username, "ACCOUNT_LOCKED", "user", null);
        }
    }

    @EventListener
    public void onLocked(AuthenticationFailureLockedEvent event) {
        audit.logFor(event.getAuthentication().getName(), "LOGIN_BLOCKED", null, null);
    }
}