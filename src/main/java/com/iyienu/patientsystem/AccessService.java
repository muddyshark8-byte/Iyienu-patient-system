package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class AccessService {

    private final JdbcTemplate jdbc;

    public AccessService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Me(Integer userId, Integer doctorId, String username) {}

    public Me me() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT user_id, doctor_id FROM users WHERE username = ?", username);
        if (rows.isEmpty()) return new Me(null, null, username);
        Object u = rows.get(0).get("user_id");
        Object d = rows.get(0).get("doctor_id");
        return new Me(u == null ? null : ((Number) u).intValue(),
                      d == null ? null : ((Number) d).intValue(), username);
    }

    /** TEAM, BREAK_GLASS, UNASSIGNED (nobody assigned yet) or NONE. */
    public String accessFor(int patientId) {
        Me me = me();
        if (me.doctorId() == null) return "NONE";
        if (count("SELECT COUNT(*) FROM care_team WHERE patient_id = ? AND doctor_id = ? AND ended_at IS NULL",
                  patientId, me.doctorId()) > 0) return "TEAM";
        if (me.userId() != null && count(
                "SELECT COUNT(*) FROM break_glass_log WHERE patient_id = ? AND user_id = ? "
                + "AND accessed_at > (NOW() - INTERVAL 8 HOUR)", patientId, me.userId()) > 0) return "BREAK_GLASS";
        if (count("SELECT COUNT(*) FROM care_team WHERE patient_id = ? AND ended_at IS NULL", patientId) == 0) {
            return "UNASSIGNED";
        }
        return "NONE";
    }

    public boolean canAccess(int patientId) {
        return !"NONE".equals(accessFor(patientId));
    }

    public void requireAccess(int patientId) {
        if (!canAccess(patientId)) throw new NoAccessException(patientId);
    }

    /** Called when a doctor starts an encounter: puts them on the patient's care team. */
    public void joinTeamOnEncounter(int patientId) {
        Me me = me();
        if (me.doctorId() == null) return;
        if (count("SELECT COUNT(*) FROM care_team WHERE patient_id = ? AND doctor_id = ? AND ended_at IS NULL",
                  patientId, me.doctorId()) > 0) return;
        String role = "CONSULTING";
        if (count("SELECT COUNT(*) FROM care_team WHERE patient_id = ? AND ended_at IS NULL", patientId) == 0) {
            role = "PRIMARY";
        } else if (me.userId() != null) {
            List<Map<String, Object>> r = jdbc.queryForList(
                "SELECT reason FROM break_glass_log WHERE patient_id = ? AND user_id = ? "
                + "ORDER BY accessed_at DESC LIMIT 1", patientId, me.userId());
            if (!r.isEmpty() && "COVERING".equals(r.get(0).get("reason"))) role = "COVERING";
        }
        jdbc.update("INSERT INTO care_team (patient_id, doctor_id, role, assigned_by_user_id) VALUES (?, ?, ?, ?)",
            patientId, me.doctorId(), role, me.userId());
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }
}