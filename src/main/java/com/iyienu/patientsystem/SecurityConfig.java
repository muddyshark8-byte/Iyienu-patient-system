package com.iyienu.patientsystem;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, org.springframework.jdbc.core.JdbcTemplate jdbc) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error", "/favicon.ico", "/css/**", "/img/**", "/manifest.json", "/forgot.html", "/sw.js", "/offline.html", "/api/csrf").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/doctors", "/api/doctors/*/deactivate").hasRole("ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/users").hasRole("ADMIN")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/my-patients", "/api/patients/*/access").hasRole("DOCTOR")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/patients/*/break-glass").hasRole("DOCTOR")
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/patients/*/team").hasAnyRole("ADMIN", "DOCTOR")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/patients/*/team", "/api/patients/*/team/*/end").hasRole("ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/patients/*/deactivate").hasRole("ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/patients").hasAnyRole("ADMIN", "RECEPTIONIST", "DOCTOR")
                .requestMatchers("/api/patients/*/allergies", "/api/patients/*/encounters").hasRole("DOCTOR")
                .requestMatchers("/api/patients", "/api/patients/**", "/api/doctors")
                    .hasAnyRole("ADMIN", "DOCTOR", "RECEPTIONIST")
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login.html").loginProcessingUrl("/login").defaultSuccessUrl("/", true).failureHandler((req, res, ex) -> res.sendRedirect(ex instanceof org.springframework.security.authentication.LockedException ? "/login.html?locked" : "/login.html?error")).permitAll())
            .requestCache(rc -> rc.requestCache(new org.springframework.security.web.savedrequest.NullRequestCache()))
            .addFilterAfter(new ActiveUserFilter(jdbc), org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
            .logout(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(JdbcTemplate jdbc) {
        return username -> {
            List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT username, password_hash, salt, role, CASE WHEN locked_until IS NOT NULL AND locked_until > NOW() THEN 1 ELSE 0 END AS locked FROM users WHERE username = ? AND active = TRUE",
                username);
            if (rows.isEmpty()) throw new UsernameNotFoundException("Unknown user");
            Map<String, Object> r = rows.get(0);
            return User.withUsername((String) r.get("username"))
                .password(r.get("salt") + ":" + r.get("password_hash"))
                .roles((String) r.get("role"))
                .accountLocked(((Number) r.get("locked")).intValue() == 1)
                .build();
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new PasswordEncoder() {
            @Override
            public String encode(CharSequence raw) {
                String salt = PasswordUtil.generateSalt();
                return salt + ":" + PasswordUtil.hash(raw.toString(), salt);
            }

            @Override
            public boolean matches(CharSequence raw, String stored) {
                int i = stored.indexOf(':');
                if (i < 0) return false;
                return PasswordUtil.verify(raw.toString(), stored.substring(0, i), stored.substring(i + 1));
            }
        };
    }
}