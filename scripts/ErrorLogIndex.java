import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Regenerates the index table at the end of docs/error-log/README.md from each entry's header
 * (docs/error-log/README.md#planned). Run from the repository root with JDK 25:
 *
 * <pre>
 * java scripts/ErrorLogIndex.java          rewrite the index
 * java scripts/ErrorLogIndex.java --check  exit 1 when the index is out of date
 * </pre>
 */
public class ErrorLogIndex {

    private static final Path DIRECTORY = Path.of("docs/error-log");
    private static final Path README = DIRECTORY.resolve("README.md");
    private static final String TABLE_START = "| No. | Date |";
    private static final Pattern ENTRY = Pattern.compile("(\\d{4}-.+|\\d{8}-\\d{4}-.+)\\.md");
    private static final Pattern TITLE = Pattern.compile("^#\\s+(?:\\d{4}\\s+—\\s+)?(.+)$");

    public static void main(String[] args) throws IOException {
        boolean check = args.length > 0 && args[0].equals("--check");
        String readme = Files.readString(README, StandardCharsets.UTF_8);
        int at = readme.indexOf(TABLE_START);
        if (at < 0) {
            throw new IllegalStateException(README + " has no index table starting \"" + TABLE_START + "\"");
        }
        String updated = readme.substring(0, at) + table();
        if (check) {
            if (!updated.equals(readme)) {
                System.err.println("docs/error-log/README.md index is out of date. Run: java scripts/ErrorLogIndex.java");
                System.exit(1);
            }
            return;
        }
        Files.writeString(README, updated, StandardCharsets.UTF_8);
    }

    private static String table() throws IOException {
        List<Path> entries = new ArrayList<>();
        try (Stream<Path> files = Files.list(DIRECTORY)) {
            files.filter(file -> ENTRY.matcher(file.getFileName().toString()).matches())
                    .sorted()
                    .forEach(entries::add);
        }
        StringBuilder out = new StringBuilder("| No. | Date | Title | Module | Severity | Status |\n|---|---|---|---|---|---|\n");
        for (Path entry : entries) {
            String name = entry.getFileName().toString();
            String slug = name.substring(0, name.length() - ".md".length());
            String label = slug.matches("\\d{4}-.+") ? slug.substring(0, 4) : slug;
            List<String> lines = Files.readAllLines(entry, StandardCharsets.UTF_8);
            Matcher title = TITLE.matcher(lines.get(0));
            if (!title.matches()) {
                throw new IllegalStateException(name + ": the first line must be a # title");
            }
            String date = field(lines, name, "Date/time found").substring(0, 10);
            String module = field(lines, name, "Module / feature").split(" / ")[0].strip();
            String severity = field(lines, name, "Severity").split("[ (]")[0];
            String status = field(lines, name, "Status").split("[ (]")[0];
            out.append("| [%s](%s) | %s | %s | %s | %s | %s |%n"
                    .formatted(label, name, date, title.group(1).strip(), module, severity, status));
        }
        return out.toString();
    }

    private static String field(List<String> lines, String file, String label) {
        String prefix = "- **" + label + ":**";
        return lines.stream()
                .filter(line -> line.startsWith(prefix))
                .map(line -> line.substring(prefix.length()).strip())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(file + ": missing the \"" + label + "\" line"));
    }
}
