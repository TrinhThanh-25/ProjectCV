package com.trinhthanh.marketplace.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Table;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every table an entity maps belongs to the module that owns the entity, as the ownership map in
 * {@code docs/standards/persistence.md} says. There is one schema, so nothing in the database enforces it.
 */
class TableOwnershipTest {

    private static final String ROOT = "com.trinhthanh.marketplace";
    private static final Path STANDARD = Path.of("docs/standards/persistence.md");
    private static final Pattern ROW = Pattern.compile("^\\| `(\\w+)` \\| (.+) \\|$");
    private static final Pattern NAME = Pattern.compile("`(\\w+)`");

    /** A table that an entity maps, with the module of the entity. */
    record TableUse(String module, String table, String mappedBy) {}

    /** The ownership map: module to the tables it owns. */
    static Map<String, Set<String>> readMap(List<String> lines) {
        Map<String, Set<String>> map = new HashMap<>();
        boolean inMap = false;
        for (String line : lines) {
            if (line.startsWith("### Table ownership map")) {
                inMap = true;
            } else if (inMap && line.startsWith("#")) {
                break;
            } else if (inMap) {
                Matcher row = ROW.matcher(line);
                if (row.matches()) {
                    Matcher names = NAME.matcher(row.group(2));
                    Set<String> tables = new TreeSet<>();
                    while (names.find()) {
                        tables.add(names.group(1));
                    }
                    map.put(row.group(1), tables);
                }
            }
        }
        return map;
    }

    /** What is wrong with the use: empty when the table is in the map under the entity's module. */
    static List<String> violationsOf(Map<String, Set<String>> map, List<TableUse> uses) {
        List<String> violations = new ArrayList<>();
        for (TableUse use : uses) {
            Set<String> owned = map.getOrDefault(use.module(), Set.of());
            if (!owned.contains(use.table())) {
                String owner = map.entrySet().stream()
                        .filter(entry -> entry.getValue().contains(use.table()))
                        .map(Map.Entry::getKey)
                        .findFirst()
                        .orElse(null);
                violations.add(use.mappedBy() + " maps table " + use.table()
                        + (owner == null ? ", which is not in the ownership map" : ", which " + owner + " owns"));
            }
        }
        return violations;
    }

    private static List<TableUse> tablesMappedByEntities() {
        List<TableUse> uses = new ArrayList<>();
        for (JavaClass type : new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT)) {
            if (type.getPackageName().length() <= ROOT.length()) {
                continue;
            }
            String rest = type.getPackageName().substring(ROOT.length() + 1);
            int dot = rest.indexOf('.');
            String module = dot < 0 ? rest : rest.substring(0, dot);
            type.tryGetAnnotationOfType(Table.class)
                    .ifPresent(table -> uses.add(new TableUse(module, table.name(), type.getName())));
            for (JavaField field : type.getFields()) {
                field.tryGetAnnotationOfType(CollectionTable.class)
                        .ifPresent(table ->
                                uses.add(new TableUse(module, table.name(), type.getName() + "." + field.getName())));
            }
        }
        return uses;
    }

    private static Map<String, Set<String>> ownershipMap() throws IOException {
        return readMap(Files.readAllLines(STANDARD));
    }

    @Test
    @DisplayName("Every @Table and @CollectionTable of an entity is in the ownership map, under the entity's module")
    void everyMappedTableIsOwnedByItsModule() throws IOException {
        // given
        List<TableUse> uses = tablesMappedByEntities();

        // when / then
        assertThat(uses).as("the entities are found").hasSizeGreaterThanOrEqualTo(10);
        assertThat(violationsOf(ownershipMap(), uses)).isEmpty();
    }

    @Test
    @DisplayName("The map is read from persistence.md: identity owns users, user owns addresses")
    void theMapIsRead() throws IOException {
        // when
        Map<String, Set<String>> map = ownershipMap();

        // then
        assertThat(map.get("identity")).contains("users", "user_roles", "sessions");
        assertThat(map.get("user")).containsExactly("addresses");
    }

    @Test
    @DisplayName("The rule catches a table that is missing from the map and a table that another module owns")
    void ruleCatchesViolations() throws IOException {
        // given
        List<TableUse> uses = List.of(
                new TableUse("media", "unlisted_things", "media.Thing"),
                new TableUse("user", "users", "user.StolenUserEntity"),
                new TableUse("identity", "users", "identity.User"));

        // when
        List<String> violations = violationsOf(ownershipMap(), uses);

        // then
        assertThat(violations)
                .containsExactly(
                        "media.Thing maps table unlisted_things, which is not in the ownership map",
                        "user.StolenUserEntity maps table users, which identity owns");
    }
}
