package com.trinhthanh.marketplace.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The boundaries of the identity-module refactor (identity-module spec, ticket 05): nothing in {@code platform} or
 * {@code shared} knows an account or an Address, {@code identity} knows nothing of {@code user}, {@code shared.id}
 * holds no domain ID, and {@code user} reaches {@code identity} through its root package only.
 *
 * <p>Each rule is a function of the packages it guards, so it is run twice: on the real packages, where it passes, and
 * on a pairing that breaks it on purpose, where it must fail. That second run is what shows the rule bites.
 */
class IdentityBoundariesTest {

    private static final String ROOT = "com.trinhthanh.marketplace";

    private static com.tngtech.archunit.core.domain.JavaClasses production;

    @BeforeAll
    static void importProduction() {
        production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    /** No class in {@code from} depends on a class in {@code to}. */
    static ArchRule noDependency(String[] from, String[] to) {
        return noClasses()
                .that()
                .resideInAnyPackage(from)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(to)
                .because("the module boundaries of the identity-module refactor (architecture.md#modules)");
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

    /** Classes of {@code from} reach {@code module} only through its root package, never any sub-package of it. */
    static ArchRule usesOnlyTheRootOf(String from, String module) {
        DescribedPredicate<JavaClass> belowTheRoot = JavaClass.Predicates.resideInAPackage(module + "..")
                .and(DescribedPredicate.not(JavaClass.Predicates.resideInAPackage(module)));
        return noClasses()
                .that()
                .resideInAPackage(from)
                .should()
                .dependOnClassesThat(belowTheRoot)
                .because("another module's internals are never reachable (architecture.md#module-structure)");
    }

    /** No class outside {@code allowedPackages} depends on {@code ProfileApi}: only {@code user} may call it. */
    static ArchRule onlyTheseCallProfileApi(String... allowedPackages) {
        return noClasses()
                .that()
                .resideOutsideOfPackages(allowedPackages)
                .should()
                .dependOnClassesThat()
                .haveFullyQualifiedName(ROOT + ".identity.ProfileApi")
                .because("ProfileApi trusts its caller to have validated what it passes (architecture.md#modules)");
    }

    private static void assertViolated(ArchRule rule) {
        assertThatThrownBy(() -> rule.check(production)).isInstanceOf(AssertionError.class);
    }

    @Test
    @DisplayName("platform and shared depend on neither identity nor user")
    void platformAndSharedKnowNoAccountType() {
        // when / then
        noDependency(
                        new String[] {ROOT + ".platform..", ROOT + ".shared.."},
                        new String[] {ROOT + ".identity..", ROOT + ".user.."})
                .check(production);
    }

    @Test
    @DisplayName("The platform rule fails on a deliberate violation: media depends on identity")
    void platformRuleBites() {
        // when / then
        assertViolated(noDependency(new String[] {ROOT + ".media.."}, new String[] {ROOT + ".identity.."}));
    }

    @Test
    @DisplayName("identity depends on no class of user")
    void identityKnowsNoUser() {
        // when / then
        noDependency(new String[] {ROOT + ".identity.."}, new String[] {ROOT + ".user.."})
                .check(production);
    }

    @Test
    @DisplayName("The identity rule fails on a deliberate violation: user depends on identity")
    void identityRuleBites() {
        // when / then
        assertViolated(noDependency(new String[] {ROOT + ".user.."}, new String[] {ROOT + ".identity.."}));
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
        assertViolated(onlyTypedIdIn(ROOT + ".identity"));
    }

    @Test
    @DisplayName("user reaches identity only through its root package")
    void userUsesOnlyTheRootOfIdentity() {
        // when / then
        usesOnlyTheRootOf(ROOT + ".user..", ROOT + ".identity").check(production);
    }

    @Test
    @DisplayName("The root-package rule fails on a deliberate violation: identity against its own internals")
    void rootPackageRuleBites() {
        // when / then
        assertViolated(usesOnlyTheRootOf(ROOT + ".identity..", ROOT + ".identity"));
    }

    @Test
    @DisplayName("The root-package rule also fails on a sub-package that is not internal")
    void rootPackageRuleBitesOutsideInternal() {
        // platform reads shared.error, a sub-package of shared that is not named internal
        assertViolated(usesOnlyTheRootOf(ROOT + ".platform..", ROOT + ".shared"));
    }

    @Test
    @DisplayName("No class outside identity and user depends on ProfileApi")
    void onlyUserCallsProfileApi() {
        // when / then
        onlyTheseCallProfileApi(ROOT + ".identity..", ROOT + ".user..").check(production);
    }

    @Test
    @DisplayName("The ProfileApi rule fails on a deliberate violation: user is not allowed")
    void profileApiRuleBites() {
        // when / then
        assertViolated(onlyTheseCallProfileApi(ROOT + ".identity.."));
    }

    @Test
    @DisplayName("The real packages are imported: identity, user, platform and shared all have classes")
    void theGuardedPackagesAreNotEmpty() {
        // when
        long modulesWithClasses = java.util.stream.Stream.of("identity", "user", "platform", "shared")
                .filter(name -> production.stream().anyMatch(type -> inPackage(type, ROOT + "." + name)))
                .count();

        // then
        assertThat(modulesWithClasses).isEqualTo(4);
    }

    private static boolean inPackage(JavaClass type, String prefix) {
        return type.getPackageName().equals(prefix) || type.getPackageName().startsWith(prefix + ".");
    }
}
