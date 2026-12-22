import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

/**
 * Offline JDK 21 build for the installed, mapped NeoForge 1.21.1 client.
 * Invoke from the project root. Only build/ receives persistent output.
 */
public final class Build {
    static final Path MAIN = Path.of("src/main/java");
    static final Path TEST = Path.of("src/test/java");
    static final Path INTEGRATION = Path.of("src/integration/java");
    static final Path RES = Path.of("src/main/resources");
    static final String[] LIBRARIES = {
        "neoforge-21.1.268-client.jar", "neoforge-21.1.268-universal.jar",
        "client-1.21.1-20240808.144430-srg.jar", "loader-4.0.45.jar",
        "brigadier-1.3.10.jar", "logging-1.2.7.jar", "gson-2.10.1.jar",
        "bus-8.0.5.jar", "mergetool-2.0.0-api.jar", "joml-1.10.5.jar", "slf4j-api-2.0.9.jar",
        "guava-32.1.2-jre.jar"
    };
    static final String[] MODS = {
        "sable-neoforge-1.21.1-2.0.7.jar",
        "journeymap-neoforge-1.21.1-6.0.11.jar",
        "create-1.21.1-6.0.10.jar",
        "copycats-3.0.11+mc.1.21.1-neoforge.jar"
    };
    static final String[] NESTED = {
        "sable-companion-common-1.21.1-1.6.0.jar",
        "journeymap-api-neoforge-2.0.0-1.21.1.jar",
        "ponder-neoforge-1.0.82+mc1.21.1.jar"
    };

