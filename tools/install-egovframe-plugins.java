import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/**
 * Builds the eGovFrame IDE package of one platform from the command line:
 *
 *   java tools/install-egovframe-plugins.java <platform>
 *
 * <platform> is macos, linux or windows: the platform of the package, not the system this
 * runs on. With <version> = the Bundle-Version of the plug-in sources (4.3.2) and <base> =
 * /Users/EGOV-DEV/v<major>.<minor>, it
 *
 *   1. copies the Eclipse and its workspace from <base>/01-eclipse/<platform directory>
 *      into a new directory <base>/06-egovframe-eclipse/<platform directory>/<version>/vNN,
 *      where NN is one more than the highest vNN that is there. 01-eclipse is only read.
 *   2. installs the eGovFrame features into that copy, the way "Help > Install New
 *      Software" does: another Eclipse, the "runner", runs the p2 director, so that the
 *      features are recorded in the p2 profile of the copy:
 *
 *        <runner> -nosplash --launcher.suppressErrors -data <temporary directory>
 *            -application org.eclipse.equinox.p2.director
 *            -destination <copy> -profile <profile>
 *            -repository <repository> -installIU <feature>.feature.group/<version>,...
 *
 *   3. removes from the copy what running an Eclipse leaves behind (caches, logs, lock files
 *      and the data of the internal browser).
 *   4. sets the recent workspaces of the copy of the Eclipse (General > Startup and Shutdown >
 *      Workspaces): one entry for Windows, WINDOWS_RECENT_WORKSPACE below, and none for macOS
 *      and Linux. The source has the workspaces of the systems that it was prepared on.
 *   5. makes the copy of the workspace open in the eGovFrame perspective: it removes the saved
 *      layout of the workbench and names the perspective in the preferences of the workspace.
 *   6. clears the JREs that the copy of the workspace knows (Java > Installed JREs), which are
 *      the ones of the system that the source was prepared on. The first start registers the
 *      JRE of the Eclipse as the default again and detects the JREs of the system it runs on.
 *   7. packs the copy into vNN/eGovFrameDev-<version>-<platform directory>.tar.gz (Linux)
 *      or .zip (macOS, Windows) and removes the copy, so that vNN holds the archive only.
 *
 * The features are the ones listed in update/site.xml. Each is installed in the newest version
 * that the repository has. Unless --repository names one, the repository is the zip file with
 * the highest vNN in <base>/05-egovframe-plugins/eclipse-<release>/<version>, where <release>
 * is the release of the Eclipse to pack, such as 2024-09. Requires JDK 11 or later, and the
 * tar and zip commands. Run it from the repository root or from the tools directory.
 * install-egovframe-plugins/README.md has the commands for this branch.
 *
 * Keep this file ASCII-only: before JDK 18, "java File.java" reads the source
 * in the platform encoding, which is not UTF-8 on Korean Windows.
 */
public class InstallEgovframePlugins {

    // ---- Defaults. They are relative to the directory of this file (tools/). ----
    // A "*" stands for a directory or file name and must match exactly one entry.

    /** The site map that lists the features to install. */
    private static final String SITE_XML = "../update/site.xml";
    /** The manifest whose Bundle-Version is the version of the plug-in sources. */
    private static final String VERSION_MANIFEST = "../egovframework.dev.imp.core/META-INF/MANIFEST.MF";
    /** The launcher of the Eclipse that runs the p2 director, per operating system. */
    private static final String DEFAULT_ECLIPSE_MACOS = "../../*.app/Contents/MacOS/eclipse";
    private static final String DEFAULT_ECLIPSE_WINDOWS = "../../eclipse/eclipsec.exe";
    private static final String DEFAULT_ECLIPSE_LINUX = "../../eclipse/eclipse";

    // ---- The directories of the packages. ----
    // {major}, {minor} and {version} come from the Bundle-Version of the plug-in sources,
    // {platform} is the platform directory: macOS-AArch64, Linux-64bit or Windows-64bit.

    /** The directory that holds SOURCE_DIRECTORY, REPOSITORY_DIRECTORY and PACKAGE_DIRECTORY. */
    private static final String DEFAULT_BASE = "/Users/EGOV-DEV/v{major}.{minor}";
    /** The Eclipse installations to copy, under the base directory. This script only reads it. */
    private static final String SOURCE_DIRECTORY = "01-eclipse";
    /**
     * The update sites to install from, under the base directory, as zip files:
     * eclipse-<release>/<version>/<name>-vNN.zip. {release} is the release of the Eclipse to pack.
     * The file with the highest NN is the default of --repository. This script only reads it.
     */
    private static final String REPOSITORY_DIRECTORY = "05-egovframe-plugins";
    private static final String REPOSITORY_VERSIONS = "eclipse-{release}/{version}";
    /** The packages, under the base directory: <platform directory>/<version>/vNN/<archive>. */
    private static final String PACKAGE_DIRECTORY = "06-egovframe-eclipse";
    /** The name of the product: of its directory or .app in the source, and of the archive. */
    private static final String PRODUCT_NAME = "eGovFrameDev-{version}-{platform}";
    /** The workspace that is packed next to the Eclipse. */
    private static final String WORKSPACE_NAME = "workspace-egov";

    /**
     * What running an Eclipse leaves behind, relative to the Eclipse and to the workspace:
     * caches that the next start builds again, logs, lock files and the data of the internal
     * browser, which may hold what was visited and signed in to. They are removed from the
     * copy before it is packed, as they are not in the packages that were built by hand.
     * A "*" is allowed in the last name.
     */
    private static final String[] ECLIPSE_LEFTOVERS = {
        "configuration/org.eclipse.osgi",
        "configuration/org.eclipse.core.runtime",
        "configuration/org.eclipse.epp.mpc.ui",
        "configuration/*.log",
    };
    private static final String[] WORKSPACE_LEFTOVERS = {
        ".metadata/.lock",
        // Written since Eclipse 2025-06: the user, host and process that held the lock.
        ".metadata/.lock_info",
        ".metadata/.log",
        // The profile of the internal browser on Windows (WebView2): history, cookies, logins.
        ".metadata/.plugins/org.eclipse.swt/EBWebView",
    };

    /** The preferences of org.eclipse.ui.ide of an Eclipse, relative to it. */
    private static final String IDE_PREFERENCES = "configuration/.settings/org.eclipse.ui.ide.prefs";
    /** The preference that lists the recent workspaces, the first of which the launcher offers. */
    private static final String RECENT_WORKSPACES_KEY = "RECENT_WORKSPACES";
    /**
     * The one recent workspace of the Windows package, where {product} is PRODUCT_NAME: the
     * place of the workspace when the package is unpacked into a directory of its name on C:.
     * The packages of macOS and Linux have no recent workspace.
     */
    private static final String WINDOWS_RECENT_WORKSPACE = "C:\\{product}\\" + WORKSPACE_NAME;

