package com.nexora.security;

import com.nexora.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

@Component
public class LoginAttemptTracker {
    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final Map<String, Deque<Instant>> failures = new HashMap<>();

    public synchronized void checkAllowed(String key, Instant now) {
        Deque<Instant> queue = failures.get(key);
        if (queue == null) return;
        prune(queue, now);
        if (queue.isEmpty()) { failures.remove(key); return; }
        if (queue.size() >= MAX_FAILURES) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS", "Too many login attempts. Try again later.");
        }
    }

    public synchronized void recordFailure(String key, Instant now) {
        Deque<Instant> queue = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        prune(queue, now);
        queue.addLast(now);
    }
    public synchronized void reset(String key) { failures.remove(key); }
    private void prune(Deque<Instant> queue, Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!queue.isEmpty() && !queue.peekFirst().isAfter(cutoff)) queue.pollFirst();
    }
}