    public static void main(String[] args) throws Exception {
        boolean check = args.length == 1 && args[0].equals("check");
        if (!check && args.length != 2) {
            System.err.println("Usage: java Build.java check  OR  java Build.java <libraries> <mods>");
            System.exit(2);
        }
        if (!Files.isDirectory(MAIN)) throw new IOException("Run from the root of the source project.");
        Path temp = Files.createTempDirectory("sablecharts-build-");
        try {
            Path classes = Files.createDirectory(temp.resolve("classes"));
            List<Path> cp = check ? List.of() : classpath(Path.of(args[0]), Path.of(args[1]), temp);
            List<Path> sources = sources(MAIN);
            if (check) {
                var core = List.of("Layout.java", "Options.java", "Projection.java", "Cloud.java", "Depth.java");
                sources = sources.stream().filter(p -> core.contains(p.getFileName().toString())).toList();
            }
            compile(sources, classes, cp);
            Path tests = Files.createDirectory(temp.resolve("tests"));
            compile(sources(TEST), tests, List.of(classes));
            try (var loader = new URLClassLoader(new URL[] {tests.toUri().toURL(), classes.toUri().toURL()},
                    ClassLoader.getPlatformClassLoader())) {
                loader.loadClass("lowa.charts.Tests").getMethod("main", String[].class)
                        .invoke(null, (Object) new String[0]);
            }
            if (!check) {
                var testCp = new ArrayList<>(cp);
                testCp.addFirst(classes);
                compile(sources(INTEGRATION), tests, testCp);
                testCp.addFirst(tests);
                var urls = new ArrayList<URL>();
                for (Path file : testCp) urls.add(file.toUri().toURL());
                try (var loader = new URLClassLoader(urls.toArray(URL[]::new),
                        ClassLoader.getPlatformClassLoader())) {
                    loader.loadClass("lowa.charts.MapApiTest").getMethod("main", String[].class)
                            .invoke(null, (Object) new String[0]);
                }
                pack(classes, temp);
            }
        } finally {
            try (var files = Files.walk(temp)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static List<Path> classpath(Path libraries, Path mods, Path temp) throws IOException {
        var cp = new ArrayList<Path>();
        try (var stream = Files.walk(libraries)) {
            var jars = stream.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".jar")).toList();
            for (String name : LIBRARIES) {
                var matches = jars.stream().filter(p -> p.getFileName().toString().equals(name)).toList();
                if (matches.size() != 1) throw new IOException("Need one copy of " + name + " under " + libraries);
                cp.add(matches.getFirst());
            }
        }
        for (int i = 0; i < MODS.length; i++) {
            Path mod = mods.resolve(MODS[i]);
            // CurseForge replaces '+' in this release's filename with a hyphen.
            if (!Files.isRegularFile(mod) && MODS[i].startsWith("copycats-")) {
                mod = mods.resolve(MODS[i].replace('+', '-'));
            }
            if (!Files.isRegularFile(mod)) throw new IOException("Missing compile dependency " + mod);
            cp.add(mod);
            if (i >= NESTED.length) continue;
            try (var jar = new ZipFile(mod.toFile())) {
                var entry = jar.getEntry("META-INF/jarjar/" + NESTED[i]);
                if (entry == null) throw new IOException("Expected " + NESTED[i] + " in " + mod);
                Path dest = temp.resolve(NESTED[i]);
                try (var input = jar.getInputStream(entry)) {
                    Files.copy(input, dest);
                }
                cp.add(dest);
            }
        }
        return cp;
    }

    private static List<Path> sources(Path root) throws IOException {
        try (var files = Files.walk(root)) {
            return files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    private static void compile(List<Path> files, Path output, List<Path> cp) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IOException("A full JDK 21 installation is required.");
        try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            manager.setLocationFromPaths(StandardLocation.CLASS_PATH, cp);
            manager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
            var options = List.of("--release", "21", "-proc:none", "-encoding", "UTF-8",
                    "-Xlint:all,-classfile,-path,-processing", "-Werror");
            var task = compiler.getTask(null, manager, null, options, null, manager.getJavaFileObjectsFromPaths(files));
            if (!task.call()) throw new IOException("Compilation failed");
        }
    }

    private static void pack(Path classes, Path temp) throws Exception {
        String metadata = Files.readString(RES.resolve("META-INF/neoforge.mods.toml"));
        var m = Pattern.compile("(?m)^version=\"([0-9]+[.][0-9]+[.][0-9]+)\"").matcher(metadata);
        if (!m.find()) throw new IOException("Missing mod version");
        String version = m.group(1);
        String filename = "SableBlockCharts-" + version + "+mc1.21.1-neoforge.jar";
        var entries = new TreeMap<String, Path>();
        for (Path root : List.of(classes, RES)) {
            try (var files = Files.walk(root)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    String name = root.relativize(file).toString().replace('\\', '/');
                    if (name.endsWith(".class") && name.startsWith("lowa/charts/")
                            || name.equals("META-INF/neoforge.mods.toml")
                            || name.equals("sablecharts.png")
                            || name.equals("assets/sablecharts/lang/en_us.json")
                            || name.equals("assets/sablecharts/lang/ru_ru.json")) {
                        entries.put(name, file);
                    }
                }
            }
        }
        if (!entries.containsKey("sablecharts.png")) throw new IOException("Missing mod icon.");
        entries.put("META-INF/LICENSE", Path.of("LICENSE"));
        Path jar = temp.resolve(filename);
        try (var out = new JarOutputStream(Files.newOutputStream(jar))) {
            add(out, "META-INF/MANIFEST.MF", ("Manifest-Version: 1.0\r\nImplementation-Title: Sable Block Charts\r\n"
                    + "Implementation-Version: " + version + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            for (var entry : entries.entrySet()) add(out, entry.getKey(), Files.readAllBytes(entry.getValue()));
        }
        Path target = Files.createDirectories(Path.of("build")).resolve(filename);
        Files.copy(jar, target, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("Built " + target);
        System.out.println("SHA-256 " + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(target))));
    }

    private static void add(JarOutputStream out, String name, byte[] bytes) throws IOException {
        var entry = new JarEntry(name);
        entry.setTimeLocal(LocalDateTime.of(2026, 12, 22, 0, 0));
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }
}
