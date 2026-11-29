package com.example.demo.ratelimit.resolver;

import com.example.demo.ratelimit.config.RateLimitProperties;
import com.example.demo.ratelimit.model.RateLimitContext;
import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.policy.RateLimitPolicy;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

@Component
public class RateLimitPolicyResolver {

    private final boolean enabled;
    private final PathPattern includedPath;
    private final RateLimitKeyResolver keyResolver;
    private final Map<RateLimitStage, List<RateLimitPolicy>> general = new EnumMap<>(RateLimitStage.class);
    private final Map<RateLimitStage, Map<String, List<Endpoint>>> routes = new EnumMap<>(RateLimitStage.class);
    private final Map<RateLimitStage, Map<String, List<RateLimitPolicy>>> endpointPolicies =
        new EnumMap<>(RateLimitStage.class);

    public RateLimitPolicyResolver(RateLimitKeyResolver keyResolver, RateLimitProperties properties) {
        this.keyResolver = keyResolver;
        enabled = properties.enabled();
        includedPath = PathPatternParser.defaultInstance.parse(properties.includedPath());
        Map<String, RateLimitPolicy> policies = new HashMap<>();
        properties.policies().forEach((id, definition) -> {
            RateLimitPolicy policy = definition.toPolicy(id);
            if (policy instanceof SlidingWindowPolicy window && window.maxRequests() >= properties.maximumWeight()) {
                throw new IllegalArgumentException("Sliding-window policy exceeds store capacity: " + id);
            }
            policies.put(id, policy);
        });

        var generalPolicies = references(policies, properties.general());
        if (generalPolicies.stream().anyMatch(policy -> policy.scope().isEndpoint())) {
            throw new IllegalArgumentException("Endpoint policies must be assigned to endpoint rules");
        }
        for (RateLimitStage stage : RateLimitStage.values()) {
            general.put(stage, generalPolicies.stream()
                .filter(policy -> policy.scope().isAllowedAt(stage)).toList());
            routes.put(stage, new HashMap<>());
            endpointPolicies.put(stage, new HashMap<>());
        }

        Map<String, RateLimitStage> assignments = new HashMap<>();
        for (var rule : properties.endpointRules()) {
            var selected = references(policies, rule.policies());
            for (RateLimitPolicy policy : selected) {
                if (!policy.scope().isEndpoint() || !policy.scope().isAllowedAt(rule.stage())) {
                    throw new IllegalArgumentException("Invalid scope for endpoint policy " + policy.id()
                        + " at " + rule.stage());
                }
                var existingStage = assignments.putIfAbsent(policy.id(), rule.stage());
                if (existingStage != null && existingStage != rule.stage()) {
                    throw new IllegalArgumentException("Endpoint policy is assigned to both stages: " + policy.id());
                }
            }

            var previous = endpointPolicies.get(rule.stage()).putIfAbsent(rule.endpointId(), selected);
            if (previous != null && !previous.equals(selected)) {
                throw new IllegalArgumentException("Conflicting policies for endpoint " + rule.endpointId()
                    + " at " + rule.stage());
            }
            PathPattern pattern = PathPatternParser.defaultInstance.parse(rule.pattern());
            var methodRoutes = routes.get(rule.stage()).computeIfAbsent(rule.method(), method -> new ArrayList<>());
            if (methodRoutes.stream().anyMatch(endpoint -> endpoint.pattern().equals(pattern))) {
                throw new IllegalArgumentException("Duplicate endpoint pattern for " + rule.method()
                    + " " + rule.pattern() + " at " + rule.stage());
            }
            methodRoutes.add(new Endpoint(pattern, rule.endpointId()));
        }
        var bySpecificity = Comparator.comparing(Endpoint::pattern, PathPattern.SPECIFICITY_COMPARATOR);
        routes.values().forEach(methods -> methods.values().forEach(list -> list.sort(bySpecificity)));
    }

    public boolean appliesTo(HttpServletRequest request) {
        return enabled && includedPath.matches(ServletRequestPathUtils.parse(request).pathWithinApplication());
    }

    public Optional<String> matchEndpoint(HttpServletRequest request, RateLimitStage stage) {
        var candidates = routes.get(stage).get(request.getMethod());
        if (!enabled || candidates == null) {
            return Optional.empty();
        }
        var path = ServletRequestPathUtils.parse(request).pathWithinApplication();
        return candidates.stream().filter(endpoint -> endpoint.pattern().matches(path))
            .findFirst().map(Endpoint::id);
    }

    public List<RateLimitRequest> resolve(RateLimitContext context, RateLimitStage stage) {
        if (!enabled) {
            return List.of();
        }
        var routePolicies = context.endpointId()
            .map(id -> endpointPolicies.get(stage).getOrDefault(id, List.of()))
            .orElseGet(List::of);
        return Stream.concat(general.get(stage).stream(), routePolicies.stream())
            .flatMap(policy -> keyResolver.resolve(policy, context)
                .map(key -> new RateLimitRequest(key, policy)).stream())
            .toList();
    }

    private List<RateLimitPolicy> references(Map<String, RateLimitPolicy> policies, List<String> ids) {
        return ids.stream().distinct().map(id -> {
            RateLimitPolicy policy = policies.get(id);
            if (policy == null) {
                throw new IllegalArgumentException("Unknown rate-limit policy: " + id);
            }
            return policy;
        }).toList();
    }

    private record Endpoint(PathPattern pattern, String id) {}
}
