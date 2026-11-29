package com.trinhthanh.marketplace.platform.internal.openapi;

import com.trinhthanh.marketplace.shared.error.ErrorCode;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.ClassUtils;

/**
 * Finds every error code of every module: the constants of the public, top-level enums that implement
 * {@link ErrorCode} (ADR-0019). The OpenAPI customiser publishes them, and the convention test checks them.
 */
public final class ErrorCodeCatalog {

    private static final String ROOT_PACKAGE = "com.trinhthanh.marketplace";

    private ErrorCodeCatalog() {}

    /** The enums that declare codes, in no particular order. */
    public static List<Class<? extends ErrorCode>> enums() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                return beanDefinition.getMetadata().isIndependent();
            }
        };
        scanner.addIncludeFilter(new AssignableTypeFilter(ErrorCode.class));
        List<Class<? extends ErrorCode>> enums = new ArrayList<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(ROOT_PACKAGE)) {
            Class<?> type = load(candidate);
            if (type.isEnum() && Modifier.isPublic(type.getModifiers()) && type.getEnclosingClass() == null) {
                enums.add(type.asSubclass(ErrorCode.class));
            }
        }
        return enums;
    }

    /** Every declared code. */
    public static List<ErrorCode> codes() {
        List<ErrorCode> codes = new ArrayList<>();
        for (Class<? extends ErrorCode> type : enums()) {
            codes.addAll(List.of(type.getEnumConstants()));
        }
        return codes;
    }

    private static Class<?> load(BeanDefinition candidate) {
        String name = candidate.getBeanClassName();
        if (name == null) {
            throw new IllegalStateException("A scanned error code type has no class name");
        }
        try {
            return ClassUtils.forName(name, ErrorCodeCatalog.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Cannot load the error code type " + name, e);
        }
    }
}
