package com.aireply.protection;

import com.aireply.config.GeminiProperties;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class CircuitBreakerService {

    public enum State {
        CLOSED,
        OPEN,
        HALF_OPEN
    }

    private final GeminiProperties geminiProperties;
    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicReference<Instant> openUntil = new AtomicReference<>(null);
    private final AtomicReference<String> lastFailureReason = new AtomicReference<>(null);

    public CircuitBreakerService(GeminiProperties geminiProperties) {
        this.geminiProperties = geminiProperties;
    }

    public synchronized boolean allowRequest() {
        State current = state.get();
        if (current == State.CLOSED) {
            return true;
        }
        if (current == State.OPEN) {
            Instant until = openUntil.get();
            if (until != null && Instant.now().isAfter(until)) {
                state.set(State.HALF_OPEN);
                return true;
            }
            return false;
        }
        // HALF_OPEN allows a single probe
        return true;
    }

    public synchronized void recordSuccess() {
        consecutiveFailures.set(0);
        openUntil.set(null);
        lastFailureReason.set(null);
        state.set(State.CLOSED);
    }

    public synchronized boolean recordFailure(String reason) {
        lastFailureReason.set(reason);
        int failures = consecutiveFailures.incrementAndGet();
        int threshold = Math.max(1, geminiProperties.getCircuitBreakerFailureThreshold());
        if (state.get() == State.HALF_OPEN || failures >= threshold) {
            state.set(State.OPEN);
            openUntil.set(Instant.now().plusMillis(Math.max(1000L, geminiProperties.getCircuitBreakerOpenDurationMs())));
            return true; // circuit tripped open
        }
        return false;
    }

    public synchronized void reset() {
        consecutiveFailures.set(0);
        openUntil.set(null);
        lastFailureReason.set(null);
        state.set(State.CLOSED);
    }

    public State getState() {
        State current = state.get();
        if (current == State.OPEN) {
            Instant until = openUntil.get();
            if (until != null && Instant.now().isAfter(until)) {
                return State.HALF_OPEN;
            }
        }
        return current;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }

    public Instant getOpenUntil() {
        return openUntil.get();
    }

    public String getLastFailureReason() {
        return lastFailureReason.get();
    }
}
