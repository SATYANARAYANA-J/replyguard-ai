package com.aireply.protection;

import com.aireply.config.ProtectionProperties;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimiterService {

    private final ProtectionProperties protectionProperties;
    private final ConcurrentHashMap<Long, Deque<Instant>> requestWindows = new ConcurrentHashMap<>();

    public RateLimiterService(ProtectionProperties protectionProperties) {
        this.protectionProperties = protectionProperties;
    }

    public boolean tryAcquire(Long profileId) {
        int limit = Math.max(1, protectionProperties.getRateLimitPerMinute());
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(60);

        Deque<Instant> window = requestWindows.computeIfAbsent(profileId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
                window.pollFirst();
            }
            if (window.size() >= limit) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }

    public int currentWindowCount(Long profileId) {
        Instant cutoff = Instant.now().minusSeconds(60);
        Deque<Instant> window = requestWindows.get(profileId);
        if (window == null) {
            return 0;
        }
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
                window.pollFirst();
            }
            return window.size();
        }
    }
}
