package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.conditions.ArchConditions;
import java.util.List;
import org.springframework.test.context.BootstrapWith;

/**
 * The unit vs integration split in docs/standards/testing.md#unit-vs-integration-split: the class-name
 * suffix decides whether Surefire ({@code *Test}) or Failsafe ({@code *IT}) runs a test.
 */
@AnalyzeClasses(packages = ArchitectureRulesTest.ROOT, importOptions = ImportOption.OnlyIncludeTests.class)
class TestNamingConventionTest {

    private static final List<String> TEST_ANNOTATIONS = List.of(
            "org.junit.jupiter.api.Test",
            "org.junit.jupiter.params.ParameterizedTest",
            "org.junit.jupiter.api.RepeatedTest",
            "org.junit.jupiter.api.TestFactory",
            "org.junit.jupiter.api.TestTemplate");

    private static final DescribedPredicate<JavaClass> DECLARE_TEST_METHODS = DescribedPredicate.describe(
            "declare test methods",
            type -> type.getMethods().stream()
                    .anyMatch(method -> TEST_ANNOTATIONS.stream().anyMatch(method::isAnnotatedWith)));

    private static final DescribedPredicate<JavaClass> START_A_SPRING_CONTEXT_OR_CONTAINER =
            DescribedPredicate.describe(
                    "start a Spring context or a container",
                    type -> type.isMetaAnnotatedWith(BootstrapWith.class)
                            || type.getDirectDependenciesFromSelf().stream()
                                    .anyMatch(dependency -> dependency
                                            .getTargetClass()
                                            .getPackageName()
                                            .startsWith("org.testcontainers")));

    @ArchTest
    static final ArchRule testClassesAreSuffixedTestOrIT = classes()
            .that()
            .areTopLevelClasses()
            .and()
            .doNotHaveModifier(JavaModifier.ABSTRACT)
            .and(DECLARE_TEST_METHODS)
            .should()
            .haveSimpleNameEndingWith("Test")
            .orShould()
            .haveSimpleNameEndingWith("IT")
            .as("Test classes are named *Test (Surefire) or *IT (Failsafe)");

    @ArchTest
    static final ArchRule unitTestsStartNoContextOrContainer = noClasses()
            .that()
            .areNotAnnotations()
            .and()
            .haveSimpleNameEndingWith("Test")
            .should(ArchConditions.be(START_A_SPRING_CONTEXT_OR_CONTAINER))
            .as("*Test classes start no Spring context and no container; use the *IT suffix instead");
}
