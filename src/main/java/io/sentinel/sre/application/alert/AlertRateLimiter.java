package io.sentinel.sre.application.alert;

import io.sentinel.sre.domain.policy.RateLimit;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class AlertRateLimiter {

    private final Map<String, Deque<Instant>> dispatchTimelineByKey = new ConcurrentHashMap<>();

    public boolean allow(String dedupKey, Instant now, RateLimit rateLimit) {
        if (rateLimit == null) {
            return true;
        }

        Deque<Instant> timeline = dispatchTimelineByKey.computeIfAbsent(dedupKey, ignored -> new ArrayDeque<>());
        synchronized (timeline) {
            Instant threshold = now.minusSeconds(rateLimit.perWindowSeconds());
            while (!timeline.isEmpty() && timeline.peekFirst().isBefore(threshold)) {
                timeline.removeFirst();
            }
            if (timeline.size() >= rateLimit.maxDispatches()) {
                return false;
            }
            timeline.addLast(now);
            return true;
        }
    }
}