    /** The perspective that the packed workspace opens in: the one of egovframework.dev.imp.core. */
    private static final String PERSPECTIVE_ID = "egovframework.dev.imp.core.perspectives.egovperspective";
    /** The saved layout of the workbench, relative to the workspace. It names the open perspective. */
    private static final String WORKBENCH_LAYOUT = ".metadata/.plugins/org.eclipse.e4.workbench/workbench.xmi";
    /** The preferences of org.eclipse.ui, relative to the workspace. */
    private static final String UI_PREFERENCES =
            ".metadata/.plugins/org.eclipse.core.runtime/.settings/org.eclipse.ui.prefs";
    /** The preference that names the perspective of a workbench that has no saved layout. */
    private static final String PERSPECTIVE_KEY = "defaultPerspectiveId";

    /** The preferences of org.eclipse.jdt.launching, relative to the workspace. */
    private static final String JRE_PREFERENCES =
            ".metadata/.plugins/org.eclipse.core.runtime/.settings/org.eclipse.jdt.launching.prefs";
    /** The preference that lists the installed JREs and names the default one. */
    private static final String[] JRE_KEYS = {
        "org.eclipse.jdt.launching.PREF_VM_XML",
    };
    /** What JDT has read from the JREs it has seen, relative to the workspace: it is built again. */
    private static final String JRE_CACHE = ".metadata/.plugins/org.eclipse.jdt.launching";
    /** The preferences of org.eclipse.jdt.core, relative to the workspace. */
    private static final String JDT_PREFERENCES =
            ".metadata/.plugins/org.eclipse.core.runtime/.settings/org.eclipse.jdt.core.prefs";
    /** The classpath variables that hold paths of the default JRE. JDT sets them again. */
    private static final String[] JDT_JRE_KEYS = {
        "org.eclipse.jdt.core.classpathVariable.JRE_LIB",
        "org.eclipse.jdt.core.classpathVariable.JRE_SRC",
        "org.eclipse.jdt.core.classpathVariable.JRE_SRCROOT",
    };

    /**
     * The text files that p2 rewrites in the Eclipse, relative to it. p2 writes them with
     * the line separator of the system it runs on, so they are converted to the line
     * separator of the platform of the package afterwards.
     */
    private static final String[] REWRITTEN_FILES = {
        "eclipse.ini",
        "artifacts.xml",
        "configuration/config.ini",
        "configuration/org.eclipse.equinox.simpleconfigurator/bundles.info",
        "configuration/org.eclipse.update/platform.xml",
    };

    private static final String USAGE = String.join(System.lineSeparator(),
            "Usage: java tools/install-egovframe-plugins.java <platform> [options]",
            "  <platform>         macos, linux or windows: the platform of the package to build,",
            "                     which need not be the system this runs on",
            "  --repository PATH  p2 repository to install from: a directory, a zip file or a URL",
            "                     (default: the zip file with the highest vNN in <base>/",
            "                     " + REPOSITORY_DIRECTORY + "/" + REPOSITORY_VERSIONS + ", where {release}",
            "                     is the release of the Eclipse to pack, such as 2024-09)",
            "  --eclipse PATH     launcher of the Eclipse that runs the installation, or its .app",
            "                     directory on macOS; it must run on this system",
            "                     (default: " + DEFAULT_ECLIPSE_MACOS + " on macOS,",
            "                     " + DEFAULT_ECLIPSE_WINDOWS + " on Windows,",
            "                     " + DEFAULT_ECLIPSE_LINUX + " on Linux)",
            "  --base DIR         directory that holds " + SOURCE_DIRECTORY + ", " + REPOSITORY_DIRECTORY,
            "                     and " + PACKAGE_DIRECTORY,
            "                     (default: " + DEFAULT_BASE + ")",
            "  --profile ID       p2 profile of the Eclipse",
            "                     (default: eclipse.p2.profile in its configuration/config.ini)",
            "  --dry-run          print what would be done, without doing it",
            "  -h, -H, --help     show this help",
            "It copies <base>/" + SOURCE_DIRECTORY + "/<platform directory>/... into the new directory",
            "<base>/" + PACKAGE_DIRECTORY + "/<platform directory>/<version>/vNN, installs the features that",
            SITE_XML + " lists into the copy, removes the caches, logs, lock files and",
            "browser data that running an Eclipse leaves behind, sets the recent workspaces of the Eclipse",
            "(one for Windows, none for macOS and Linux), makes the workspace open in the",
            "eGovFrame perspective, clears the installed JREs of the workspace, and packs the copy",
            "into an archive there.",
            "<base>/" + SOURCE_DIRECTORY + " is only read. The version is the Bundle-Version in",
            VERSION_MANIFEST + ".",
            "The default of --eclipse is relative to the directory of",
            "install-egovframe-plugins.java. A relative path given on the command line is relative to",
            "the current directory. A * in a path must match one entry. Examples:",
            "  java tools/install-egovframe-plugins.java macos",
            "  java tools/install-egovframe-plugins.java windows --repository site.zip --dry-run",
            "tools/install-egovframe-plugins/README.md has the commands for this branch.");

    // Example for the 4.3.x branch (version 4.3.2), run from the root of the repository whose
    // Eclipse RCP has the version of the Eclipse to pack (the default --eclipse is that RCP):
    //   4.3 macOS repository (Eclipse 2024-09):
    //     java tools/install-egovframe-plugins.java macos
    //       reads  /Users/EGOV-DEV/v4.3/01-eclipse/macOS-AArch64/eGovFrameDev-4.3.2-macOS-AArch64.app
    //              /Users/EGOV-DEV/v4.3/01-eclipse/macOS-AArch64/workspace-egov
    //       writes /Users/EGOV-DEV/v4.3/06-egovframe-eclipse/macOS-AArch64/4.3.2/vNN/eGovFrameDev-4.3.2-macOS-AArch64.zip
    //   4.3 Windows-Linux repository (Eclipse 2024-03):
    //     java tools/install-egovframe-plugins.java linux
    //       reads  /Users/EGOV-DEV/v4.3/01-eclipse/Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/eclipse
    //              /Users/EGOV-DEV/v4.3/01-eclipse/Linux-64bit/eGovFrameDev-4.3.2-Linux-64bit/workspace-egov
    //       writes /Users/EGOV-DEV/v4.3/06-egovframe-eclipse/Linux-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Linux-64bit.tar.gz
    //     java tools/install-egovframe-plugins.java windows
    //       reads  /Users/EGOV-DEV/v4.3/01-eclipse/Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/eclipse
    //              /Users/EGOV-DEV/v4.3/01-eclipse/Windows-64bit/eGovFrameDev-4.3.2-Windows-64bit/workspace-egov
    //       writes /Users/EGOV-DEV/v4.3/06-egovframe-eclipse/Windows-64bit/4.3.2/vNN/eGovFrameDev-4.3.2-Windows-64bit.zip
    // Use a runner of the same Eclipse version as the Eclipse to pack, and a repository that
    // was built for that version.

