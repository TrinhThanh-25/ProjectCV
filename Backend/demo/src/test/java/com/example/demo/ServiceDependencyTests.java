package com.example.demo;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ServiceDependencyTests {
    @Test
    void repositoriesAreOnlyInjectedIntoTheirOwningModule() throws Exception {
        for (Class<?> service : services()) {
            for (Field field : service.getDeclaredFields()) {
                if (JpaRepository.class.isAssignableFrom(field.getType())) {
                    assertEquals(module(service), module(field.getType()),
                            service.getSimpleName() + " -> " + field.getType().getSimpleName());
                }
            }
            for (var method : service.getDeclaredMethods()) {
                assertFalse(JpaRepository.class.isAssignableFrom(method.getReturnType()),
                        "Service must not expose repository: " + method);
            }
        }
    }

    @Test
    void serviceDependencyGraphHasNoCycles() throws Exception {
        List<Class<?>> services = services();
        Map<Class<?>, List<Class<?>>> graph = new LinkedHashMap<>();
        for (Class<?> service : services) {
            List<Class<?>> dependencies = new ArrayList<>();
            for (var constructor : service.getDeclaredConstructors()) {
                for (Class<?> parameter : constructor.getParameterTypes()) {
                    services.stream().filter(parameter::isAssignableFrom).forEach(dependencies::add);
                }
            }
            graph.put(service, dependencies);
        }
        Set<Class<?>> visited = new HashSet<>();
        for (Class<?> service : graph.keySet()) {
            visit(service, graph, new HashSet<>(), visited);
        }
    }

    @Test
    void springCanWireAllServicesAndConverters() throws Exception {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                    "test", Map.of("security.jwt.issuer", "test", "security.jwt.access-token-expiration-seconds", 3600)
            ));
            context.getBeanFactory().registerSingleton("passwordEncoder", mock(PasswordEncoder.class));
            context.getBeanFactory().registerSingleton("jwtEncoder", mock(JwtEncoder.class));
            context.getBeanFactory().registerSingleton("authenticationManager", mock(AuthenticationManager.class));
            for (Class<?> type : productionClasses()) {
                if (type.isInterface() && JpaRepository.class.isAssignableFrom(type)) {
                    context.getBeanFactory().registerSingleton(type.getName(), mock(type));
                } else if (type.isAnnotationPresent(Service.class)
                        || (type.getPackageName().contains(".converter") && type.isAnnotationPresent(Component.class))) {
                    context.register(type);
                }
            }
            context.refresh();
            for (Class<?> service : services()) {
                assertNotNull(context.getBean(service));
            }
        }
    }

    private void visit(
            Class<?> service,
            Map<Class<?>, List<Class<?>>> graph,
            Set<Class<?>> active,
            Set<Class<?>> visited) {
        assertFalse(active.contains(service), "Circular service dependency: " + active + " -> " + service);
        if (!visited.add(service)) {
            return;
        }
        active.add(service);
        for (Class<?> dependency : graph.get(service)) {
            visit(dependency, graph, active, visited);
        }
        active.remove(service);
    }

    private List<Class<?>> services() throws Exception {
        return productionClasses().stream().filter(type -> type.isAnnotationPresent(Service.class)).toList();
    }

    private String module(Class<?> type) {
        return type.getPackageName().substring("com.example.demo.".length()).split("\\.")[0];
    }

    private List<Class<?>> productionClasses() throws Exception {
        var resolver = new PathMatchingResourcePatternResolver();
        var readers = new SimpleMetadataReaderFactory();
        List<Class<?>> types = new ArrayList<>();
        for (var resource : resolver.getResources("classpath*:com/example/demo/**/*.class")) {
            String name = readers.getMetadataReader(resource).getClassMetadata().getClassName();
            if (!name.startsWith("com.example.demo.example.")) {
                types.add(Class.forName(name, false, getClass().getClassLoader()));
            }
        }
        return types;
    }
}
