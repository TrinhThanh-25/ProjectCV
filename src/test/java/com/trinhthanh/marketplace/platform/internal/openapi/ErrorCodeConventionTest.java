package com.trinhthanh.marketplace.platform.internal.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.trinhthanh.marketplace.shared.error.ErrorCode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The error code convention of api.md#error-code-catalog (ADR-0019): unique names, module prefixes, and only
 * {@code platform} declares unprefixed codes. The rules are a function of the declared codes, so they can be tried on
 * bad fixtures as well as on the real catalog.
 */
class ErrorCodeConventionTest {

    private static final String ROOT = "com.trinhthanh.marketplace";
    private static final Pattern UPPER_SNAKE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

    private record Declared(String module, Class<? extends ErrorCode> type) {}

    private enum GoodUserCodes implements ErrorCode {
        USER_NOT_FOUND;

        @Override
        public int httpStatus() {
            return 404;
        }

        @Override
        public String description() {
            return "No such user.";
        }
    }

    private enum BadUserCodes implements ErrorCode {
        USER_NOT_FOUND, // a duplicate of GoodUserCodes
        EMAIL_TAKEN, // no module prefix, but not declared by platform
        user_lowercase,
        USER_TEAPOT;

        @Override
        public int httpStatus() {
            return this == USER_TEAPOT ? 200 : 409;
        }

        @Override
        public String description() {
            return this == EMAIL_TAKEN ? " " : "Described.";
        }
    }

    private enum PlatformLikeCodes implements ErrorCode {
        VALIDATION_FAILED,
        USER_PREFIXED_IS_FINE_TOO;

        @Override
        public int httpStatus() {
            return 400;
        }

        @Override
        public String description() {
            return "Described.";
        }
    }

    private static List<String> violationsOf(List<Declared> declared) {
        List<String> violations = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Declared entry : declared) {
            String prefix = entry.module().toUpperCase(Locale.ROOT) + "_";
            for (ErrorCode code : entry.type().getEnumConstants()) {
                String name = code.name();
                if (!seen.add(name)) {
                    violations.add(name + " is declared more than once");
                }
                if (!UPPER_SNAKE.matcher(name).matches()) {
                    violations.add(name + " is not UPPER_SNAKE");
                }
                if (!"platform".equals(entry.module()) && !name.startsWith(prefix)) {
                    violations.add(name + " needs the prefix " + prefix + " (only platform declares unprefixed codes)");
                }
                if (code.httpStatus() < 400 || code.httpStatus() > 599) {
                    violations.add(name + " has the non-error status " + code.httpStatus());
                }
                if (code.description().isBlank()) {
                    violations.add(name + " has no description");
                }
            }
        }
        return violations;
    }

    private static String moduleOf(Class<?> type) {
        String rest = type.getPackageName().substring(ROOT.length() + 1);
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    @Test
    @DisplayName("Every error code in the application follows the convention")
    void realCatalogFollowsTheConvention() {
        // given
        List<Declared> declared = ErrorCodeCatalog.enums().stream()
                .map(type -> new Declared(moduleOf(type), type))
                .toList();

        // when / then
        assertThat(declared).isNotEmpty();
        assertThat(violationsOf(declared)).isEmpty();
    }

    @Test
    @DisplayName(
            "Every ErrorCode implementation in the application is a public, top-level enum, so the catalog sees it")
    void everyImplementationIsDiscoverable() {
        // given
        List<JavaClass> implementations = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT).stream()
                        .filter(type -> type.isAssignableTo(ErrorCode.class) && !type.isInterface())
                        .toList();

        // when / then
        assertThat(implementations).isNotEmpty().allSatisfy(type -> {
            assertThat(type.isEnum()).as("%s is an enum", type.getName()).isTrue();
            assertThat(type.getModifiers())
                    .as("%s is public", type.getName())
                    .contains(com.tngtech.archunit.core.domain.JavaModifier.PUBLIC);
            assertThat(type.getEnclosingClass())
                    .as("%s is top-level", type.getName())
                    .isEmpty();
        });
        assertThat(ErrorCodeCatalog.enums()).hasSameSizeAs(implementations);
    }

    @Test
    @DisplayName("The rules catch a duplicate, an unprefixed, a badly named and an out-of-range code")
    void rulesCatchViolations() {
        // given
        List<Declared> declared = List.of(
                new Declared("user", GoodUserCodes.class),
                new Declared("user", BadUserCodes.class),
                new Declared("platform", PlatformLikeCodes.class));

        // when
        List<String> violations = violationsOf(declared);

        // then
        assertThat(violations)
                .anyMatch(message -> message.contains("USER_NOT_FOUND is declared more than once"))
                .anyMatch(message -> message.contains("EMAIL_TAKEN needs the prefix USER_"))
                .anyMatch(message -> message.contains("EMAIL_TAKEN has no description"))
                .anyMatch(message -> message.contains("user_lowercase is not UPPER_SNAKE"))
                .anyMatch(message -> message.contains("USER_TEAPOT has the non-error status 200"))
                .noneMatch(message -> message.contains("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("No code is exempt from the prefix rule: a code under another module's prefix is caught")
    void noCodeIsExempt() {
        // given
        List<Declared> declared =
                List.of(new Declared("identity", com.trinhthanh.marketplace.user.exception.UserErrorCode.class));

        // when
        List<String> violations = violationsOf(declared);

        // then
        assertThat(violations)
                .anyMatch(message -> message.contains("USER_ADDRESS_NOT_FOUND needs the prefix IDENTITY_"))
                .anyMatch(message -> message.contains("USER_ADDRESS_LIMIT_REACHED needs the prefix IDENTITY_"))
                .anyMatch(message -> message.contains("USER_ADDRESS_DEFAULT_CONFLICT needs the prefix IDENTITY_"));
    }
}
