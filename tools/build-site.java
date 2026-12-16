import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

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
 * After a build that succeeded it archives the site: it packs artifacts.jar, content.jar,
 * features/, plugins/ and site.xml of the site directory (update/) into
 *
 *   /Users/EGOV-DEV/v<major>.<minor>/05-egovframe-plugins/eclipse-<release>/<version>/
 *       egovframe-plugins-vNN.zip
 *
 * where <release> is the release of the Eclipse that built the site (2024-09, for example),
 * <version> is the major.minor.micro of the features in site.xml, and NN is one more than
 * the highest number in that directory. Then it removes artifacts.jar, content.jar,
 * features/ and plugins/ from the site directory and puts site.xml back as it was before
 * the build, with every feature version ending in ".qualifier". --archive-dir names
 * another directory for the zip file, and --no-archive leaves the site in the site
 * directory, as "Build All" does.
 *
 * When the directory for the zip file does not exist, it asks before the build whether to
 * create it, and stops unless the answer is y. It does not ask about the default
 * directory when even its 05-egovframe-plugins directory is missing: it stops then.
 *
 * tools/build-site/README.md has the commands for this branch.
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

    // ---- The archive of the site. These are not relative to this file. ----

    /** The Ant target that completes the site. The site is archived only when it runs. */
    private static final String BUILD_TARGET = "build";
    /**
     * The directory that receives the zip file: DEFAULT_ARCHIVE_DIR in DEFAULT_ARCHIVE_ROOT.
     * The parts in braces are filled in. The root must exist. The directory is created,
     * after a question, when it does not.
     */
    private static final String DEFAULT_ARCHIVE_ROOT = "/Users/EGOV-DEV/v{major}.{minor}/05-egovframe-plugins";
    private static final String DEFAULT_ARCHIVE_DIR = "eclipse-{release}/{version}";
    /** The name of DEFAULT_ARCHIVE_ROOT, for messages. */
    private static final String ARCHIVE_ROOT_NAME = "05-egovframe-plugins";
    /** The zip file is ARCHIVE_PREFIX + NN + ARCHIVE_SUFFIX. */
    private static final String ARCHIVE_PREFIX = "egovframe-plugins-v";
    private static final String ARCHIVE_SUFFIX = ".zip";
    /** What the build writes into the site directory, next to site.xml. */
    private static final String[] SITE_OUTPUT = {"artifacts.jar", "content.jar", "features", "plugins"};
    private static final String SITE_XML = "site.xml";
    /** The version qualifier that site.xml has when it is not built. */
    private static final String QUALIFIER = "qualifier";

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
            "  --archive-dir DIR  directory that receives the zip file of the site",
            "                     (default: " + DEFAULT_ARCHIVE_ROOT + "/",
            "                     " + DEFAULT_ARCHIVE_DIR + ", from the Eclipse that builds and the",
            "                     versions in site.xml)",
            "  --no-archive       leave the site in the site directory, as Build All does",
            "  --dry-run          print the command without running it",
            "  -h, -H, --help     show this help",
            "The defaults are relative to the directory of build-site.java. A relative path given",
            "as an option is relative to the current directory. A * in a path must match one entry.",
            "Ant arguments are targets and -Dname=value properties, for example:",
            "  java tools/build-site.java build -Dsite.dir=/tmp/site",
            "When no target is named, the targets are: " + String.join(" ", DEFAULT_TARGETS),
            "After the " + BUILD_TARGET + " target the site is packed into " + ARCHIVE_PREFIX + "NN"
                    + ARCHIVE_SUFFIX + " in the archive",
            "directory (NN: one more than the highest there). Then artifacts.jar, content.jar,",
            "features and plugins are removed from the site directory, and site.xml is put back",
            "as it was, with every feature version ending in ." + QUALIFIER + ".",
            "When the archive directory does not exist, the run asks whether to create it and",
            "stops unless the answer is y. The default one must have its " + ARCHIVE_ROOT_NAME,
            "directory: without that the run stops and does not ask.",
            "tools/build-site/README.md has the commands for this branch.");
    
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
    // After the build the site is packed into the following file, where NN is one more than the
    // highest number in that directory, and the update directory is left as it was before the build.
    //   /Users/EGOV-DEV/v5.0/05-egovframe-plugins/eclipse-2025-12/5.0.3/egovframe-plugins-vNN.zip

    public static void main(String[] args) throws IOException, InterruptedException {
        String os = null;
        String eclipse = null;
        String workspace = null;
        String buildfile = null;
        String archiveDir = null;
        boolean archive = true;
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
            } else if (args[i].equals("--archive-dir") && i + 1 < args.length) {
                archiveDir = args[++i];
            } else if (args[i].equals("--no-archive")) {
                archive = false;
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

        // The site is archived only when the build completes it.
        archive &= antArgs.contains(BUILD_TARGET);
        Path siteDir = null;
        Path archivePath = null;
        boolean archiveDirMissing = false;
        byte[] siteXmlBefore = null;
        if (archive) {
            siteDir = siteDir(antArgs, buildfilePath);
            Path siteXml = siteDir.resolve(SITE_XML);
            if (!Files.isRegularFile(siteXml)) {
                fail("site.xml not found: " + siteXml);
            }
            siteXmlBefore = Files.readAllBytes(siteXml);
            String hint = System.lineSeparator() + "Name a directory for the zip file with --archive-dir,"
                    + " or leave the site in " + siteDir + " with --no-archive.";
            Path archiveDirPath;
            if (archiveDir == null) {
                Path root = defaultArchiveDir(eclipsePath, siteXml, siteXmlBefore, true);
                archiveDirPath = defaultArchiveDir(eclipsePath, siteXml, siteXmlBefore, false);
                // Only the directory of one release and version is created, not the whole place.
                if (!Files.isDirectory(root)) {
                    fail("No directory for the zip files of the site: " + root + hint);
                }
            } else {
                archiveDirPath = resolve(currentDir, archiveDir, "Archive directory");
            }
            if (Files.exists(archiveDirPath) && !Files.isDirectory(archiveDirPath)) {
                fail("Not a directory: " + archiveDirPath + hint);
            }
            archiveDirMissing = !Files.isDirectory(archiveDirPath);
            archivePath = nextArchive(archiveDirPath);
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
        if (archive) {
            System.out.println("Archive  : " + archivePath);
            if (archiveDirMissing) {
                System.out.println("           its directory does not exist: the run asks whether to create it");
            }
            System.out.println("           then " + String.join(", ", SITE_OUTPUT) + " are removed from "
                    + siteDir + " and " + SITE_XML + " is put back");
        } else if (antArgs.contains(BUILD_TARGET)) {
            System.out.println("Archive  : none (--no-archive)");
        }
        if (dryRun) {
            return;
        }
        if (archiveDirMissing) {
            Path directory = archivePath.getParent();
            if (!confirm("The directory for the zip file does not exist: " + directory
                    + System.lineSeparator() + "Create it and put the zip file there?")) {
                fail("Stopped: the directory was not created, and nothing was built."
                        + System.lineSeparator() + "Name a directory for the zip file with --archive-dir,"
                        + " or leave the site in " + siteDir + " with --no-archive.");
            }
            createArchiveDir(directory);
        }
        System.out.flush();
        int exitCode = new ProcessBuilder(command).inheritIO().start().waitFor();
        if (exitCode != 0) {
            System.err.println("The build failed (exit code " + exitCode + ").");
            System.exit(exitCode);
        }
        if (archive) {
            archiveSite(siteDir, archivePath.getParent(), siteXmlBefore);
        }
        System.exit(0);
    }

    // ---- The archive of the site ----

    /** The site directory, worked out the way build-site.xml does. */
    private static Path siteDir(List<String> antArgs, Path buildfile) {
        String value = null;
        for (String arg : antArgs) {
            if (arg.startsWith("-Dsite.dir=")) {
                value = arg.substring("-Dsite.dir=".length());
            }
        }
        // Ant resolves a relative location against the directory of the build file.
        Path buildfileDir = buildfile.getParent();
        return (value == null ? buildfileDir.resolve("../../update") : buildfileDir.resolve(value))
                .toAbsolutePath().normalize();
    }

    /** Asks a yes-or-no question on the console. Only y and yes are a yes; no answer is a no. */
    private static boolean confirm(String question) throws IOException {
        System.out.print(question + " [y/N] ");
        System.out.flush();
        String answer = new BufferedReader(new InputStreamReader(System.in)).readLine();
        if (answer == null) {
            // No console to answer from. End the line of the question.
            System.out.println();
            return false;
        }
        answer = answer.trim().toLowerCase(Locale.ROOT);
        return answer.equals("y") || answer.equals("yes");
    }

    /**
     * Creates the directory for the zip file, with the directories above it that are
     * missing. They are removed again when the run ends and they are still empty, which
     * is what a failed build leaves. With the zip file in it, the directory stays.
     */
    private static void createArchiveDir(Path directory) {
        List<Path> created = new ArrayList<>();
        for (Path missing = directory; missing != null && !Files.exists(missing); missing = missing.getParent()) {
            created.add(missing);
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException | RuntimeException e) {
            fail("Cannot create the directory for the zip file: " + e + System.lineSeparator()
                    + "Nothing was built.");
        }
        System.out.println("Created  : " + directory);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            // The deepest one first. Deleting a directory that is not empty fails, as intended.
            for (Path path : created) {
                try {
                    Files.delete(path);
                } catch (IOException | RuntimeException e) {
                    return;
                }
            }
        }));
    }

    /**
     * DEFAULT_ARCHIVE_ROOT (rootOnly) or the directory in it, for the Eclipse that builds
     * and for the versions in site.xml.
     */
    private static Path defaultArchiveDir(Path eclipse, Path siteXml, byte[] content, boolean rootOnly)
            throws IOException {
        String hint = System.lineSeparator() + "Name the directory for the zip file with --archive-dir,"
                + " or leave the site where it is built with --no-archive.";
        TreeSet<String> versions = new TreeSet<>();
        Matcher feature = Pattern.compile("<feature\\b[^>]*?\\bversion=\"(\\d+)\\.(\\d+)\\.(\\d+)[.\"]",
                Pattern.DOTALL).matcher(new String(content, StandardCharsets.ISO_8859_1));
        String majorMinor = null;
        while (feature.find()) {
            majorMinor = feature.group(1) + "." + feature.group(2);
            versions.add(majorMinor + "." + feature.group(3));
        }
        if (versions.size() != 1) {
            fail("Cannot tell the version of the site: the features in " + siteXml + " have "
                    + (versions.isEmpty() ? "no version" : "more than one version " + versions) + "." + hint);
        }

        // The launcher is <home>/eclipse, or <home>/../MacOS/eclipse in a macOS application.
        String platform = null;
        Path launcherDir = eclipse.getParent();
        for (Path home : new Path[] {launcherDir, launcherDir.resolveSibling("Eclipse")}) {
            Path product = home.resolve(".eclipseproduct");
            if (platform == null && Files.isRegularFile(product)) {
                Properties properties = new Properties();
                try (InputStream in = Files.newInputStream(product)) {
                    properties.load(in);
                }
                platform = properties.getProperty("version");
            }
        }
        Matcher release = Pattern.compile("4\\.(\\d+)(\\..*)?").matcher(platform == null ? "" : platform.trim());
        if (!release.matches() || Integer.parseInt(release.group(1)) < 9) {
            fail("Cannot tell the release of the Eclipse that builds (version " + platform
                    + " in the .eclipseproduct file of " + eclipse + ")." + hint);
        }
        // Months since 2018-01, where 4.9 is month 8 (September).
        int months = 8 + 3 * (Integer.parseInt(release.group(1)) - 9);
        String releaseName = String.format(Locale.ROOT, "%d-%02d", 2018 + months / 12, months % 12 + 1);

        String[] numbers = majorMinor.split("\\.");
        Path root = Paths.get(DEFAULT_ARCHIVE_ROOT.replace("{major}", numbers[0]).replace("{minor}", numbers[1]))
                .toAbsolutePath().normalize();
        return rootOnly ? root : root.resolve(
                DEFAULT_ARCHIVE_DIR.replace("{release}", releaseName).replace("{version}", versions.first()));
    }

    /**
     * The zip file to write: one more than the highest number that a file or a directory
     * of the archive directory has after "-v", whatever follows the number.
     */
    private static Path nextArchive(Path archiveDir) throws IOException {
        Pattern name = Pattern.compile(".+-v(\\d+)(\\D.*)?");
        int highest = 0;
        int width = 2;
        // A directory that is not there yet has nothing in it.
        if (Files.isDirectory(archiveDir)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(archiveDir)) {
                for (Path entry : entries) {
                    Matcher matcher = name.matcher(entry.getFileName().toString());
                    if (matcher.matches() && matcher.group(1).length() <= 9) {
                        highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
                        width = Math.max(width, matcher.group(1).length());
                    }
                }
            }
        }
        return archiveDir.resolve(
                ARCHIVE_PREFIX + String.format(Locale.ROOT, "%0" + width + "d", highest + 1) + ARCHIVE_SUFFIX);
    }

    /**
     * Packs the site into the archive directory, then removes the output of the build from
     * the site directory and puts site.xml back. Nothing is removed unless the zip file is
     * complete, and a zip file that is not complete never has its final name.
     */
    private static void archiveSite(Path siteDir, Path archiveDir, byte[] siteXmlBefore) {
        Path zip = null;
        try {
            Map<String, Path> entries = siteEntries(siteDir);
            // Numbered again: another build may have added a zip file in the meantime.
            zip = nextArchive(archiveDir);
            Path part = zip.resolveSibling(zip.getFileName() + ".part");
            try {
                Map<String, Long> checksums = writeZip(part, entries);
                verifyZip(part, checksums);
                Files.move(part, zip);
            } finally {
                Files.deleteIfExists(part);
            }
            System.out.println("Archived the update site: " + zip + " (" + entries.size() + " entries)");
        } catch (IOException | RuntimeException e) {
            fail("The site was built, but it could not be archived: " + e + System.lineSeparator()
                    + "It is still in " + siteDir + ", and " + SITE_XML + " there names the versions that"
                    + " were built.");
        }
        try {
            for (String name : SITE_OUTPUT) {
                deleteTree(siteDir.resolve(name));
            }
            Files.write(siteDir.resolve(SITE_XML), unbuilt(siteXmlBefore));
            System.out.println("Removed " + String.join(", ", SITE_OUTPUT) + " from " + siteDir
                    + " and put " + SITE_XML + " back (." + QUALIFIER + ")");
        } catch (IOException | RuntimeException e) {
            fail("The site was archived in " + zip + ", but " + siteDir + " could not be cleaned: " + e);
        }
    }

    /**
     * The entries of the zip file, by name, in the order they are written: SITE_OUTPUT and
     * site.xml, a directory with everything in it. Files that macOS adds (.DS_Store and
     * AppleDouble "._" files) are left out. A directory has a name that ends with "/".
     */
    private static Map<String, Path> siteEntries(Path siteDir) throws IOException {
        Map<String, Path> entries = new LinkedHashMap<>();
        List<String> names = new ArrayList<>();
        for (String name : SITE_OUTPUT) {
            names.add(name);
        }
        names.add(SITE_XML);
        for (String name : names) {
            Path path = siteDir.resolve(name);
            if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("the build did not leave " + path);
            }
            addEntries(entries, name, path);
        }
        return entries;
    }

    private static void addEntries(Map<String, Path> entries, String name, Path path) throws IOException {
        String fileName = path.getFileName().toString();
        if (fileName.equals(".DS_Store") || fileName.startsWith("._") || fileName.equals("__MACOSX")) {
            return;
        }
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            entries.put(name + "/", path);
            TreeSet<Path> children = new TreeSet<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(path)) {
                for (Path child : stream) {
                    children.add(child);
                }
            }
            for (Path child : children) {
                addEntries(entries, name + "/" + child.getFileName(), child);
            }
        } else if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            entries.put(name, path);
        } else {
            throw new IOException("neither a file nor a directory: " + path);
        }
    }

    /** Writes the zip file and returns the CRC-32 of every file entry, by name. */
    private static Map<String, Long> writeZip(Path zip, Map<String, Path> entries) throws IOException {
        Map<String, Long> checksums = new LinkedHashMap<>();
        byte[] buffer = new byte[1 << 16];
        try (OutputStream out = Files.newOutputStream(zip);
                ZipOutputStream zipOut = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, Path> item : entries.entrySet()) {
                ZipEntry entry = new ZipEntry(item.getKey());
                entry.setLastModifiedTime(Files.getLastModifiedTime(item.getValue()));
                if (entry.isDirectory()) {
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(0);
                    entry.setCompressedSize(0);
                    entry.setCrc(0);
                    zipOut.putNextEntry(entry);
                    zipOut.closeEntry();
                    checksums.put(item.getKey(), null);
                    continue;
                }
                CRC32 crc = new CRC32();
                zipOut.putNextEntry(entry);
                try (InputStream in = Files.newInputStream(item.getValue())) {
                    for (int length = in.read(buffer); length >= 0; length = in.read(buffer)) {
                        zipOut.write(buffer, 0, length);
                        crc.update(buffer, 0, length);
                    }
                }
                zipOut.closeEntry();
                checksums.put(item.getKey(), crc.getValue());
            }
        }
        return checksums;
    }

    /** Reads the zip file back: the same entries, every file with the content that was read. */
    private static void verifyZip(Path zip, Map<String, Long> checksums) throws IOException {
        byte[] buffer = new byte[1 << 16];
        List<String> names = new ArrayList<>();
        try (ZipFile file = new ZipFile(zip.toFile(), StandardCharsets.UTF_8)) {
            for (Enumeration<? extends ZipEntry> all = file.entries(); all.hasMoreElements();) {
                ZipEntry entry = all.nextElement();
                names.add(entry.getName());
                if (entry.isDirectory()) {
                    continue;
                }
                CRC32 crc = new CRC32();
                try (InputStream in = file.getInputStream(entry)) {
                    for (int length = in.read(buffer); length >= 0; length = in.read(buffer)) {
                        crc.update(buffer, 0, length);
                    }
                }
                Long expected = checksums.get(entry.getName());
                if (expected == null || expected.longValue() != crc.getValue()) {
                    throw new IOException("the zip file does not hold what was read: " + entry.getName());
                }
            }
        }
        if (!names.equals(new ArrayList<>(checksums.keySet()))) {
            throw new IOException("the zip file does not have the entries that were written");
        }
    }

    /**
     * site.xml as it is when it is not built: the qualifier of every feature, in its URL
     * and in its version, is "qualifier". Only that part changes, byte for byte, so a
     * site.xml that was not built before the build comes back unchanged.
     */
    private static byte[] unbuilt(byte[] siteXml) {
        // One byte is one char in ISO-8859-1, whatever the encoding of the file is.
        String text = new String(siteXml, StandardCharsets.ISO_8859_1);
        text = Pattern.compile("(<feature\\b[^>]*?\\burl=\"features/[^\"]*_\\d+\\.\\d+\\.\\d+)\\.[^\"]*\\.jar\"",
                Pattern.DOTALL).matcher(text).replaceAll("$1." + QUALIFIER + ".jar\"");
        text = Pattern.compile("(<feature\\b[^>]*?\\bversion=\"\\d+\\.\\d+\\.\\d+)\\.[^\"]*\"",
                Pattern.DOTALL).matcher(text).replaceAll("$1." + QUALIFIER + "\"");
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    /** Deletes a file, or a directory with everything in it. A link is deleted, not followed. */
    private static void deleteTree(Path path) throws IOException {
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            List<Path> children = new ArrayList<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(path)) {
                for (Path child : stream) {
                    children.add(child);
                }
            }
            for (Path child : children) {
                deleteTree(child);
            }
        }
        Files.deleteIfExists(path);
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
