package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.codeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.trinhthanh.marketplace.shared.id.TypedId;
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

    // Layers are identified by package (architecture.md#module-structure). DTOs are the only suffix check: they live in
    // the web layer next to the controllers, and rule 7 is about them alone. Restricted to our own classes so that
    // library types never count as a layer.
    private static final DescribedPredicate<JavaClass> OWN = resideInAPackage(ROOT + "..");
    /** A module's public side: everything outside its {@code internal} package. {@code shared} is the open kernel. */
    private static final DescribedPredicate<JavaClass> PUBLIC_SIDE = OWN.and(not(resideInAPackage("..internal..")))
            .and(not(resideInAPackage(ROOT + ".shared..")))
            .and(not(resideInAPackage(ROOT)))
            .as("a module's public types");

    private static final DescribedPredicate<JavaClass> CONTROLLERS =
            OWN.and(resideInAPackage("..internal.web..")).as("web classes");
    private static final DescribedPredicate<JavaClass> SERVICES =
            OWN.and(resideInAPackage("..internal.service..")).as("services");
    private static final DescribedPredicate<JavaClass> ENTITIES =
            DescribedPredicate.describe("JPA entities", type -> type.isAnnotatedWith(Entity.class));
    private static final DescribedPredicate<JavaClass> REPOSITORIES = OWN.and(
                    resideInAPackage("..internal.repository..")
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
            .as("1. Controllers don't access repositories");

    @ArchTest
    static final ArchRule rule02_controllersDoNotDependOnEntities = noClasses()
            .that(CONTROLLERS)
            .should()
            .dependOnClassesThat(ENTITIES)
            .as("2. Controllers don't depend on JPA entities");

    @ArchTest
    static final ArchRule rule03_servicesDoNotDependOnControllers = noClasses()
            .that(SERVICES)
            .should()
            .dependOnClassesThat(CONTROLLERS)
            .as("3. Services don't depend on controllers");

    @ArchTest
    static final ArchRule rule04_repositoriesDoNotDependOnServicesOrControllers = noClasses()
            .that(REPOSITORIES)
            .should()
            .dependOnClassesThat(SERVICES.or(CONTROLLERS))
            .as("4. Repositories don't depend on services or controllers");

    @ArchTest
    static final ArchRule rule05_entitiesStayPure = noClasses()
            .that(ENTITIES)
            .should()
            .dependOnClassesThat(SERVICES.or(CONTROLLERS).or(REPOSITORIES))
            .as("5. Entities don't depend on services, controllers, or repositories");

    // Rule 6 (mappers) was retired with the mapper layer (ADR-0039). Its number is never reused.

    @ArchTest
    static final ArchRule rule07_dtosDoNotDependOnEntities =
            noClasses().that(DTOS).should().dependOnClassesThat(ENTITIES).as("7. DTOs don't depend on JPA entities");

    @ArchTest
    static final ArchRule rule08_entitiesAreInternal = classes()
            .that(ENTITIES)
            .should()
            .resideInAPackage("..internal.entity..")
            .as("8. JPA entities stay internal to their owning module");

    @ArchTest
    static final ArchRule rule09_repositoriesAreInternal = classes()
            .that(REPOSITORIES)
            .should()
            .resideInAPackage("..internal.repository..")
            .as("9. Repositories stay internal to their owning module");

    @ArchTest
    static final ArchRule rule10_publicApisDoNotExposePersistence = noClasses()
            .that(PUBLIC_SIDE)
            .should()
            .dependOnClassesThat(ENTITIES.or(REPOSITORIES))
            .as("10. Public module APIs don't expose JPA entities or repositories");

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
            .as("12. shared don't depend on business modules");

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
            .as("13. Controllers don't declare @Transactional");

    @ArchTest
    static final ArchRule rule14_noTransactionManagementInWeb = noClasses()
            .that()
            .resideInAPackage("..internal.web..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.transaction..", "jakarta.transaction..")
            .as("14. Transaction management stay outside the web layer");

    @ArchTest
    static final ArchRule rule15_noFieldInjection =
            NO_CLASSES_SHOULD_USE_FIELD_INJECTION.as("15. Field injection is prohibited. Use constructor injection");

    @ArchTest
    static final ArchRule rule16_servicesDoNotReturnResponseEntity = noMethods()
            .that()
            .areDeclaredInClassesThat(SERVICES)
            .should()
            .haveRawReturnType(ResponseEntity.class)
            .as("16. Services don't return ResponseEntity");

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
            .as("17. Only internal.repository components use low-level database APIs");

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
            .as("18. Only internal.integration components use external SDKs and clients");

    @ArchTest
    static final ArchRule rule19_onlyPlatformAndIdentityReadTheSecurityContext = noClasses()
            .that(resideInAPackage(ROOT + "..")
                    .and(not(resideInAPackage(ROOT + ".platform..")))
                    .and(not(resideInAPackage(ROOT + ".identity.."))))
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.security.core.context.SecurityContextHolder")
            .as(
                    "19. Business components don't access SecurityContextHolder. Use CurrentUserApi (only platform and identity read the context)");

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
            .as("20. Production code don't depend on testing libraries");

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
            .layer("Config")
            .definedBy("..internal.config..")
            .whereLayer("Web")
            .mayOnlyAccessLayers("Service")
            .whereLayer("Service")
            .mayOnlyAccessLayers("Entity", "Repository", "Integration")
            .whereLayer("Entity")
            .mayNotAccessAnyLayer()
            .whereLayer("Repository")
            .mayOnlyAccessLayers("Entity")
            .whereLayer("Integration")
            .mayNotAccessAnyLayer()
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
    static final ArchRule transactionalOnlyInServicesAndPlatform = classes()
            .that(OWN.and(not(resideInAnyPackage("..internal.service..", ROOT + ".platform.."))))
            .should(new ArchCondition<JavaClass>("declare no @Transactional class or method") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    if (isTransactional(item)) {
                        events.add(
                                SimpleConditionEvent.violated(item, item.getName() + " is annotated @Transactional"));
                    }
                    item.getMethods().stream()
                            .filter(ArchitectureRulesTest::isTransactional)
                            .forEach(method -> events.add(SimpleConditionEvent.violated(
                                    method, method.getFullName() + " is annotated @Transactional")));
                }
            })
            .as("@Transactional only in internal.service and platform (transactions.md#boundaries)");

    @ArchTest
    static final ArchRule configurationOnlyInConfigPackages = classes()
            .that()
            .areAnnotatedWith(org.springframework.context.annotation.Configuration.class)
            .and(OWN)
            .should()
            .resideInAPackage("..internal.config..")
            .as("@Configuration classes live in internal.config");

    @ArchTest
    static final ArchRule publicTypesLiveInTheirNamedInterface = classes()
            .that(PUBLIC_SIDE)
            .and(DescribedPredicate.describe(
                    "not package-info", type -> !type.getSimpleName().equals("package-info")))
            .should(new ArchCondition<JavaClass>("live in the named-interface folder that matches its kind") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    String folder = item.getPackageName().substring(ROOT.length() + 1);
                    folder = folder.contains(".") ? folder.substring(folder.indexOf('.') + 1) : "";
                    String name = item.getSimpleName();
                    boolean allowed = switch (folder) {
                        case "api", "profile", "profileread" ->
                            name.endsWith("Api") || item.isRecord() || item.isEnum();
                        case "event" -> name.endsWith("Event") && item.isRecord();
                        case "id" -> item.isRecord() && item.isAssignableTo(TypedId.class);
                        case "exception" -> name.endsWith("ErrorCode") && item.isEnum();
                        default -> false;
                    };
                    if (!allowed) {
                        events.add(SimpleConditionEvent.violated(
                                item, item.getName() + " is not in the named-interface folder for its kind"));
                    }
                }
            })
            .as(
                    "A module's public types live in api, profile, profileread, event, id or exception, never in the root package"
                            + " (architecture.md#module-structure)");

    @ArchTest
    static final ArchRule webClassesLiveInTheirFolder = classes()
            .that(OWN.and(resideInAPackage("..internal.web..")))
            .and(DescribedPredicate.describe(
                    "not package-info", type -> !type.getSimpleName().equals("package-info")))
            .should(new ArchCondition<JavaClass>("live in the controller, request or response folder that fits it") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    String pkg = item.getPackageName();
                    String folder = pkg.substring(pkg.lastIndexOf('.') + 1);
                    String name = item.getSimpleName();
                    boolean controller =
                            item.isAnnotatedWith(org.springframework.web.bind.annotation.RestController.class);
                    boolean allowed = switch (folder) {
                        case "controller" -> !name.endsWith("Request") && !name.endsWith("Response");
                        case "request" -> !controller && !name.endsWith("Response");
                        case "response" -> !controller && !name.endsWith("Request");
                        default -> false;
                    };
                    if (!allowed) {
                        events.add(SimpleConditionEvent.violated(
                                item, item.getName() + " is not in the web folder for its kind"));
                    }
                }
            })
            .as("Web classes live in web.<audience>.controller, .request or .response"
                    + " (architecture.md#module-structure)");

    @ArchTest
    static final ArchRule eventsAreRecords = classes()
            .that(PUBLIC_SIDE)
            .and()
            .haveSimpleNameEndingWith("Event")
            .should(new ArchCondition<JavaClass>("be a record") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    if (!item.isRecord()) {
                        events.add(SimpleConditionEvent.violated(item, item.getName() + " is not a record"));
                    }
                }
            })
            .as("Events are records");

    @ArchTest
    static final ArchRule noOptionalFields = fields().that()
            .areDeclaredInClassesThat(OWN)
            .should(new ArchCondition<JavaField>("not be of type Optional") {
                @Override
                public void check(JavaField field, ConditionEvents events) {
                    if (field.getRawType().isEquivalentTo(Optional.class)) {
                        events.add(SimpleConditionEvent.violated(field, field.getFullName() + " is an Optional"));
                    }
                }
            })
            .as("Optional is a return type only, never a field (code-quality.md#language-rules)");

    @ArchTest
    static final ArchRule noOptionalParameters = codeUnits()
            .that()
            .areDeclaredInClassesThat(OWN)
            .should(new ArchCondition<JavaCodeUnit>("not take an Optional parameter") {
                @Override
                public void check(JavaCodeUnit unit, ConditionEvents events) {
                    if (unit.getRawParameterTypes().stream().anyMatch(type -> type.isEquivalentTo(Optional.class))) {
                        events.add(SimpleConditionEvent.violated(
                                unit, unit.getFullName() + " takes an Optional parameter"));
                    }
                }
            })
            .as("Optional is a return type only, never a parameter (code-quality.md#language-rules)");

    @ArchTest
    static final ArchRule timeComesFromTheClock = noClasses()
            .that(OWN)
            .should()
            .callMethodWhere(DescribedPredicate.describe(
                    "a no-argument java.time now()",
                    call -> call.getTarget().getName().equals("now")
                            && call.getTarget().getRawParameterTypes().isEmpty()
                            && call.getTargetOwner().getPackageName().equals("java.time")))
            .as(
                    "Time is read from the injected Clock, never from a no-argument now() (code-quality.md#language-rules)");

    private static boolean isTransactional(com.tngtech.archunit.core.domain.properties.HasAnnotations<?> element) {
        return element.isAnnotatedWith(Transactional.class)
                || element.isAnnotatedWith(jakarta.transaction.Transactional.class);
    }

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
