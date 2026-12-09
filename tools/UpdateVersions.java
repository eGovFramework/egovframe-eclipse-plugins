import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Updates the versions of all egovframework.* plugins and features at once.
 * Requires JDK 11 or later. Run from the repository root:
 *
 *   java tools/UpdateVersions.java --version 4.3.3 [--jre JavaSE-17] [--dry-run]
 *
 * Keep this file ASCII-only: before JDK 18, "java File.java" reads the source
 * in the platform encoding, which is not UTF-8 on Korean Windows.
 */
public class UpdateVersions {

    private static final String USAGE = String.join(System.lineSeparator(),
            "Usage: java tools/UpdateVersions.java [--version X.Y.Z] [--jre JavaSE-N] [--dry-run]",
            "  --version X.Y.Z   set plugin/feature versions and egovframework.* dependency versions",
            "  --jre JavaSE-N    set Bundle-RequiredExecutionEnvironment (JavaSE-1.8 is left as is)",
            "  --dry-run         show the changes without writing any file",
            "  -h, -H, --help    show this help",
            "At least one of --version and --jre is required.");

    /** Maps every byte to one char and back, so untouched content stays byte-identical. */
    private static final Charset LOSSLESS = StandardCharsets.ISO_8859_1;

    private static final Pattern BUNDLE_VERSION =
            Pattern.compile("(?m)^(Bundle-Version:[ ]*)([^\\r\\n]*)");
    private static final Pattern JRE =
            Pattern.compile("(?m)^(Bundle-RequiredExecutionEnvironment:[ ]*)([^\\r\\n]*)");
    /** The header line and its continuation lines, which start with a space. */
    private static final Pattern REQUIRE_BUNDLE =
            Pattern.compile("(?m)^Require-Bundle:[^\\r\\n]*(?:\\r?\\n [^\\r\\n]*)*");
    private static final Pattern REQUIRED_EGOV_BUNDLE = Pattern.compile(
            "((?<![\\w.])egovframework\\.[\\w.-]+(?:;(?!bundle-version)[^,;]+)*;bundle-version=\")([^\"]*)");

    /** Comments are matched first so that tags inside them are skipped. */
    private static final Pattern XML_TAG =
            Pattern.compile("<!--.*?-->|<(feature|plugin|import)\\b[^>]*>", Pattern.DOTALL);
    private static final Pattern VERSION_ATTR = Pattern.compile("(\\sversion\\s*=\\s*\")([^\"]*)");
    private static final Pattern EGOV_ID = Pattern.compile("\\sid\\s*=\\s*\"egovframework\\.");
    private static final Pattern EGOV_PLUGIN = Pattern.compile("\\splugin\\s*=\\s*\"egovframework\\.");

