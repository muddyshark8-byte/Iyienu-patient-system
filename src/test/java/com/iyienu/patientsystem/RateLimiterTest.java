package com.iyienu.patientsystem;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test void allowsUpToTheLimitThenBlocks() {
        RateLimiter r = new RateLimiter(3, 1000);
        assertTrue(r.allow("a", 0));
        assertTrue(r.allow("a", 10));
        assertTrue(r.allow("a", 20));
        assertFalse(r.allow("a", 30));
    }
    @Test void keysAreIndependent() {
        RateLimiter r = new RateLimiter(1, 1000);
        assertTrue(r.allow("a", 0));
        assertTrue(r.allow("b", 0));
        assertFalse(r.allow("a", 5));
    }
    @Test void allowsAgainAfterTheWindow() {
        RateLimiter r = new RateLimiter(1, 1000);
        assertTrue(r.allow("a", 0));
        assertFalse(r.allow("a", 500));
        assertTrue(r.allow("a", 2000));
    }
}