package com.hitorro.obj.testsupport;

import org.junit.runner.Description;
import org.junit.runner.notification.RunListener;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Supplies HiTorro type configuration to a test run whose {@code HT_BIN} has none.
 *
 * <p>Registered as a surefire JUnit 4 {@code listener} in the pom, so surefire creates it before any
 * test class runs. If {@code $HT_BIN/config/types} has no {@code core_string.json}, it builds a
 * temporary {@code HT_BIN} from the core type definitions the hitorro-jsontypesystem jar ships under
 * {@code config/types/}, plus this module's {@code testsupport/ht-config} test resources
 * ({@code jsonconfigs/solr_fields.json}), and sets {@code HT_BIN} to it. That must happen before
 * {@code JsonTypeSystem} and {@code SolrFieldTypes} load, because their caches fix the config
 * directory at class-load time. With {@code -DHT_BIN=<hitorro-all checkout>} (or
 * {@code -Dhitorro.test.noFixture=true}) it does nothing.</p>
 */
public class HtBinFallback extends RunListener {

    static final String CORE_TYPES = "config/types";
    static final String MODULE_CONFIG = "com/hitorro/obj/testsupport/ht-config";

    private static boolean done;

    public HtBinFallback() {
        install();
    }

    @Override
    public void testRunStarted(Description description) {
        install();
    }

    static synchronized void install() {
        if (done) {
            return;
        }
        done = true;
        if (Boolean.getBoolean("hitorro.test.noFixture")) {
            return;
        }
        File bin = HtTestConfig.configuredBin();
        if (HtTestConfig.hasCoreTypes(bin)) {
            return;
        }
        try {
            Path root = Files.createTempDirectory("hitorro-test-bin");
            copyClasspathDir(CORE_TYPES, root.resolve(CORE_TYPES));
            copyClasspathDir(MODULE_CONFIG, root.resolve("config"));
            System.setProperty("HT_BIN", root.toString());
            System.err.println("[HtBinFallback] HT_BIN=" + bin + " has no config/types; using core types from "
                    + "hitorro-jsontypesystem's jar and " + MODULE_CONFIG + ", copied to " + root);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteRecursively(root)));
        } catch (Exception e) {
            System.err.println("[HtBinFallback] could not set up the test config, tests that need it "
                    + "will skip: " + e);
        }
    }

    static void copyClasspathDir(String resource, Path to) throws Exception {
        URL url = HtBinFallback.class.getClassLoader().getResource(resource);
        if (url == null) {
            throw new IOException("classpath resource not found: " + resource);
        }
        URI uri = url.toURI();
        if ("jar".equals(uri.getScheme())) {
            try (FileSystem fs = FileSystems.newFileSystem(uri, Map.of())) {
                copyTree(fs.getPath(resource), to);
            }
        } else {
            copyTree(Paths.get(uri), to);
        }
    }

    private static void copyTree(Path from, Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                Path target = to.resolve(from.relativize(f).toString());
                if (Files.isDirectory(f)) {
                    Files.createDirectories(target);
                } else if (!Files.exists(target)) {
                    Files.copy(f, target);
                }
            }
        }
    }

    private static void deleteRecursively(Path root) {
        try (Stream<Path> files = Files.walk(root)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // temp dir; best effort
        }
    }
}
