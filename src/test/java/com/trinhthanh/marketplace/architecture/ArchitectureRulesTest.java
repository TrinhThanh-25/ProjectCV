package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.trinhthanh.marketplace.shared.mapping.MarketplaceMapperConfig;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;

/**
 * The layering rules in docs/standards/architecture.md#layering-rules, numbered as there, plus the
 * per-package layered architecture from architecture.md#module-structure. Production classes only.
 */
@AnalyzeClasses(packages = ArchitectureRulesTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

    static final String ROOT = "com.trinhthanh.marketplace";

    // Layers are identified by suffix (architecture.md#naming), restricted to our own classes so that
    // library types such as ExecutorService or ConversionService never count as a layer.
    private static final DescribedPredicate<JavaClass> OWN = resideInAPackage(ROOT + "..");
    private static final DescribedPredicate<JavaClass> CONTROLLERS =
            OWN.and(simpleNameEndingWith("Controller")).as("controllers");
    private static final DescribedPredicate<JavaClass> SERVICES =
            OWN.and(simpleNameEndingWith("Service")).as("services");
    private static final DescribedPredicate<JavaClass> MAPPERS =
            OWN.and(simpleNameEndingWith("Mapper")).as("mappers");
    private static final DescribedPredicate<JavaClass> ENTITIES =
            DescribedPredicate.describe("JPA entities", type -> type.isAnnotatedWith(Entity.class));
    private static final DescribedPredicate<JavaClass> REPOSITORIES = OWN.and(simpleNameEndingWith("Repository")
                    .or(assignableTo(org.springframework.data.repository.Repository.class)))
            .as("repositories");
    private static final DescribedPredicate<JavaClass> DTOS = OWN.and(
                    simpleNameEndingWith("Request").or(simpleNameEndingWith("Response")))
            .as("DTOs");

    @ArchTest
    static final ArchRule rule01_controllersDoNotAccessRepositories = noClasses()
            .that(CONTROLLERS)
            .should()
            .dependOnClassesThat(REPOSITORIES)
            .as("1. Controllers MUST NOT access repositories directly");

    @ArchTest
    static final ArchRule rule02_controllersDoNotDependOnEntities = noClasses()
            .that(CONTROLLERS)
            .should()
            .dependOnClassesThat(ENTITIES)
            .as("2. Controllers MUST NOT depend on JPA entities");

    @ArchTest
    static final ArchRule rule03_servicesDoNotDependOnControllers = noClasses()
            .that(SERVICES)
            .should()
            .dependOnClassesThat(CONTROLLERS)
            .as("3. Services MUST NOT depend on controllers");

    @ArchTest
    static final ArchRule rule04_repositoriesDoNotDependOnServicesOrControllers = noClasses()
            .that(REPOSITORIES)
            .should()
            .dependOnClassesThat(SERVICES.or(CONTROLLERS))
            .as("4. Repositories MUST NOT depend on services or controllers");

    @ArchTest
    static final ArchRule rule05_entitiesStayPure = noClasses()
            .that(ENTITIES)
            .should()
            .dependOnClassesThat(SERVICES.or(CONTROLLERS).or(REPOSITORIES))
            .as("5. Entities MUST NOT depend on services, controllers, or repositories");

    @ArchTest
    static final ArchRule rule06_mappersDoNotAccessRepositoriesOrServices = noClasses()
            .that(MAPPERS)
            .should()
            // The mapper row may reach web.* DTOs only, never controllers (architecture.md#module-structure).
            .dependOnClassesThat(REPOSITORIES.or(SERVICES).or(CONTROLLERS))
            .as("6. Mappers MUST NOT access repositories or services");

    @ArchTest
    static final ArchRule rule07_dtosDoNotDependOnEntities =
            noClasses().that(DTOS).should().dependOnClassesThat(ENTITIES).as("7. DTOs MUST NOT depend on JPA entities");

    @ArchTest
    static final ArchRule rule08_entitiesAreInternal = classes()
            .that(ENTITIES)
            .should()
            .resideInAPackage("..internal.entity..")
            .as("8. JPA entities MUST remain internal to their owning module");

    @ArchTest
    static final ArchRule rule09_repositoriesAreInternal = classes()
            .that(REPOSITORIES)
            .should()
            .resideInAPackage("..internal.repository..")
            .as("9. Repositories MUST remain internal to their owning module");

    @ArchTest
    static final ArchRule rule10_publicApisDoNotExposePersistence = noClasses()
            .that()
            .resideInAPackage(ROOT + ".*")
            .should()
            .dependOnClassesThat(ENTITIES.or(REPOSITORIES))
            .as("10. Public module APIs MUST NOT expose JPA entities or repositories");

    @ArchTest
    static final ArchRule rule11_noCrossModuleEntityRelationships = fields().that()
            .areAnnotatedWith(ManyToOne.class)
            .or()
            .areAnnotatedWith(OneToMany.class)
            .or()
            .areAnnotatedWith(OneToOne.class)
            .or()
            .areAnnotatedWith(ManyToMany.class)
            .should(targetEntitiesInTheSameModule())
            .as("11. Cross-module JPA entity relationships are prohibited");

    @ArchTest
    static final ArchRule rule12_sharedDependsOnNoBusinessModule = noClasses()
            .that()
            .resideInAPackage(ROOT + ".shared..")
            .should()
            .dependOnClassesThat(resideInAPackage(ROOT + "..").and(not(resideInAPackage(ROOT + ".shared.."))))
            .as("12. shared MUST NOT depend on business modules");

    @ArchTest
    static final ArchRule rule13_controllersAreNotTransactional = classes()
            .that(CONTROLLERS)
            .should()
            .notBeAnnotatedWith(Transactional.class)
            .andShould()
            .notBeAnnotatedWith(jakarta.transaction.Transactional.class)
            .andShould(new ArchCondition<JavaClass>("declare no @Transactional method") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    item.getMethods().stream()
                            .filter(method -> method.isAnnotatedWith(Transactional.class)
                                    || method.isAnnotatedWith(jakarta.transaction.Transactional.class))
                            .forEach(method -> events.add(SimpleConditionEvent.violated(
                                    method, method.getFullName() + " is annotated @Transactional")));
                }
            })
            .as("13. Controllers MUST NOT declare @Transactional");

    @ArchTest
    static final ArchRule rule14_noTransactionManagementInWeb = noClasses()
            .that()
            .resideInAPackage("..internal.web..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.transaction..", "jakarta.transaction..")
            .as("14. Transaction management MUST remain outside the web layer");

    @ArchTest
    static final ArchRule rule15_noFieldInjection =
            NO_CLASSES_SHOULD_USE_FIELD_INJECTION.as("15. Field injection is prohibited. Use constructor injection");

    @ArchTest
    static final ArchRule rule16_servicesDoNotReturnResponseEntity = noMethods()
            .that()
            .areDeclaredInClassesThat(SERVICES)
            .should()
            .haveRawReturnType(ResponseEntity.class)
            .as("16. Services MUST NOT return ResponseEntity");

    @ArchTest
    static final ArchRule rule17_lowLevelDatabaseApisOnlyInRepositories = noClasses()
            .that(resideInAPackage(ROOT + "..").and(not(resideInAPackage("..internal.repository.."))))
            .should()
            .dependOnClassesThat(resideInAPackage("java.sql..")
                    .or(assignableTo(jakarta.persistence.EntityManager.class))
                    .or(assignableTo(org.springframework.jdbc.core.simple.JdbcClient.class))
                    .or(assignableTo(org.springframework.jdbc.core.JdbcOperations.class))
                    .or(assignableTo(org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations.class))
                    .or(assignableTo(javax.sql.DataSource.class))
                    .as("low-level database APIs"))
            .as("17. Only internal.repository components MAY use low-level database APIs");

    @ArchTest
    static final ArchRule rule18_externalClientsOnlyInIntegration = noClasses()
            .that(resideInAPackage(ROOT + "..")
                    .and(not(resideInAnyPackage("..internal.integration..", "..internal.config.."))))
            .should()
            .dependOnClassesThat(resideInAnyPackage(
                            "software.amazon.awssdk..",
                            "app.photofox.vipsffm..",
                            "java.net.http..",
                            "org.springframework.web.client..",
                            "org.springframework.mail..",
                            "jakarta.mail..")
                    .as("external SDKs and clients"))
            .as("18. Only internal.integration components MAY use external SDKs and clients");

    @ArchTest
    static final ArchRule rule19_onlyPlatformReadsTheSecurityContext = noClasses()
            .that(resideInAPackage(ROOT + "..").and(not(resideInAPackage(ROOT + ".platform.."))))
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.security.core.context.SecurityContextHolder")
            .as("19. Business components MUST NOT access SecurityContextHolder. Use CurrentUser");

    @ArchTest
    static final ArchRule rule20_productionCodeDoesNotUseTestLibraries = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "org.junit..",
                    "org.mockito..",
                    "org.assertj..",
                    "org.testcontainers..",
                    "com.tngtech.archunit..",
                    "org.springframework.test..",
                    "org.springframework.boot.test..",
                    "org.springframework.modulith.test..")
            .as("20. Production code MUST NOT depend on testing libraries");

    @ArchTest
    static final ArchRule modulePackagesFollowTheLayeredStructure = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Web")
            .definedBy("..internal.web..")
            .layer("Service")
            .definedBy("..internal.service..")
            .layer("Entity")
            .definedBy("..internal.entity..")
            .layer("Repository")
            .definedBy("..internal.repository..")
            .layer("Integration")
            .definedBy("..internal.integration..")
            .layer("Mapper")
            .definedBy("..internal.mapper..")
            .layer("Config")
            .definedBy("..internal.config..")
            .whereLayer("Web")
            .mayOnlyAccessLayers("Service", "Mapper")
            .whereLayer("Service")
            .mayOnlyAccessLayers("Entity", "Repository", "Integration", "Mapper")
            .whereLayer("Entity")
            .mayNotAccessAnyLayer()
            .whereLayer("Repository")
            .mayOnlyAccessLayers("Entity")
            .whereLayer("Integration")
            .mayNotAccessAnyLayer()
            .whereLayer("Mapper")
            .mayOnlyAccessLayers("Entity", "Web")
            .as("Module internals follow the layer table in architecture.md#module-structure");

    @ArchTest
    static final ArchRule controllersAreSuffixedController = classes()
            .that()
            .areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .or()
            .areAnnotatedWith(org.springframework.stereotype.Controller.class)
            .should()
            .haveSimpleNameEndingWith("Controller")
            .as("Naming: REST controllers are suffixed *Controller");

    @ArchTest
    static final ArchRule repositoriesAreSuffixedRepository = classes()
            .that()
            .areAssignableTo(org.springframework.data.repository.Repository.class)
            .and()
            .resideInAPackage(ROOT + "..")
            .should()
            .haveSimpleNameEndingWith("Repository")
            .as("Naming: Spring Data repositories are suffixed *Repository");

    @ArchTest
    static final ArchRule mappersAreSuffixedMapper = classes()
            .that()
            .areAnnotatedWith(org.mapstruct.Mapper.class)
            .should()
            .haveSimpleNameEndingWith("Mapper")
            .as("Naming: MapStruct mappers are suffixed *Mapper");

    @ArchTest
    static final ArchRule mappersUseTheSharedConfig = classes()
            .that()
            .areAnnotatedWith(org.mapstruct.Mapper.class)
            .should(new ArchCondition<JavaClass>("declare config = MarketplaceMapperConfig.class") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    Object config =
                            item.getAnnotationOfType(org.mapstruct.Mapper.class).config();
                    if (!MarketplaceMapperConfig.class.equals(config)) {
                        events.add(SimpleConditionEvent.violated(
                                item, item.getName() + " does not use MarketplaceMapperConfig"));
                    }
                }
            })
            .as("Mappers use MarketplaceMapperConfig, so unmapped target fields fail the compile");

    private static ArchCondition<JavaField> targetEntitiesInTheSameModule() {
        return new ArchCondition<>("target only entities of the same module") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                Optional<String> owner = moduleOf(field.getOwner());
                field.getType().getAllInvolvedRawTypes().stream()
                        .filter(type -> type.isAnnotatedWith(Entity.class))
                        .filter(type -> !moduleOf(type).equals(owner))
                        .forEach(type -> events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " references entity " + type.getName())));
            }
        };
    }

    private static Optional<String> moduleOf(JavaClass type) {
        String prefix = ROOT + ".";
        String packageName = type.getPackageName();
        if (!packageName.startsWith(prefix)) {
            return Optional.empty();
        }
        String rest = packageName.substring(prefix.length());
        int dot = rest.indexOf('.');
        return Optional.of(dot < 0 ? rest : rest.substring(0, dot));
    }
}