    /** The directory that this run created and has not finished: it is removed when the run fails. */
    private static volatile Path unfinished;

    public static void main(String[] args) throws IOException, InterruptedException {
        String eclipse = null;
        String repository = null;
        String profile = null;
        String base = null;
        boolean dryRun = false;
        List<String> positional = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-h") || args[i].equals("-H") || args[i].equals("--help")) {
                System.out.println(USAGE);
                return;
            } else if (args[i].equals("--dry-run")) {
                dryRun = true;
            } else if (args[i].equals("--eclipse") && i + 1 < args.length) {
                eclipse = args[++i];
            } else if (args[i].equals("--repository") && i + 1 < args.length) {
                repository = args[++i];
            } else if (args[i].equals("--profile") && i + 1 < args.length) {
                profile = args[++i];
            } else if (args[i].equals("--base") && i + 1 < args.length) {
                base = args[++i];
            } else if (args[i].startsWith("-")) {
                fail(USAGE);
            } else {
                positional.add(args[i]);
            }
        }
        if (positional.size() != 1) {
            fail(USAGE);
        }

        String platform = normalizePlatform(positional.get(0));
        String platformDirectory = platformDirectory(platform);
        String hostOs = detectOs();
        Path toolsDir = toolsDir();
        Path currentDir = Paths.get("").toAbsolutePath();

        // ---- The version of the plug-in sources ----
        Path manifest = toolsDir.resolve(VERSION_MANIFEST).normalize();
        int[] sourceVersion = sourceVersion(manifest);
        String majorVersion = String.valueOf(sourceVersion[0]);
        String minorVersion = String.valueOf(sourceVersion[1]);
        String patchVersion = String.valueOf(sourceVersion[2]);
        String version = majorVersion + "." + minorVersion + "." + patchVersion;

        // ---- The directories ----
        Path basePath = base == null
                ? Paths.get(DEFAULT_BASE.replace("{major}", majorVersion).replace("{minor}", minorVersion))
                : currentDir.resolve(base).normalize();
        String product = PRODUCT_NAME.replace("{version}", version).replace("{platform}", platformDirectory);

        // What to copy. macOS has the .app and the workspace in the platform directory itself.
        Path sourceRoot = basePath.resolve(SOURCE_DIRECTORY);
        Path sourceDir = platform.equals("macos") ? sourceRoot.resolve(platformDirectory)
                : sourceRoot.resolve(platformDirectory).resolve(product);
        String eclipseItem = platform.equals("macos") ? product + ".app" : "eclipse";
        String eclipseHome = platform.equals("macos") ? eclipseItem + "/Contents/Eclipse" : eclipseItem;
        List<String> items = Arrays.asList(eclipseItem, WORKSPACE_NAME);
        for (String item : items) {
            if (!Files.isDirectory(sourceDir.resolve(item))) {
                fail("Not found: " + sourceDir.resolve(item) + System.lineSeparator()
                        + "The version " + version + " is the Bundle-Version in " + manifest
                        + ". Name the base directory with --base (now: " + basePath + ").");
            }
        }
        Path sourceEclipse = sourceDir.resolve(eclipseHome);
        if (!Files.isRegularFile(sourceEclipse.resolve("configuration/config.ini"))) {
            fail("Not an Eclipse installation (no configuration/config.ini): " + sourceEclipse);
        }
        Path sourceLauncher = eclipseLauncher(platform, sourceEclipse);
        if (!Files.isRegularFile(sourceLauncher)) {
            fail("Not a " + platform + " Eclipse (" + sourceLauncher + " does not exist): " + sourceEclipse);
        }
        if (profile == null) {
            Properties config = new Properties();
            try (InputStream in = Files.newInputStream(sourceEclipse.resolve("configuration/config.ini"))) {
                config.load(in);
            }
            profile = config.getProperty("eclipse.p2.profile");
            if (profile == null || profile.trim().isEmpty()) {
                fail("No eclipse.p2.profile in " + sourceEclipse.resolve("configuration/config.ini")
                        + System.lineSeparator() + "Name the p2 profile with --profile.");
            }
            profile = profile.trim();
        }
        // Without this check the director would create a new profile for the system it runs on.
        Path profileDir = sourceEclipse.resolve("p2/org.eclipse.equinox.p2.engine/profileRegistry")
                .resolve(profile + ".profile");
        if (!Files.isDirectory(profileDir)) {
            fail("The Eclipse has no p2 profile " + profile + " (" + profileDir + " does not exist).");
        }

        // Where the package goes: the directory of the highest patch version that is there,
        // and in it a new directory, one more than the highest vNN.
        Path packageRoot = basePath.resolve(PACKAGE_DIRECTORY).resolve(platformDirectory);
        Path versionDir = versionDirectory(packageRoot, sourceVersion[0], sourceVersion[1], version);
        Path buildDir = versionDir.resolve(nextBuildName(versionDir));
        String extension = platform.equals("linux") ? ".tar.gz" : ".zip";
        Path archive = buildDir.resolve(product + extension);
        Path stagedEclipse = buildDir.resolve(eclipseHome);
        if (realPath(buildDir).startsWith(realPath(sourceRoot))) {
            fail("The package directory " + buildDir + " is inside " + sourceRoot + ", which is only read.");
        }
        List<String> archiveCommand = archiveCommand(hostOs, platform, archive, items);

        // ---- The Eclipse that runs the p2 director ----
        Path launcher = eclipse == null
                ? resolve(toolsDir, defaultEclipse(hostOs), "Eclipse launcher")
                : resolve(currentDir, eclipse, "Eclipse launcher");
        if (hostOs.equals("macos") && Files.isDirectory(launcher)
                && launcher.getFileName().toString().endsWith(".app")) {
            launcher = launcher.resolve("Contents/MacOS/eclipse");
        }
        if (!Files.isRegularFile(launcher)) {
            fail("Eclipse launcher not found: " + launcher + System.lineSeparator()
                    + "Name an Eclipse that runs on this system (" + hostOs + ") with --eclipse.");
        }
        if (realPath(launcher).startsWith(realPath(sourceRoot))) {
            // An Eclipse that runs writes to its own configuration directory.
            fail("The Eclipse that runs the installation is inside " + sourceRoot
                    + ", which is only read: " + launcher + System.lineSeparator()
                    + "Name another one with --eclipse.");
        }

        // ---- The features and the repository ----
        Path siteXml = toolsDir.resolve(SITE_XML).normalize();
        TreeSet<String> features = featureUnits(siteXml);
        String repositoryUri;
        Path defaultRepository = null;
        if (repository == null) {
            // The update site that was built for the release of the Eclipse to pack.
            String release = eclipseRelease(sourceEclipse);
            defaultRepository = newestRepository(basePath.resolve(REPOSITORY_DIRECTORY).resolve(
                    REPOSITORY_VERSIONS.replace("{release}", release).replace("{version}", version)));
            repositoryUri = repositoryUri(defaultRepository.toString(), currentDir);
        } else {
            repositoryUri = repositoryUri(repository, currentDir);
        }

        System.out.println("Platform    : " + platform + " (" + platformDirectory + ")");
        System.out.println("Version     : " + version + " (" + manifest + ")");
        System.out.println("Source      : " + sourceDir + " (only read)");
        System.out.println("              " + String.join(", ", items));
        System.out.println("Package     : " + archive);
        if (!versionDir.getFileName().toString().equals(version)) {
            System.out.println("              Note: the highest version directory is "
                    + versionDir.getFileName() + ", not " + version + ".");
        }
        System.out.println("Profile     : " + profile);
        System.out.println("Repository  : " + repositoryUri);
        if (defaultRepository != null) {
            // The URI escapes the letters that are not ASCII, so the file is named again.
            System.out.println("              " + defaultRepository.getFileName() + ", the highest vNN in "
                    + defaultRepository.getParent());
        }
        System.out.println("Features    : " + features.size() + " (" + siteXml + ")");

        // Only Windows has a place where a package is unpacked as a rule.
        String recentWorkspace = platform.equals("windows")
                ? WINDOWS_RECENT_WORKSPACE.replace("{product}", product) : "";
        String recentWorkspaces = recentWorkspace.isEmpty() ? "none" : recentWorkspace;

        if (dryRun) {
            List<String> installed = director(launcher, "<temporary directory>", stagedEclipse, profile);
            installed.add("-listInstalledRoots");
            List<String> change = director(launcher, "<temporary directory>", stagedEclipse, profile);
            change.addAll(Arrays.asList("-repository", repositoryUri,
                    "-installIU", "<feature>/<version of the repository>,..."));
            System.out.println("Copy        : " + String.join(", ", items) + " -> " + buildDir);
            System.out.println("Query       : "
                    + display(repositoryList(launcher, "<temporary directory>", repositoryUri)));
            System.out.println("Query       : " + display(installed));
            System.out.println("Install     : " + display(change));
            System.out.println("Clean       : " + String.join(", ", ECLIPSE_LEFTOVERS) + " (Eclipse), "
                    + String.join(", ", WORKSPACE_LEFTOVERS) + " (workspace)");
            System.out.println("Workspaces  : " + recentWorkspaces + " (" + RECENT_WORKSPACES_KEY + " in "
                    + buildDir.relativize(stagedEclipse.resolve(IDE_PREFERENCES)) + ")");
            System.out.println("Perspective : " + PERSPECTIVE_ID);
            System.out.println("              remove " + WORKSPACE_NAME + "/" + WORKBENCH_LAYOUT);
            System.out.println("              set " + PERSPECTIVE_KEY + " in " + WORKSPACE_NAME + "/" + UI_PREFERENCES);
            System.out.println("JREs        : none");
            System.out.println("              remove " + WORKSPACE_NAME + "/" + JRE_CACHE);
            System.out.println("              remove " + String.join(", ", JRE_KEYS) + " from "
                    + WORKSPACE_NAME + "/" + JRE_PREFERENCES);
            System.out.println("              remove " + String.join(", ", JDT_JRE_KEYS) + " from "
                    + WORKSPACE_NAME + "/" + JDT_PREFERENCES);
            System.out.println("Pack        : " + display(archiveCommand) + " (in " + buildDir + ")");
            System.out.println("Remove      : " + String.join(", ", items) + " in " + buildDir);
            return;
        }

        // The runner writes its log to the workspace: without -data, to its own configuration directory.
        final Path workspace = Files.createTempDirectory("install-egovframe-plugins");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            deleteTree(workspace);
            Path leftover = unfinished;
            if (leftover != null) {
                System.err.println("Removing the unfinished " + leftover);
                deleteTree(leftover);
            }
        }));

        // Asked before the copy, so that a repository that cannot be used stops the run early.
        Map<String, String> available = availableFeatures(
                repositoryList(launcher, workspace.toString(), repositoryUri), features, workspace);
        TreeSet<String> absent = new TreeSet<>(features);
        absent.removeAll(available.keySet());
        if (!absent.isEmpty()) {
            fail("The repository does not have: " + absent);
        }

        // ---- 1. Copy ----
        Files.createDirectories(versionDir);
        Files.createDirectory(buildDir);
        unfinished = buildDir;
        for (String item : items) {
            System.out.println("Copying     : " + sourceDir.resolve(item));
            System.out.flush();
            copyTree(sourceDir.resolve(item), buildDir.resolve(item));
        }

        // ---- 2. Install ----
        List<String> directorCommand = director(launcher, workspace.toString(), stagedEclipse, profile);
        Map<String, String> before = installedFeatures(directorCommand, features, workspace);

        // The same feature in the same version in both lists makes the director remove it, so
        // both lists name versions, and a feature that is installed in that version is in neither.
        List<String> install = new ArrayList<>();
        List<String> remove = new ArrayList<>();
        for (String feature : features) {
            String installed = before.get(feature);
            String target = available.get(feature);
            if (target.equals(installed)) {
                System.out.println("  " + feature + " : " + installed + " (installed already)");
                continue;
            }
            System.out.println("  " + feature + " : " + (installed == null ? "not installed" : installed)
                    + " -> " + target);
            install.add(feature + "/" + target);
            if (installed != null) {
                // An installed feature is not replaced by another version unless it is removed
                // in the same request. The removal of a feature that is not installed is an error.
                remove.add(feature + "/" + installed);
            }
        }
        if (install.isEmpty()) {
            System.out.println("Nothing to install: the Eclipse has these versions already.");
        } else {
            List<String> command = new ArrayList<>(directorCommand);
            command.addAll(Arrays.asList("-repository", repositoryUri, "-installIU", String.join(",", install)));
            if (!remove.isEmpty()) {
                command.addAll(Arrays.asList("-uninstallIU", String.join(",", remove)));
            }
            Map<String, byte[]> rewritten = new LinkedHashMap<>();
            for (String name : REWRITTEN_FILES) {
                Path file = stagedEclipse.resolve(name);
                rewritten.put(name, Files.isRegularFile(file) ? Files.readAllBytes(file) : null);
            }
            System.out.println("Install     : " + display(command));
            System.out.flush();
            int exitCode = new ProcessBuilder(command).inheritIO().start().waitFor();
            fixLineSeparators(stagedEclipse, platform, rewritten);
            if (exitCode != 0) {
                printErrors(workspace);
                System.err.println("The installation failed (exit code " + exitCode + ").");
                System.exit(exitCode);
            }
            Map<String, String> after = installedFeatures(directorCommand, features, workspace);
            if (!after.equals(available)) {
                fail("The Eclipse does not have what was asked for. Installed now: " + after);
            }
            System.out.println("Installed " + install.size() + " features.");
        }

        // ---- 3. Clean ----
        List<String> removed = new ArrayList<>();
        removeLeftovers(stagedEclipse, ECLIPSE_LEFTOVERS, buildDir, removed);
        removeLeftovers(buildDir.resolve(WORKSPACE_NAME), WORKSPACE_LEFTOVERS, buildDir, removed);
        System.out.println("Clean       : " + (removed.isEmpty() ? "nothing to remove" : "removed"));
        for (String name : removed) {
            System.out.println("              " + name);
        }

        // ---- 4. Recent workspaces ----
        boolean crlf = platform.equals("windows");
        System.out.println("Workspaces  : " + recentWorkspaces);
        setPreference(stagedEclipse.resolve(IDE_PREFERENCES), RECENT_WORKSPACES_KEY, recentWorkspace, crlf, buildDir);

        // ---- 5. Perspective ----
        System.out.println("Perspective : " + PERSPECTIVE_ID);
        setPerspective(buildDir.resolve(WORKSPACE_NAME), PERSPECTIVE_ID, crlf, buildDir);

        // ---- 6. JREs ----
        System.out.println("JREs        : none");
        clearJres(buildDir.resolve(WORKSPACE_NAME), buildDir);

        // ---- 7. Pack ----
        long entries = 0;
        for (String item : items) {
            try (Stream<Path> paths = Files.walk(buildDir.resolve(item))) {
                entries += paths.count();
            }
        }
        System.out.println("Pack        : " + display(archiveCommand));
        System.out.flush();
        ProcessBuilder pack = new ProcessBuilder(archiveCommand).directory(buildDir.toFile()).inheritIO();
        // Keeps the tar of macOS from adding ._ files that hold extended attributes.
        pack.environment().put("COPYFILE_DISABLE", "1");
        int exitCode = pack.start().waitFor();
        if (exitCode != 0 || !Files.isRegularFile(archive)) {
            System.err.println("Packing failed (exit code " + exitCode + ").");
            System.exit(exitCode == 0 ? 1 : exitCode);
        }
        long packed = archiveEntries(archive, workspace);
        if (packed != entries) {
            fail("The archive has " + packed + " entries, but the copy has " + entries + ": " + archive);
        }
        for (String item : items) {
            deleteTree(buildDir.resolve(item));
        }
        unfinished = null;
        System.out.println("Package     : " + archive);
        System.out.println(String.format(Locale.ROOT, "              %,d bytes, %,d entries",
                Files.size(archive), packed));
    }

    // ---- Platform ----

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

    private static String normalizePlatform(String value) {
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
        fail("Invalid platform (expected macos, linux or windows): " + value
                + System.lineSeparator() + USAGE);
        return null;
    }

    /** The name of the directory of a platform under SOURCE_DIRECTORY and PACKAGE_DIRECTORY. */
    private static String platformDirectory(String platform) {
        if (platform.equals("macos")) {
            return "macOS-AArch64";
        }
        return platform.equals("windows") ? "Windows-64bit" : "Linux-64bit";
    }

    private static String defaultEclipse(String os) {
        if (os.equals("macos")) {
            return DEFAULT_ECLIPSE_MACOS;
        }
        return os.equals("windows") ? DEFAULT_ECLIPSE_WINDOWS : DEFAULT_ECLIPSE_LINUX;
    }

    /** The launcher that an Eclipse of the given platform has. It tells the platforms apart. */
    private static Path eclipseLauncher(String platform, Path eclipseHome) {
        if (platform.equals("macos")) {
            return eclipseHome.resolveSibling("MacOS").resolve("eclipse");
        }
        return eclipseHome.resolve(platform.equals("windows") ? "eclipse.exe" : "eclipse");
    }

    // ---- Version and directories ----

    /** The major, minor and patch version in the Bundle-Version of a manifest. */
    private static int[] sourceVersion(Path manifest) throws IOException {
        if (!Files.isRegularFile(manifest)) {
            fail("Manifest not found: " + manifest);
        }
        String text = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("(?m)^Bundle-Version:\\s*(\\d+)\\.(\\d+)\\.(\\d+)").matcher(text);
        if (!matcher.find()) {
            fail("No Bundle-Version <major>.<minor>.<patch> in " + manifest);
        }
        return new int[] {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))};
    }

    /**
     * The directory <major>.<minor>.<patch> with the highest patch version in a platform
     * directory of the packages. When there is none, the one of the given version, to be created.
     */
    private static Path versionDirectory(Path packageRoot, int major, int minor, String version)
            throws IOException {
        Pattern name = Pattern.compile(major + "\\." + minor + "\\.(\\d+)");
        Path highest = null;
        int highestPatch = -1;
        if (Files.isDirectory(packageRoot)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(packageRoot)) {
                for (Path entry : entries) {
                    Matcher matcher = name.matcher(entry.getFileName().toString());
                    if (Files.isDirectory(entry) && matcher.matches()
                            && Integer.parseInt(matcher.group(1)) > highestPatch) {
                        highestPatch = Integer.parseInt(matcher.group(1));
                        highest = entry;
                    }
                }
            }
        }
        return highest == null ? packageRoot.resolve(version) : highest;
    }

    /**
     * The name of the next build directory: v and one more than the highest number that a
     * name in the version directory starts with after its v ("v02", "v02-note" -> "v03").
     */
    private static String nextBuildName(Path versionDir) throws IOException {
        Pattern name = Pattern.compile("v(\\d+).*");
        int highest = 0;
        int width = 2;
        if (Files.isDirectory(versionDir)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(versionDir)) {
                for (Path entry : entries) {
                    Matcher matcher = name.matcher(entry.getFileName().toString());
                    if (matcher.matches()) {
                        highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
                        width = Math.max(width, matcher.group(1).length());
                    }
                }
            }
        }
        return String.format(Locale.ROOT, "v%0" + width + "d", highest + 1);
    }

    /** The path with its symbolic links resolved, as far as it exists. */
    private static Path realPath(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        Path existing = absolute;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return absolute;
        }
        return existing.toRealPath().resolve(existing.relativize(absolute).toString());
    }

    // ---- Copy and pack ----

    /**
     * Copies a directory with the permissions and the modification times of its entries.
     * A symbolic link is copied as a link. The .DS_Store files of the macOS Finder are left out.
     */
    private static void copyTree(final Path source, final Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes)
                    throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (!file.getFileName().toString().equals(".DS_Store")) {
                    Files.copy(file, target.resolve(source.relativize(file).toString()),
                            StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException failure) throws IOException {
                if (failure != null) {
                    throw failure;
                }
                // Set last, so that a directory that is not writable can be filled first.
                Path copy = target.resolve(source.relativize(dir).toString());
                try {
                    Files.setPosixFilePermissions(copy, Files.getPosixFilePermissions(dir));
                } catch (UnsupportedOperationException e) {
                    // Windows has no such permissions.
                }
                Files.setLastModifiedTime(copy, Files.getLastModifiedTime(dir));
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Removes the entries that match the patterns in a directory, and adds what it removed to a list. */
    private static void removeLeftovers(Path dir, String[] patterns, Path shownFrom, List<String> removed)
            throws IOException {
        for (String pattern : patterns) {
            int slash = pattern.lastIndexOf('/');
            Path parent = slash < 0 ? dir : dir.resolve(pattern.substring(0, slash));
            if (!Files.isDirectory(parent)) {
                continue;
            }
            TreeSet<Path> matches = new TreeSet<>();
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(parent, pattern.substring(slash + 1))) {
                for (Path entry : entries) {
                    matches.add(entry);
                }
            }
            for (Path match : matches) {
                deleteTree(match);
                if (Files.exists(match, LinkOption.NOFOLLOW_LINKS)) {
                    fail("Cannot remove " + match);
                }
                removed.add(shownFrom.relativize(match).toString());
            }
        }
    }

    /**
     * Makes a workspace open in a perspective. An Eclipse opens the perspective that the saved
     * layout of the workbench names, and reads the preference only when there is no saved layout.
     * So the layout is removed: the next start builds it again, with the perspective of the
     * preference.
     */
    private static void setPerspective(Path workspace, String perspective, boolean crlf, Path shownFrom)
            throws IOException {
        Path layout = workspace.resolve(WORKBENCH_LAYOUT);
        if (Files.exists(layout, LinkOption.NOFOLLOW_LINKS)) {
            Files.delete(layout);
            System.out.println("              removed " + shownFrom.relativize(layout));
        }
        setPreference(workspace.resolve(UI_PREFERENCES), PERSPECTIVE_KEY, perspective, crlf, shownFrom);
    }

    /**
     * Makes a workspace forget the JREs that were registered in it. An Eclipse that finds no list
     * of JREs registers the JRE it runs on as the default one. The detection of JREs at startup
     * is on unless the workspace turns it off, and it adds the JREs of the system to the list.
     */
    private static void clearJres(Path workspace, Path shownFrom) throws IOException {
        Path cache = workspace.resolve(JRE_CACHE);
        if (Files.exists(cache, LinkOption.NOFOLLOW_LINKS)) {
            deleteTree(cache);
            if (Files.exists(cache, LinkOption.NOFOLLOW_LINKS)) {
                fail("Cannot remove " + cache);
            }
            System.out.println("              removed " + shownFrom.relativize(cache));
        }
        removePreferences(workspace.resolve(JRE_PREFERENCES), JRE_KEYS, shownFrom);
        removePreferences(workspace.resolve(JDT_PREFERENCES), JDT_JRE_KEYS, shownFrom);
    }

    /**
     * Removes the lines of some preferences from a preference file, and prints what it removed.
     * The other lines and the line separators of the file stay as they are.
     */
    private static void removePreferences(Path file, String[] keys, Path shownFrom) throws IOException {
        if (!Files.isRegularFile(file)) {
            return;
        }
        // ISO-8859-1 keeps every byte of the file.
        String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
        String kept = text;
        for (String key : keys) {
            String rest = Pattern.compile("(?m)^[ \\t]*" + Pattern.quote(key) + "[ \\t]*[=:].*(?:\\R|\\z)")
                    .matcher(kept).replaceAll("");
            if (!rest.equals(kept)) {
                System.out.println("              removed " + key + " from " + shownFrom.relativize(file));
                kept = rest;
            }
        }
        if (!kept.equals(text)) {
            Files.write(file, kept.getBytes(StandardCharsets.ISO_8859_1));
        }
    }

    /**
     * Sets one preference in a preference file of an Eclipse or of a workspace, and prints what
     * it did. The line of the key is replaced where it is, and a key that is not there is added
     * at the end. The other lines and the line separator of the file stay as they are; a file
     * that is new gets CRLF or LF as asked. An empty value empties the line of the key, as
     * removing every entry in the preference page does, and adds nothing when the key is not there.
     */
    private static void setPreference(Path file, String key, String value, boolean crlf, Path shownFrom)
            throws IOException {
        // A preference file is a properties file: these characters are escaped in a value.
        StringBuilder escaped = new StringBuilder();
        for (char c : value.toCharArray()) {
            if ("\\:=#!".indexOf(c) >= 0) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        String setting = key + "=" + escaped;
        String shown = shownFrom.relativize(file).toString();
        String separator = crlf ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>();
        boolean found = false;
        if (Files.isRegularFile(file)) {
            // ISO-8859-1 keeps every byte of the file.
            String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
            if (text.contains("\n")) {
                separator = text.contains("\r\n") ? "\r\n" : "\n";
            }
            Pattern line = Pattern.compile("\\s*" + Pattern.quote(key) + "\\s*[=:].*");
            for (String old : text.isEmpty() ? new String[0] : text.split("\r?\n")) {
                if (!line.matcher(old).matches()) {
                    lines.add(old);
                } else if (old.equals(setting)) {
                    System.out.println("              " + setting + " is in " + shown + " already");
                    return;
                } else if (!found) {
                    lines.add(setting);
                    found = true;
                }
            }
        } else if (!value.isEmpty()) {
            lines.add("eclipse.preferences.version=1");
        }
        if (!found) {
            if (value.isEmpty()) {
                System.out.println("              no " + key + " in " + shown);
                return;
            }
            lines.add(setting);
        }
        Files.createDirectories(file.getParent());
        Files.write(file, (String.join(separator, lines) + separator).getBytes(StandardCharsets.ISO_8859_1));
        System.out.println("              set " + setting + " in " + shown);
    }

    /**
     * The command that packs the items into the archive. It runs in the directory that holds
     * them, so that they are at the top of the archive: tar.gz for Linux, zip for the others.
     */
    private static List<String> archiveCommand(String hostOs, String platform, Path archive,
            List<String> items) {
        List<String> command = new ArrayList<>();
        if (hostOs.equals("windows") && !platform.equals("windows")) {
            // The files need their execute permissions, which Windows does not keep.
            fail("A " + platform + " package cannot be built on Windows. Build it on macOS or Linux.");
        }
        if (platform.equals("linux")) {
            command.addAll(Arrays.asList("tar", "-c", "-z", "-f", archive.toString()));
            if (hostOs.equals("macos")) {
                // bsdtar: nothing that only macOS understands, and root as the owner.
                command.addAll(Arrays.asList("--no-mac-metadata", "--no-xattrs", "--no-acls", "--no-fflags",
                        "--uid", "0", "--gid", "0", "--uname", "root", "--gname", "root"));
            } else {
                // GNU tar.
                command.addAll(Arrays.asList("--owner=root", "--group=root"));
            }
        } else if (hostOs.equals("windows")) {
            // Windows has no zip command; its tar writes a zip file with -a.
            command.addAll(Arrays.asList("tar", "-a", "-c", "-f", archive.toString()));
        } else {
            // -y stores a symbolic link as a link.
            command.addAll(Arrays.asList("zip", "-r", "-y", "-q", archive.toString()));
        }
        command.addAll(items);
        return command;
    }

    /** The number of entries in an archive: files, directories and links. */
    private static long archiveEntries(Path archive, Path workspace) throws IOException, InterruptedException {
        if (archive.getFileName().toString().endsWith(".zip")) {
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                return zip.size();
            }
        }
        return capture(Arrays.asList("tar", "-t", "-z", "-f", archive.toString()), workspace,
                "Cannot list the archive").size();
    }

    private static void deleteTree(Path root) {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) {
                    // The entries of a directory that is not writable cannot be removed.
                    dir.toFile().setWritable(true);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException failure) throws IOException {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            System.err.println("Cannot remove " + root + ": " + e);
        }
    }

    // ---- Features and repository ----

    /** The installable units of the features that the site map lists: <feature id>.feature.group. */
    private static TreeSet<String> featureUnits(Path siteXml) throws IOException {
        if (!Files.isRegularFile(siteXml)) {
            fail("Site map not found: " + siteXml);
        }
        String text = new String(Files.readAllBytes(siteXml), StandardCharsets.UTF_8);
        TreeSet<String> units = new TreeSet<>();
        Matcher matcher = Pattern.compile("<feature\\b[^>]*?\\sid\\s*=\\s*\"([^\"]+)\"").matcher(text);
        while (matcher.find()) {
            units.add(matcher.group(1) + ".feature.group");
        }
        if (units.isEmpty()) {
            fail("No feature in " + siteXml);
        }
        return units;
    }

    /**
     * The release name of an Eclipse, such as 2024-09, from the version of its platform (4.33).
     * There is a release every three months: 4.9 is 2018-09.
     */
    private static String eclipseRelease(Path eclipseHome) throws IOException {
        String platform = null;
        Path product = eclipseHome.resolve(".eclipseproduct");
        if (Files.isRegularFile(product)) {
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(product)) {
                properties.load(in);
            }
            platform = properties.getProperty("version");
        }
        Matcher matcher = Pattern.compile("4\\.(\\d+)(\\..*)?").matcher(platform == null ? "" : platform.trim());
        if (!matcher.matches() || Integer.parseInt(matcher.group(1)) < 9) {
            fail("Cannot tell the release of the Eclipse to pack (version " + platform + " in " + product
                    + ")." + System.lineSeparator() + "Name a repository with --repository.");
        }
        // Months since 2018-01, where 4.9 is month 8 (September).
        int months = 8 + 3 * (Integer.parseInt(matcher.group(1)) - 9);
        return String.format(Locale.ROOT, "%d-%02d", 2018 + months / 12, months % 12 + 1);
    }

    /**
     * The zip file with the highest vNN in a directory of update sites: the number that follows
     * "-v" in its name ("site-v02.zip", "site-v02-note.zip").
     */
    private static Path newestRepository(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            fail("No directory of update sites: " + dir + System.lineSeparator()
                    + "Name a repository with --repository.");
        }
        Pattern name = Pattern.compile(".+-v(\\d+)(\\D.*)?\\.zip");
        int highest = -1;
        TreeSet<Path> newest = new TreeSet<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(dir)) {
            for (Path entry : entries) {
                Matcher matcher = name.matcher(entry.getFileName().toString());
                if (!Files.isRegularFile(entry) || !matcher.matches()) {
                    continue;
                }
                int number = Integer.parseInt(matcher.group(1));
                if (number > highest) {
                    highest = number;
                    newest.clear();
                }
                if (number == highest) {
                    newest.add(entry);
                }
            }
        }
        if (newest.isEmpty()) {
            fail("No update site (a zip file whose name has -vNN) in " + dir + System.lineSeparator()
                    + "Name a repository with --repository.");
        }
        if (newest.size() > 1) {
            fail("More than one update site has the highest number in " + dir + ": " + newest
                    + System.lineSeparator() + "Name one with --repository.");
        }
        return newest.first();
    }

    /** The URI of a p2 repository that is given as a directory, a zip file or a URI. */
    private static String repositoryUri(String text, Path currentDir) {
        // A scheme has two letters or more: "C:\site" is a path.
        if (text.matches("[A-Za-z][A-Za-z0-9+.-]+:.*")) {
            return text;
        }
        Path path = currentDir.resolve(text).normalize();
        if (Files.isRegularFile(path)) {
            return "jar:" + path.toUri() + "!/";
        }
        if (!Files.isDirectory(path)) {
            fail("Repository not found: " + path);
        }
        boolean found = false;
        for (String name : new String[] {"content.jar", "content.xml", "content.xml.xz",
                "compositeContent.jar", "compositeContent.xml"}) {
            found |= Files.isRegularFile(path.resolve(name));
        }
        if (!found) {
            fail("No p2 repository (no content.jar) in " + path + System.lineSeparator()
                    + "Name a repository with --repository.");
        }
        return path.toUri().toString();
    }

    // ---- p2 director ----

    private static List<String> director(Path launcher, String workspace, Path destination, String profile) {
        List<String> command = new ArrayList<>();
        command.add(launcher.toString());
        command.add("-nosplash");
        // Without this, a failure opens an error dialog and never returns to the shell.
        command.add("--launcher.suppressErrors");
        command.add("-data");
        command.add(workspace);
        command.add("-application");
        command.add("org.eclipse.equinox.p2.director");
        command.add("-destination");
        command.add(destination.toString());
        command.add("-profile");
        command.add(profile);
        return command;
    }

    private static List<String> repositoryList(Path launcher, String workspace, String repositoryUri) {
        List<String> command = new ArrayList<>();
        command.add(launcher.toString());
        command.add("-nosplash");
        command.add("--launcher.suppressErrors");
        command.add("-data");
        command.add(workspace);
        command.add("-application");
        command.add("org.eclipse.equinox.p2.director");
        command.add("-repository");
        command.add(repositoryUri);
        command.add("-list");
        return command;
    }

    /** The newest version that the repository has of each feature. */
    private static Map<String, String> availableFeatures(List<String> command, TreeSet<String> features,
            Path workspace) throws IOException, InterruptedException {
        Map<String, String> available = new TreeMap<>();
        // Each unit is printed as <id>=<version>.
        Pattern unit = Pattern.compile("(\\S+)=(\\S+)");
        for (String line : capture(command, workspace, "Cannot list what the repository has")) {
            Matcher matcher = unit.matcher(line.trim());
            if (matcher.matches() && features.contains(matcher.group(1))) {
                String known = available.get(matcher.group(1));
                if (known == null || compareVersions(matcher.group(2), known) > 0) {
                    available.put(matcher.group(1), matcher.group(2));
                }
            }
        }
        return available;
    }

    /** The features that are installed in the Eclipse now, with their versions. */
    private static Map<String, String> installedFeatures(List<String> base, TreeSet<String> features,
            Path workspace) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(base);
        command.add("-listInstalledRoots");
        Map<String, String> installed = new TreeMap<>();
        // Each root is printed as <id>/<version>.
        Pattern root = Pattern.compile("(\\S+)/(\\S+)");
        for (String line : capture(command, workspace, "Cannot list what is installed")) {
            Matcher matcher = root.matcher(line.trim());
            if (matcher.matches() && features.contains(matcher.group(1))) {
                installed.put(matcher.group(1), matcher.group(2));
            }
        }
        return installed;
    }

    /** Runs a command and returns the lines that it prints. A failure ends the program. */
    private static List<String> capture(List<String> command, Path workspace, String failure)
            throws IOException, InterruptedException {
        List<String> lines = new ArrayList<>();
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                lines.add(line);
            }
        }
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            for (String line : lines) {
                System.err.println(line);
            }
            printErrors(workspace);
            System.err.println(failure + " (exit code " + exitCode + "): " + display(command));
            System.exit(exitCode);
        }
        return lines;
    }

    /** Compares two OSGi versions: major.minor.micro as numbers, then the qualifier as text. */
    private static int compareVersions(String left, String right) {
        String[] a = left.split("\\.", 4);
        String[] b = right.split("\\.", 4);
        try {
            for (int i = 0; i < 3; i++) {
                int difference = Integer.compare(i < a.length ? Integer.parseInt(a[i]) : 0,
                        i < b.length ? Integer.parseInt(b[i]) : 0);
                if (difference != 0) {
                    return difference;
                }
            }
        } catch (NumberFormatException e) {
            return left.compareTo(right);
        }
        return (a.length > 3 ? a[3] : "").compareTo(b.length > 3 ? b[3] : "");
    }

    /** Prints the errors in the log of the runner, which has the reason for a failure. */
    private static void printErrors(Path workspace) {
        Path log = workspace.resolve(".metadata/.log");
        if (!Files.isRegularFile(log)) {
            return;
        }
        try {
            // An entry starts with "!ENTRY <plug-in> <severity> <code> <date>". Severity 4 is an error.
            boolean error = false;
            // Decoded in the platform encoding, which never fails on a byte it does not know.
            for (String line : new String(Files.readAllBytes(log)).split("\\R")) {
                if (line.startsWith("!ENTRY ") || line.startsWith("!SESSION ")) {
                    error = line.matches("!ENTRY \\S+ 4 .*");
                }
                if (error && !line.trim().isEmpty()) {
                    System.err.println(line);
                }
            }
        } catch (IOException e) {
            System.err.println("Cannot read " + log + ": " + e);
        }
    }

    // ---- Line separators ----

    /**
     * Gives the files that the run changed the line separator of the platform of the
     * package: CRLF for Windows, LF for macOS and Linux.
     */
    private static void fixLineSeparators(Path eclipseHome, String platform, Map<String, byte[]> before)
            throws IOException {
        boolean crlf = platform.equals("windows");
        List<String> converted = new ArrayList<>();
        for (Map.Entry<String, byte[]> entry : before.entrySet()) {
            Path file = eclipseHome.resolve(entry.getKey());
            if (!Files.isRegularFile(file)) {
                continue;
            }
            byte[] now = Files.readAllBytes(file);
            if (Arrays.equals(now, entry.getValue())) {
                continue;
            }
            byte[] fixed = withLineSeparator(now, crlf);
            if (!Arrays.equals(now, fixed)) {
                Files.write(file, fixed);
                converted.add(entry.getKey());
            }
        }
        if (!converted.isEmpty()) {
            System.out.println("Line separators set to " + (crlf ? "CRLF" : "LF") + " for " + platform
                    + ": " + String.join(", ", converted));
        }
    }

    private static byte[] withLineSeparator(byte[] text, boolean crlf) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(text.length + text.length / 16);
        for (int i = 0; i < text.length; i++) {
            if (text[i] == '\r' && i + 1 < text.length && text[i + 1] == '\n') {
                continue;
            }
            if (text[i] == '\n' && crlf) {
                out.write('\r');
            }
            out.write(text[i]);
        }
        return out.toByteArray();
    }

    // ---- Paths ----

    /** The directory of this source file. */
    private static Path toolsDir() {
        try {
            // JDK 17 and later report the source file as the code source.
            CodeSource source = InstallEgovframePlugins.class.getProtectionDomain().getCodeSource();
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
            if (Files.isRegularFile(dir.resolve("install-egovframe-plugins.java"))) {
                return dir;
            }
        }
        fail("Cannot tell where install-egovframe-plugins.java is, so " + SITE_XML + " cannot be"
                + " found. Run it from the repository root or from the tools directory, or use"
                + " JDK 17 or later.");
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
