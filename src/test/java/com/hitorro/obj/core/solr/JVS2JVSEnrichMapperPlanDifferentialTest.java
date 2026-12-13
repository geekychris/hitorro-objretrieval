package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.jsontypesystem.projections.plan.ProjectionRunner;
import com.hitorro.obj.testsupport.HtTestConfig;
import org.junit.Before;
import org.junit.Test;

import static com.hitorro.obj.core.solr.PlanFlagTestSupport.DOC;
import static com.hitorro.obj.core.solr.PlanFlagTestSupport.withEngine;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** HITORRO-72: {@link JVS2JVSEnrichMapper#apply} under the PLAN flag returns the same object and JSON as legacy. */
public class JVS2JVSEnrichMapperPlanDifferentialTest {

    @Before
    public void requireCoreTypes() {
        HtTestConfig.assumeCoreTypes();
    }

    private static String run(boolean plan, String... tags) {
        JVS doc = JVS.read(DOC);
        doc.setType(PlanFlagTestSupport.type());
        JVS result = withEngine(plan, () -> (tags == null ? new JVS2JVSEnrichMapper() : new JVS2JVSEnrichMapper(tags)).apply(doc));
        assertSame(doc, result);
        return doc.getJsonNode().toString();
    }

    @Test
    public void defaultExplicitAndEmptyTagsMatchLegacy() {
        assertEquals(run(false, (String[]) null), run(true, (String[]) null));
        assertEquals(run(false, "special"), run(true, "special"));
        assertEquals(run(false), run(true));
    }

    @Test
    public void planCacheIsSharedAcrossMapperInstances() {
        Type t = PlanFlagTestSupport.type();
        withEngine(true, () -> {
            JVS a = JVS.read(DOC);
            a.setType(t);
            new JVS2JVSEnrichMapper().apply(a);
            int before = ProjectionRunner.planCacheCount();
            JVS b = JVS.read(DOC);
            b.setType(t);
            new JVS2JVSEnrichMapper().apply(b);
            assertEquals(before, ProjectionRunner.planCacheCount());
            return null;
        });
    }

    @Test
    public void flagUnsetTakesTheLegacyPath() {
        assertTrue(run(false, (String[]) null).contains("\"keep\":\"k\""));
    }
}
