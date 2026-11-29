package com.example.demo.ratelimit.algorithm;

import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import java.time.Duration;
import java.util.Deque;
import java.util.LinkedList;

public class SlidingWindowRateLimiter implements RateLimitAlgorithm<SlidingWindowPolicy> {

    @Override
    public Transition consume(SlidingWindowPolicy policy, State previous, long now) {
        Window window = previous instanceof Window existing ? existing : new Window(new LinkedList<>());
        Deque<Long> requests = window.requests();
        long interval = policy.window().toNanos();

        while (!requests.isEmpty() && now - requests.getFirst() >= interval) {
            requests.removeFirst();
        }

        if (requests.size() == policy.maxRequests()) {
            Duration retryAfter = Duration.ofNanos(interval - (now - requests.getFirst()));
            long expiresIn = interval - (now - requests.getLast());
            return new Transition(window, RateLimitDecision.rejected(policy.id(), retryAfter), expiresIn);
        }

        requests.addLast(now);
        long remaining = policy.maxRequests() - requests.size();
        return new Transition(window, RateLimitDecision.allowed(remaining), interval);
    }

    private record Window(Deque<Long> requests) implements State {
        @Override
        public int weight() {
            return 1 + requests.size();
        }
    }
}
