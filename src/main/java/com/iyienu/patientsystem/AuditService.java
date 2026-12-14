package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final JdbcTemplate jdbc;

    public AuditService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Logs an action by the currently logged-in user. */
    public void log(String action, String targetType, Integer targetId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth == null ? "unknown" : auth.getName();
        logFor(username, action, targetType, targetId);
    }

    /** Logs an action for a named user, such as a login attempt. */
    public void logFor(String username, String action, String targetType, Integer targetId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT user_id FROM users WHERE username = ?", username);
        Object userId = rows.isEmpty() ? null : rows.get(0).get("user_id");
        jdbc.update(
            "INSERT INTO audit_log (user_id, username, action, target_type, target_id) VALUES (?, ?, ?, ?, ?)",
            userId, username, action, targetType, targetId);
    }
}