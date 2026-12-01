package com.hitorro.obj.testsupport;

import com.hitorro.jsontypesystem.JsonTypeSystem;
import com.hitorro.jsontypesystem.SolrFieldTypes;
import org.junit.Assume;

import java.io.File;

/**
 * Shared gate for tests that need HiTorro type configuration: the core types
 * ({@code core_string}, ...) from {@code $HT_BIN/config/types/*.json} and, for the index kind,
 * {@code $HT_BIN/config/jsonconfigs/solr_fields.json}. Nothing is read from the classpath. Surefire
 * does not set {@code HT_BIN} here, so a plain checkout has neither unless {@link HtBinFallback}
 * supplies them. Tests call {@link #assumeCoreTypes()} or {@link #assumeIndexConfig()} first, so
 * that a run without them skips (with a line on stderr) instead of failing with
 * "Field.getType() is null".
 */
public final class HtTestConfig {

    private HtTestConfig() {
    }

    /** {@code HT_BIN} resolved the way {@code EnvCore.getBin()} resolves it. */
    public static File configuredBin() {
        String p = System.getProperty("HT_BIN");
        if (p == null) p = System.getProperty("ht.bin");
        if (p == null) p = System.getenv("HT_BIN");
        if (p == null) p = System.getProperty("user.dir");
        return new File(p);
    }

    static boolean hasCoreTypes(File bin) {
        return new File(bin, "config/types/core_string.json").isFile();
    }

    public static boolean coreTypesAvailable() {
        try {
            return JsonTypeSystem.getMe().getType("core_string") != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean solrFieldTypesAvailable() {
        try {
            return SolrFieldTypes.solrFieldTypeCache.get() != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Skips the calling test unless the core types load. */
    public static void assumeCoreTypes() {
        skipUnless(coreTypesAvailable(), "HiTorro core types (core_string) are not in "
                + new File(configuredBin(), "config/types") + "; run with -DargLine=-DHT_BIN=<hitorro-all checkout>");
    }

    /** Skips the calling test unless the core types and {@code solr_fields.json} both load. */
    public static void assumeIndexConfig() {
        assumeCoreTypes();
        skipUnless(solrFieldTypesAvailable(), "no solr_fields.json in "
                + new File(configuredBin(), "config/jsonconfigs") + "; the index kind cannot build a plan without it");
    }

    private static void skipUnless(boolean condition, String reason) {
        if (!condition) {
            // A skipped JUnit 4 test is easy to miss in a long log, so say it on stderr as well.
            System.err.println("SKIPPING: " + reason);
        }
        Assume.assumeTrue(reason, condition);
    }
}
