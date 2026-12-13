package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.obj.testsupport.HtTestConfig;
import org.junit.Before;
import org.junit.Test;

import static com.hitorro.obj.core.solr.PlanFlagTestSupport.DOC;
import static com.hitorro.obj.core.solr.PlanFlagTestSupport.withEngine;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * HITORRO-72: with {@code -Dhitorro.projection.engine=PLAN}, {@link JVS2JVSRemoveMapper#apply} returns
 * the same source object with the same final JSON as the legacy path, for the default (basic),
 * explicit and empty tag selections; with the flag unset nothing changes.
 */
public class JVS2JVSRemoveMapperPlanDifferentialTest {

    @Before
    public void requireCoreTypes() {
        HtTestConfig.assumeCoreTypes();
    }

    private static String run(boolean plan, String... tags) {
        Type t = PlanFlagTestSupport.type();
        JVS doc = JVS.read(DOC);
        doc.setType(t);
        JVS result = withEngine(plan, () -> (tags == null ? new JVS2JVSRemoveMapper() : new JVS2JVSRemoveMapper(tags)).apply(doc));
        assertSame("apply returns the document it was given", doc, result);
        return doc.getJsonNode().toString();
    }

    @Test
    public void defaultSelectionIsBasicPlusUntagged() {
        String legacy = run(false, (String[]) null);
        assertEquals(legacy, run(true, (String[]) null));
        assertFalse(legacy.contains("\"scratch\""));
        assertFalse(legacy.contains("\"plain\""));
        assertTrue(legacy.contains("\"tagged\":\"t\""));
    }

    @Test
    public void explicitTags() {
        String legacy = run(false, "special");
        assertEquals(legacy, run(true, "special"));
        assertFalse(legacy.contains("\"tagged\""));
        assertTrue(legacy.contains("\"scratch\":\"s\""));
    }

    @Test
    public void emptyTagsMeanBasic() {
        assertEquals(run(false), run(true));
        assertEquals(run(false, (String[]) null), run(true));
    }

    @Test
    public void flagUnsetIsUnchanged() {
        assertEquals(run(false, (String[]) null), run(false, (String[]) null));
        String before = run(false, (String[]) null);
        assertTrue(before.contains("\"keep\":\"k\""));
    }

    @Test
    public void documentWithoutTypeIsReturnedUntouchedUnderPlan() {
        JVS doc = JVS.read(DOC);
        JVS result = withEngine(true, () -> new JVS2JVSRemoveMapper().apply(doc));
        assertSame(doc, result);
        assertEquals(JVS.read(DOC).getJsonNode(), doc.getJsonNode());
    }

    @Test
    public void planCacheIsSharedAcrossMapperInstances() {
        Type t = PlanFlagTestSupport.type();
        withEngine(true, () -> {
            JVS a = JVS.read(DOC);
            a.setType(t);
            new JVS2JVSRemoveMapper().apply(a);
            int before = com.hitorro.jsontypesystem.projections.plan.ProjectionRunner.planCacheCount();
            JVS b = JVS.read(DOC);
            b.setType(t);
            new JVS2JVSRemoveMapper().apply(b);
            assertEquals(before, com.hitorro.jsontypesystem.projections.plan.ProjectionRunner.planCacheCount());
            return null;
        });
    }
}
