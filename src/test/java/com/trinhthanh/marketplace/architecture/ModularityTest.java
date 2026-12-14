package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.properties.CanBeAnnotated;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.trinhthanh.marketplace.MarketplaceApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.NamedInterface;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    private static final String ROOT = "com.trinhthanh.marketplace";

    @Test
    @DisplayName("Application modules respect their boundaries and form an acyclic graph")
    void verifiesModuleStructure() {
        // given
        ApplicationModules modules = ApplicationModules.of(MarketplaceApplication.class);

        // when / then
        modules.verify();
    }

    @Test
    @DisplayName("notification reaches identity only through the events named interface")
    void notificationDependsOnIdentityEventsOnly() {
        // given
        var production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);

        // when / then
        noClasses()
                .that(resideInAPackage(ROOT + ".notification.."))
                .should()
                .dependOnClassesThat(resideInAPackage(ROOT + ".identity..")
                        .and(not(CanBeAnnotated.Predicates.annotatedWith(NamedInterface.class))))
                .because("notification depends on events only (architecture.md#modules, ADR-0037)")
                .check(production);
    }
}
