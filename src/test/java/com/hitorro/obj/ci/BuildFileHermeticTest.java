package com.hitorro.obj.ci;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * The CI build must not write outside the checkout: Jenkins shares HOME between repositories, so
 * writing $HOME/.m2/settings.xml replaced the global Maven settings of every other build.
 */
public class BuildFileHermeticTest {
    private static final Path ROOT = Paths.get(System.getProperty("user.dir"));

    @Test
    public void buildFileDoesNotTouchHome() throws Exception {
        String build = new String(Files.readAllBytes(ROOT.resolve("cloudstack.build.yaml")), "UTF-8");
        assertFalse("cloudstack.build.yaml must not reference HOME", build.contains("HOME"));
        assertFalse("must not write ~/.m2", build.contains("~/.m2"));
    }

    @Test
    public void buildFileUsesRepositoryLocalSettingsAndCache() throws Exception {
        String build = new String(Files.readAllBytes(ROOT.resolve("cloudstack.build.yaml")), "UTF-8");
        assertTrue("mvn must pass -s .mvn/ci-settings.xml", build.contains("-s .mvn/ci-settings.xml"));
        assertTrue("mvn must use a repo-local cache", build.contains("-Dmaven.repo.local=\"$PWD/.mvn-repo\""));
        assertTrue(".mvn/ci-settings.xml must be committed", Files.isRegularFile(ROOT.resolve(".mvn/ci-settings.xml")));
    }
}
