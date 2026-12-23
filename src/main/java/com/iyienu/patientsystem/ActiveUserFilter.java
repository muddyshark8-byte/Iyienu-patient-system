package com.iyienu.patientsystem;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Ends the session of deactivated accounts, and blocks data access until a forced password change is done. */
public class ActiveUserFilter extends OncePerRequestFilter {

    private final JdbcTemplate jdbc;

    public ActiveUserFilter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    private static void json(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write(body);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT CASE WHEN active THEN 1 ELSE 0 END AS a, CASE WHEN must_change_password THEN 1 ELSE 0 END AS m "
                + "FROM users WHERE username = ?", auth.getName());
            boolean ok = !rows.isEmpty() && ((Number) rows.get(0).get("a")).intValue() == 1;
            if (!ok) {
                HttpSession session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityContextHolder.clearContext();
                json(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "{\"code\":\"ACCOUNT_DISABLED\",\"message\":\"This account has been deactivated.\"}");
                return;
            }
            boolean must = ((Number) rows.get(0).get("m")).intValue() == 1;
            String uri = request.getRequestURI();
            if (must && !(uri.equals("/api/me") || uri.equals("/api/csrf") || uri.equals("/api/me/password"))) {
                json(response, HttpServletResponse.SC_FORBIDDEN,
                    "{\"code\":\"PASSWORD_CHANGE_REQUIRED\",\"message\":\"Choose your own password before continuing.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}