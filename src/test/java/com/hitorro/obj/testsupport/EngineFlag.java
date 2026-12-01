package com.hitorro.obj.testsupport;

import com.hitorro.jsontypesystem.projections.plan.ProjectionEngine;

/**
 * Saves {@code hitorro.projection.engine} and puts it back afterwards, so a test that switches
 * engines leaves a run started with {@code -Dhitorro.projection.engine=PLAN} still on PLAN.
 */
public final class EngineFlag {

    private final String saved;

    private EngineFlag(String saved) {
        this.saved = saved;
    }

    public static EngineFlag save() {
        return new EngineFlag(System.getProperty(ProjectionEngine.PROPERTY));
    }

    public void restore() {
        if (saved == null) {
            System.clearProperty(ProjectionEngine.PROPERTY);
        } else {
            System.setProperty(ProjectionEngine.PROPERTY, saved);
        }
    }

    public static void usePlan() {
        System.setProperty(ProjectionEngine.PROPERTY, ProjectionEngine.PLAN_VALUE);
    }

    public static void useLegacy() {
        System.clearProperty(ProjectionEngine.PROPERTY);
    }
}
