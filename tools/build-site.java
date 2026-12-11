import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Builds the p2 update site from the command line: the equivalent of "Build All" in the
 * Site Map tab of the update/site.xml editor. It finds the Eclipse RCP installation and
 * runs tools/build-site/build-site.xml in its headless Ant runner:
 *
 *   <eclipse> -nosplash --launcher.suppressErrors -application org.eclipse.ant.core.antRunner
 *       -data <workspace> -buildfile <buildfile> clean build
 *
 * Requires JDK 11 or later. Run it from the repository root or from the tools directory:
 *
 *   java tools/build-site.java
 *
 * Close the Eclipse IDE that has the same workspace open first.
 *
 * Keep this file ASCII-only: before JDK 18, "java File.java" reads the source
 * in the platform encoding, which is not UTF-8 on Korean Windows.
 */
public class BuildSite {

    // ---- Defaults. They are relative to the directory of this file (tools/). ----
    // A "*" stands for a directory or file name and must match exactly one entry.

    /** The Eclipse workspace, which is the repository root. */
    private static final String DEFAULT_WORKSPACE = "..";
    /** The Ant build file. */
    private static final String DEFAULT_BUILDFILE = "build-site/build-site.xml";
    /** The launcher of the Eclipse RCP installation, per operating system. */
    private static final String DEFAULT_ECLIPSE_MACOS = "../../*.app/Contents/MacOS/eclipse";
    private static final String DEFAULT_ECLIPSE_WINDOWS = "../../eclipse/eclipsec.exe";
    private static final String DEFAULT_ECLIPSE_LINUX = "../../eclipse/eclipse";
    /** The Ant targets to run when none is named on the command line. */
    private static final String[] DEFAULT_TARGETS = {"clean", "build"};

    private static final String USAGE = String.join(System.lineSeparator(),
            "Usage: java tools/build-site.java [options] [Ant arguments]",
            "  --os NAME          macos, windows or linux (default: the system this runs on)",
            "  --eclipse PATH     Eclipse launcher, or the .app directory on macOS",
            "                     (default: " + DEFAULT_ECLIPSE_MACOS + " on macOS,",
            "                     " + DEFAULT_ECLIPSE_WINDOWS + " on Windows,",
            "                     " + DEFAULT_ECLIPSE_LINUX + " on Linux)",
            "  --workspace DIR    Eclipse workspace that holds the plugin projects",
            "                     (default: " + DEFAULT_WORKSPACE + ")",
            "  --buildfile FILE   Ant build file (default: " + DEFAULT_BUILDFILE + ")",
            "  --dry-run          print the command without running it",
            "  -h, -H, --help     show this help",
            "The defaults are relative to the directory of build-site.java. A relative path given",
            "as an option is relative to the current directory. A * in a path must match one entry.",
            "Ant arguments are targets and -Dname=value properties, for example:",
            "  java tools/build-site.java build -Dsite.dir=/tmp/site",
            "When no target is named, the targets are: " + String.join(" ", DEFAULT_TARGETS));
    
    // Example command, run from the repository root:
    // - command without options: `java tools/build-site.java`
    // - command with options: `java tools/build-site.java --os macos --eclipse '../*.app/Contents/MacOS/eclipse' --workspace . --buildfile tools/build-site/build-site.xml build`
    //   A relative path given as an option is relative to the current directory, not to tools/.
    //   Quote a path that has a * in it, so that the shell passes it on unchanged.
    // When run without options in the 5.0 macOS repository, the following command is assembled and executed.
    // The repository root must be the Eclipse workspace for that. If the workspace is another
    // directory, name it with --workspace.
    //   ```
    //   /Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/Eclipse-rcp-2025-12.app/Contents/MacOS/eclipse \
    //       -nosplash --launcher.suppressErrors \
    //       -application org.eclipse.ant.core.antRunner \
    //       -data /Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/egovframe-eclipse-plugins \
    //       -buildfile /Users/EGOV-DEV/v5.0/04_RCP/eclipse-rcp-2025-12-for-macOS/egovframe-eclipse-plugins/tools/build-site/build-site.xml \
    //       clean build
    //   ```

