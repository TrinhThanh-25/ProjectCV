package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The one boundary {@code allowedDependencies} cannot state: {@code shared.id} holds no domain ID. Every module edge
 * is stated once, in {@code allowedDependencies}, and checked by {@code ModularityTest} (ADR-0037).
 *
 * <p>The rule is a function of the package it guards, so it is run twice: on the real package, where it passes, and on
 * a package that breaks it on purpose, where it must fail. That second run is what shows the rule bites.
 */
class IdentityBoundariesTest {

    private static final String ROOT = "com.trinhthanh.marketplace";

    private static JavaClasses production;

    @BeforeAll
    static void importProduction() {
        production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    /** {@code shared.id} holds {@code TypedId} and nothing else: an ID belongs to the module that owns the concept. */
    static ArchRule onlyTypedIdIn(String idPackage) {
        return classes()
                .that()
                .resideInAPackage(idPackage)
                .and(DescribedPredicate.describe(
                        "not package-info", type -> !type.getSimpleName().equals("package-info")))
                .should()
                .haveSimpleName("TypedId")
                .because("a typed ID lives in the module that owns it (architecture.md#module-structure)");
    }

    @Test
    @DisplayName("shared.id holds only TypedId")
    void sharedIdHoldsOnlyTypedId() {
        // when / then
        onlyTypedIdIn(ROOT + ".shared.id").check(production);
    }

    @Test
    @DisplayName("The shared.id rule fails on a deliberate violation: a package that holds UserId")
    void sharedIdRuleBites() {
        // when / then
        assertThatThrownBy(() -> onlyTypedIdIn(ROOT + ".identity.id").check(production))
                .isInstanceOf(AssertionError.class);
    }
}
