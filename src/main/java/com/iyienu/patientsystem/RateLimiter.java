package com.iyienu.patientsystem;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class RateLimiter {

    private final int max;
    private final long windowMs;
    private final Map<String, Deque<Long>> hits = new HashMap<>();

    public RateLimiter(int max, long windowMs) {
        this.max = max;
        this.windowMs = windowMs;
    }

    public synchronized boolean allow(String key, long now) {
        if (hits.size() > 5000) hits.values().removeIf(d -> d.isEmpty() || now - d.peekLast() > windowMs);
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!q.isEmpty() && now - q.peekFirst() > windowMs) q.pollFirst();
        if (q.size() >= max) return false;
        q.addLast(now);
        return true;
    }
}