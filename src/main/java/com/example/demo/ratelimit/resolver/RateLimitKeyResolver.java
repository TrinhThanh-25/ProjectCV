package com.example.demo.ratelimit.resolver;

import com.example.demo.ratelimit.model.RateLimitContext;
import com.example.demo.ratelimit.policy.RateLimitPolicy;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class RateLimitKeyResolver {

    public Optional<String> resolve(RateLimitPolicy policy, RateLimitContext context) {
        Optional<String> ip = context.clientIp().map(this::segment);
        Optional<String> user = context.userId().map(id -> segment(id.toString()));
        Optional<String> endpoint = context.endpointId().map(this::segment);

        Optional<String> subject = switch (policy.scope()) {
            case GLOBAL -> Optional.of("");
            case IP -> ip;
            case USER -> user;
            case ENDPOINT_GLOBAL -> endpoint;
            case ENDPOINT_IP -> endpoint.flatMap(route -> ip.map(address -> route + address));
            case ENDPOINT_USER -> endpoint.flatMap(route -> user.map(id -> route + id));
        };

        return subject.map(value -> "ratelimit:" + segment(policy.id())
            + segment(policy.scope().name()) + value);
    }

    private String segment(String value) {
        return value.length() + ":" + value;
    }
}
