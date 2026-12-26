package com.iyienu.patientsystem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Runs the slow parts once after startup so the first real login is not cold, and logs how long they take. */
@Component
public class Warmup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(Warmup.class);
    private final JdbcTemplate jdbc;

    public Warmup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static long time(Runnable r) {
        long t0 = System.nanoTime();
        r.run();
        return (System.nanoTime() - t0) / 1_000_000;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread t = new Thread(() -> {
            try {
                long a = time(() -> PasswordUtil.hash("warm-up-only", PasswordUtil.generateSalt()));
                long b = time(() -> PasswordUtil.hash("warm-up-only", PasswordUtil.generateSalt()));
                long c = time(() -> jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
                long d = time(() -> jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
                log.info("Warm-up: password hash {} ms (first), {} ms (second); database query {} ms (first), {} ms (second)", a, b, c, d);
            } catch (Exception e) {
                log.warn("Warm-up skipped: {}", e.getMessage());
            }
        }, "warm-up");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}