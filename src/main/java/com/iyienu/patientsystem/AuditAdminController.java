package com.iyienu.patientsystem;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditAdminController {

    private final JdbcTemplate jdbc;

    public AuditAdminController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static LocalDate day(String s) {
        try {
            return s == null || s.isBlank() ? null : LocalDate.parse(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping("/api/admin/audit/actions")
    public List<String> actions() {
        return jdbc.queryForList("SELECT DISTINCT action FROM audit_log ORDER BY action", String.class);
    }

    @GetMapping("/api/admin/audit")
    public Map<String, Object> list(@RequestParam(required = false) String user,
                                    @RequestParam(required = false) String action,
                                    @RequestParam(required = false) String from,
                                    @RequestParam(required = false) String to,
                                    @RequestParam(defaultValue = "0") int page) {
        StringBuilder sql = new StringBuilder(
            "SELECT log_id, username, action, target_type, target_id, logged_at FROM audit_log WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (user != null && !user.isBlank()) {
            sql.append(" AND username LIKE ?");
            args.add("%" + user.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND action = ?");
            args.add(action.trim());
        }
        LocalDate f = day(from);
        if (f != null) {
            sql.append(" AND logged_at >= ?");
            args.add(Timestamp.valueOf(f.atStartOfDay()));
        }
        LocalDate t = day(to);
        if (t != null) {
            sql.append(" AND logged_at < ?");
            args.add(Timestamp.valueOf(t.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY logged_at DESC, log_id DESC LIMIT 51 OFFSET ?");
        args.add(Math.max(0, page) * 50);
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        boolean more = rows.size() > 50;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", more ? rows.subList(0, 50) : rows);
        out.put("more", more);
        return out;
    }
}