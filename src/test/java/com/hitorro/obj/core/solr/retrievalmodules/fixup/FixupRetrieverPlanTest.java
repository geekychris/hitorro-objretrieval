package com.hitorro.obj.core.solr.retrievalmodules.fixup;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.obj.core.solr.PlanFlagTestSupport;
import com.hitorro.obj.testsupport.HtTestConfig;
import com.hitorro.util.core.iterator.AbstractIterator;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.hitorro.obj.core.solr.PlanFlagTestSupport.withEngine;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * HITORRO-72: {@code FixupRetriever.appendRetriever} with remove / add / enrichtags / removetags
 * yields the same documents under legacy and under {@code -Dhitorro.projection.engine=PLAN}.
 */
public class FixupRetrieverPlanTest {

    @Before
    public void requireCoreTypes() {
        HtTestConfig.assumeCoreTypes();
    }

    /** core_sysobject is a registered type (the core types fixture), so the doc's own type key resolves. */
    private static final String RESULT_DOC = "{\"doc\":{\"type\":\"core_sysobject\",\"drop\":\"d\","
            + "\"title\":{\"mls\":[{\"lang\":\"en\",\"text\":\"hello world\"}]}}}";

    private static List<String> run(boolean plan, String fixupJson) {
        return withEngine(plan, () -> {
            JVS query = JVS.read("{\"fixup\":" + fixupJson + "}");
            List<JVS> docs = new ArrayList<>();
            JVS result = JVS.read(RESULT_DOC);
            docs.add(result);
            Iterator<JVS> it = docs.iterator();
            AbstractIterator<JVS> source = new AbstractIterator<JVS>() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public JVS next() {
                    return it.next();
                }
            };
            AbstractIterator<JVS> fixed = new FixupRetriever().appendRetriever(source, query, null);
            List<String> out = new ArrayList<>();
            while (fixed.hasNext()) {
                out.add(fixed.next().getDoc().getJsonNode().toString());
            }
            return out;
        });
    }

    private static void sameUnderBoth(String fixup) {
        List<String> legacy = run(false, fixup);
        assertEquals(1, legacy.size());
        assertEquals(legacy, run(true, fixup));
    }

    @Test
    public void removeAndAdd() {
        sameUnderBoth("{\"remove\":[\"drop\"],\"add\":[\"extra\"]}");
    }

    @Test
    public void enrichTags() {
        sameUnderBoth("{\"enrichtags\":[\"special\"]}");
    }

    @Test
    public void removeTags() {
        sameUnderBoth("{\"removetags\":[\"special\"]}");
        assertFalse(run(true, "{\"remove\":[\"drop\"]}").get(0).contains("\"drop\""));
    }

    /** core_mlselem's enrich groups are tagged (hash, pos, segmented, ...); these select real fields. */
    @Test
    public void realTagsFromTheCoreTypes() {
        sameUnderBoth("{\"removetags\":[\"hash\"]}");
        sameUnderBoth("{\"enrichtags\":[\"hash\"]}");
        sameUnderBoth("{\"enrichtags\":[\"hash\"],\"removetags\":[\"hash\"]}");
    }

    @Test
    public void everythingTogether() {
        sameUnderBoth("{\"remove\":[\"drop\"],\"add\":[\"extra\"],\"enrichtags\":[\"basic\"],\"removetags\":[\"special\"]}");
    }
}