    private static final List<String> changes = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        String version = null;
        String jre = null;
        boolean dryRun = false;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-h") || args[i].equals("-H") || args[i].equals("--help")) {
                System.out.println(USAGE);
                return;
            } else if (args[i].equals("--dry-run")) {
                dryRun = true;
            } else if (args[i].equals("--version") && i + 1 < args.length) {
                version = args[++i];
            } else if (args[i].equals("--jre") && i + 1 < args.length) {
                jre = args[++i];
            } else {
                fail(USAGE);
            }
        }
        if (version == null && jre == null) {
            fail(USAGE);
        }
        if (version != null && !version.matches("\\d+\\.\\d+\\.\\d+")) {
            fail("Invalid --version (expected X.Y.Z without .qualifier): " + version);
        }
        if (jre != null && !jre.matches("JavaSE-(1\\.8|\\d+)")) {
            fail("Invalid --jre (expected e.g. JavaSE-17): " + jre);
        }
        if (!Files.isDirectory(Paths.get("egovframework.dev.imp.core"))) {
            fail("Run this from the repository root.");
        }

        // Compute every result before writing, so an error leaves all files untouched.
        Map<Path, String> results = new LinkedHashMap<>();
        for (Path project : projects()) {
            Path manifest = project.resolve("META-INF").resolve("MANIFEST.MF");
            if (Files.isRegularFile(manifest)) {
                String text = read(manifest);
                // Skip manifests that do not describe an OSGi bundle.
                if (Pattern.compile("(?m)^Bundle-SymbolicName:").matcher(text).find()) {
                    process(results, manifest, text, updateManifest(manifest, text, version, jre));
                }
            }
            Path feature = project.resolve("feature.xml");
            if (version != null && Files.isRegularFile(feature)) {
                String text = read(feature);
                process(results, feature, text, updateFeature(feature, text, version));
            }
        }

        if (!dryRun) {
            for (Map.Entry<Path, String> e : results.entrySet()) {
                Files.write(e.getKey(), e.getValue().getBytes(LOSSLESS));
            }
        }
        System.out.printf("%s%d change(s) in %d file(s).%n",
                dryRun ? "[dry-run] " : "", changes.size(), results.size());
    }

    private static TreeSet<Path> projects() throws IOException {
        TreeSet<Path> projects = new TreeSet<>();
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(Paths.get(""), "egovframework.*")) {
            for (Path dir : dirs) {
                projects.add(dir);
            }
        }
        return projects;
    }

    private static void process(Map<Path, String> results, Path file, String before, String after) {
        if (!before.equals(after)) {
            results.put(file, after);
        }
    }

    private static String updateManifest(Path file, String text, String version, String jre) {
        if (version != null) {
            if (!BUNDLE_VERSION.matcher(text).find()) {
                fail(file + ": Bundle-Version not found. No file was changed.");
            }
            text = replace(file, "Bundle-Version", BUNDLE_VERSION, text, version + ".qualifier");

            Matcher m = REQUIRE_BUNDLE.matcher(text);
            if (m.find()) {
                String block = m.group();
                // An entry folded in the middle of a name or value cannot be edited in place.
                String unfolded = block.replaceAll("\\r?\\n ", "");
                if (count(block) != count(unfolded)) {
                    fail(file + ": a Require-Bundle entry is split across lines;"
                            + " put each entry on its own line. No file was changed.");
                }
                text = text.substring(0, m.start())
                        + replace(file, "Require-Bundle", REQUIRED_EGOV_BUNDLE, block, version)
                        + text.substring(m.end());
            }
        }
        if (jre != null) {
            Matcher m = JRE.matcher(text);
            if (m.find() && m.group(2).trim().equals("JavaSE-1.8")) {
                System.out.println(file + ": kept JavaSE-1.8");
            } else {
                text = replace(file, "Bundle-RequiredExecutionEnvironment", JRE, text, jre);
            }
        }
        return text;
    }

    private static int count(String block) {
        return (int) REQUIRED_EGOV_BUNDLE.matcher(block).results().count();
    }

    private static String updateFeature(Path file, String text, String version) {
        Matcher m = XML_TAG.matcher(text);
        StringBuilder out = new StringBuilder();
        int last = 0;
        boolean featureFound = false;
        while (m.find()) {
            String tag = m.group();
            String name = m.group(1);
            String updated = tag;
            if ("feature".equals(name)) {
                featureFound = VERSION_ATTR.matcher(tag).find();
                updated = replace(file, "<feature>", VERSION_ATTR, tag, version + ".qualifier");
            } else if ("plugin".equals(name) && EGOV_ID.matcher(tag).find()) {
                updated = replace(file, "<plugin>", VERSION_ATTR, tag, version + ".qualifier");
            } else if ("import".equals(name) && EGOV_PLUGIN.matcher(tag).find()) {
                updated = replace(file, "<import>", VERSION_ATTR, tag, version);
            }
            out.append(text, last, m.start()).append(updated);
            last = m.end();
        }
        if (!featureFound) {
            fail(file + ": <feature version> not found. No file was changed.");
        }
        return out.append(text.substring(last)).toString();
    }

    /** Replaces group 2 of every match with the value, keeping group 1. */
    private static String replace(Path file, String label, Pattern pattern, String text, String value) {
        return pattern.matcher(text).replaceAll(r -> {
            if (!r.group(2).equals(value)) {
                String change = file + ": " + label + " " + r.group(2) + " -> " + value;
                changes.add(change);
                System.out.println(change);
            }
            return Matcher.quoteReplacement(r.group(1) + value);
        });
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), LOSSLESS);
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