    public static void main(String[] args) throws IOException, InterruptedException {
        String os = null;
        String eclipse = null;
        String workspace = null;
        String buildfile = null;
        boolean dryRun = false;
        List<String> antArgs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-h") || args[i].equals("-H") || args[i].equals("--help")) {
                System.out.println(USAGE);
                return;
            } else if (args[i].equals("--dry-run")) {
                dryRun = true;
            } else if (args[i].equals("--os") && i + 1 < args.length) {
                os = args[++i];
            } else if (args[i].equals("--eclipse") && i + 1 < args.length) {
                eclipse = args[++i];
            } else if (args[i].equals("--workspace") && i + 1 < args.length) {
                workspace = args[++i];
            } else if (args[i].equals("--buildfile") && i + 1 < args.length) {
                buildfile = args[++i];
            } else if (args[i].startsWith("--")) {
                fail(USAGE);
            } else {
                antArgs.add(args[i]);
            }
        }

        os = os == null ? detectOs() : normalizeOs(os);
        // Needed for the defaults only.
        Path toolsDir = eclipse == null || workspace == null || buildfile == null ? toolsDir() : null;
        Path currentDir = Paths.get("").toAbsolutePath();

        Path eclipsePath = eclipse == null
                ? resolve(toolsDir, defaultEclipse(os), "Eclipse launcher")
                : resolve(currentDir, eclipse, "Eclipse launcher");
        if (os.equals("macos") && Files.isDirectory(eclipsePath)
                && eclipsePath.getFileName().toString().endsWith(".app")) {
            eclipsePath = eclipsePath.resolve("Contents/MacOS/eclipse");
        }
        Path workspacePath = workspace == null
                ? resolve(toolsDir, DEFAULT_WORKSPACE, "Workspace")
                : resolve(currentDir, workspace, "Workspace");
        Path buildfilePath = buildfile == null
                ? resolve(toolsDir, DEFAULT_BUILDFILE, "Build file")
                : resolve(currentDir, buildfile, "Build file");

        if (!Files.isRegularFile(eclipsePath)) {
            fail("Eclipse launcher not found: " + eclipsePath + System.lineSeparator()
                    + "Name it with --eclipse, or check --os (now: " + os + ").");
        }
        if (!Files.isDirectory(workspacePath.resolve(".metadata"))) {
            fail("Not an Eclipse workspace (it has no .metadata directory): " + workspacePath
                    + System.lineSeparator() + "Name the workspace with --workspace.");
        }
        if (!Files.isRegularFile(buildfilePath)) {
            fail("Build file not found: " + buildfilePath);
        }

        boolean targetNamed = false;
        for (String arg : antArgs) {
            targetNamed |= !arg.startsWith("-");
        }
        if (!targetNamed) {
            for (String target : DEFAULT_TARGETS) {
                antArgs.add(target);
            }
        }

        List<String> command = new ArrayList<>();
        command.add(eclipsePath.toString());
        command.add("-nosplash");
        // Without this, a failed build opens an error dialog and never returns to the shell.
        command.add("--launcher.suppressErrors");
        command.add("-application");
        command.add("org.eclipse.ant.core.antRunner");
        command.add("-data");
        command.add(workspacePath.toString());
        command.add("-buildfile");
        command.add(buildfilePath.toString());
        command.addAll(antArgs);

        System.out.println("OS       : " + os);
        System.out.println("Command  : " + display(command));
        if (dryRun) {
            return;
        }
        System.out.flush();
        int exitCode = new ProcessBuilder(command).inheritIO().start().waitFor();
        if (exitCode != 0) {
            System.err.println("The build failed (exit code " + exitCode + ").");
        }
        System.exit(exitCode);
    }

    private static String detectOs() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        // "darwin" contains "win", so macOS is tested first.
        if (name.contains("mac") || name.contains("darwin")) {
            return "macos";
        }
        if (name.contains("win")) {
            return "windows";
        }
        return "linux";
    }

    private static String normalizeOs(String value) {
        String name = value.toLowerCase(Locale.ROOT);
        if (name.equals("macos") || name.equals("mac") || name.equals("osx") || name.equals("darwin")) {
            return "macos";
        }
        if (name.equals("windows") || name.equals("win")) {
            return "windows";
        }
        if (name.equals("linux")) {
            return "linux";
        }
        fail("Invalid --os (expected macos, windows or linux): " + value);
        return null;
    }

    private static String defaultEclipse(String os) {
        if (os.equals("macos")) {
            return DEFAULT_ECLIPSE_MACOS;
        }
        return os.equals("windows") ? DEFAULT_ECLIPSE_WINDOWS : DEFAULT_ECLIPSE_LINUX;
    }

    /** The directory of this source file. */
    private static Path toolsDir() {
        try {
            // JDK 17 and later report the source file as the code source.
            CodeSource source = BuildSite.class.getProtectionDomain().getCodeSource();
            if (source != null && source.getLocation() != null
                    && "file".equals(source.getLocation().getProtocol())) {
                Path file = Paths.get(source.getLocation().toURI());
                if (Files.isRegularFile(file)) {
                    return file.toAbsolutePath().normalize().getParent();
                }
            }
        } catch (Exception e) {
            // Fall back to the current directory below.
        }
        for (String candidate : new String[] {"", "tools"}) {
            Path dir = Paths.get(candidate).toAbsolutePath().normalize();
            if (Files.isRegularFile(dir.resolve("build-site.java"))) {
                return dir;
            }
        }
        fail("Cannot tell where build-site.java is, so the default paths are unknown. Run it from"
                + " the repository root or from the tools directory, use JDK 17 or later, or name"
                + " all of --eclipse, --workspace and --buildfile.");
        return null;
    }

    /** Resolves a path against a base directory. A "*" in a name must match exactly one entry. */
    private static Path resolve(Path base, String text, String what) throws IOException {
        if (text.indexOf('*') < 0) {
            return base.resolve(text).toAbsolutePath().normalize();
        }
        String separators = File.separatorChar == '\\' ? "[/\\\\]" : "/";
        int wildcard = text.indexOf('*');
        int start = wildcard;
        while (start > 0 && !text.substring(start - 1, start).matches(separators)) {
            start--;
        }
        Path current = start == 0 ? base : base.resolve(text.substring(0, start));
        current = current.toAbsolutePath().normalize();
        for (String part : text.substring(start).split(separators)) {
            if (part.isEmpty()) {
                continue;
            }
            if (part.indexOf('*') < 0) {
                current = current.resolve(part);
                continue;
            }
            TreeSet<Path> matches = new TreeSet<>();
            if (Files.isDirectory(current)) {
                try (DirectoryStream<Path> entries = Files.newDirectoryStream(current, part)) {
                    for (Path entry : entries) {
                        matches.add(entry);
                    }
                }
            }
            if (matches.isEmpty()) {
                fail(what + " not found: nothing matches " + part + " in " + current
                        + System.lineSeparator() + "Name the path with an option. See --help.");
            }
            if (matches.size() > 1) {
                fail(what + ": more than one entry matches " + part + " in " + current + ": "
                        + matches + System.lineSeparator()
                        + "Name the path with an option. See --help.");
            }
            current = matches.first();
        }
        return current.normalize();
    }

    private static String display(List<String> command) {
        StringBuilder text = new StringBuilder();
        for (String arg : command) {
            if (text.length() > 0) {
                text.append(' ');
            }
            text.append(arg.matches("[\\w@%+=:,./\\\\-]+") ? arg : '"' + arg + '"');
        }
        return text.toString();
    }

    private static void fail(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
