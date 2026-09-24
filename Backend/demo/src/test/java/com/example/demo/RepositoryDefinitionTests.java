package com.example.demo;

import jakarta.persistence.Entity;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.PostgreSQLDialect;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RepositoryDefinitionTests {
    @Test
    void allRepositoriesAndQueriesCanBeCreatedWithoutDatabaseAccess() throws Exception {
        var resolver = new PathMatchingResourcePatternResolver();
        var readers = new SimpleMetadataReaderFactory();
        var registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DIALECT, PostgreSQLDialect.class)
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .build();
        try {
            var sources = new MetadataSources(registry);
            List<Class<?>> repositories = new ArrayList<>();
            for (var resource : resolver.getResources("classpath*:com/example/demo/**/*.class")) {
                var metadata = readers.getMetadataReader(resource);
                if (metadata.getClassMetadata().getClassName().startsWith("com.example.demo.example.")) {
                    continue;
                }
                if (metadata.getAnnotationMetadata().hasAnnotation(Entity.class.getName())) {
                    sources.addAnnotatedClass(Class.forName(metadata.getClassMetadata().getClassName()));
                }
                if (metadata.getClassMetadata().isInterface()
                        && metadata.getClassMetadata().getClassName().endsWith("Repository")) {
                    Class<?> type = Class.forName(metadata.getClassMetadata().getClassName());
                    if (JpaRepository.class.isAssignableFrom(type)) {
                        repositories.add(type);
                    }
                }
            }
            assertEquals(31, repositories.size());
            try (var sessionFactory = sources.buildMetadata().buildSessionFactory();
                    var entityManager = sessionFactory.createEntityManager()) {
                var factory = new JpaRepositoryFactory(entityManager);
                for (Class<?> repository : repositories) {
                    assertNotNull(factory.getRepository(repository), repository.getName());
                }
            }
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
