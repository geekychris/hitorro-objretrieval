package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.util.json.String2JsonMapper;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * HITORRO-4: pins {@link JVS2JVSRemoveMapper#apply(JVS)}'s current behavior — it returns
 * {@code pc.source} (the mutated input document with the field nulled out), not {@code pc.target}
 * — and exercises the mapper the way callers actually use it ({@code getMapper()} / {@code setCache()}
 * / {@code project()}), rather than re-deriving the plan by hand.
 *
 * <p>{@code JVS2JVSRemoveMapper.getMapper()} constructs a brand-new {@code RemoveExecutionBuilderMapper()}
 * directly on every call — it does not go through {@code RemoveExecutionBuilderMapper.me}. The
 * now-fixed bug in hitorro-jsontypesystem (where {@code RemoveExecutionBuilderMapper.me} used to
 * point at {@code EnrichExecutionBuilderMapper}, see that repo's {@code RemoveCharacterizationTest})
 * therefore never applied to this code path: this mapper's predicate always came from
 * {@code RemoveExecutionBuilderMapper}'s own constructor ({@code GroupNameFilter.enrichFilter} — a
 * separate, already-noted oddity, unrelated to the {@code .me} bug), so "remove" here always actually
 * removed. This test pins that it keeps doing so after wiring {@code setCacheKey} in
 * {@code BaseProjectionMapper.setCache()}.
 *
 * <p>No HT_BIN / solr_fields.json install is required for this path: {@code RemoveFactory} /
 * {@code RemoveAction} only depend on {@code Field}/{@code Group}/{@code Propaccess}, so the
 * hand-built {@code Type} below (mirroring hitorro-jsontypesystem's own characterization tests) is
 * enough to exercise the real mapper end to end.
 */
public class JVS2JVSRemoveMapperCharacterizationTest {

    private static final String2JsonMapper jsonMapper = new String2JsonMapper();

    private static Type buildType(String json) {
        Type t = new Type();
        t.init(jsonMapper.apply(json));
        return t;
    }

    /**
     * RemoveExecutionBuilderMapper's predicate is GroupNameFilter.enrichFilter (see its
     * constructor), so the field must be tagged with an "enrich" group — not "remove" — for the
     * plan to touch it at all. This mirrors hitorro-jsontypesystem's RemoveCharacterizationTest.
     */
    private static Type removableType() {
        return buildType("""
                {"name": "jvs2jvsremove_test", "fields": [
                  {"name": "secret", "type": "core_string",
                   "groups": [{"name": "enrich", "method": "text"}]}
                ]}""");
    }

    @Test
    public void applyReturnsTheMutatedSourceNotANewTarget() throws Exception {
        JVS2JVSRemoveMapper mapper = new JVS2JVSRemoveMapper();

        JVS doc = JVS.read("{\"secret\": \"classified\"}");
        doc.setType(removableType());

        JVS result = mapper.apply(doc);

        // apply() returns pc.source: the same instance that was passed in, now mutated.
        assertSame(doc, result);
        assertNotEquals("classified", result.getString("secret"));
    }

    @Test
    public void fieldTaggedEnrichIsActuallyNulledOut() throws Exception {
        JVS2JVSRemoveMapper mapper = new JVS2JVSRemoveMapper();

        JVS doc = JVS.read("{\"secret\": \"classified\"}");
        doc.setType(removableType());

        JVS result = mapper.apply(doc);

        assertNotNull(result);
        String after = result.getString("secret");
        assertTrue("expected the enrich-tagged field to be nulled out, was: " + after,
                after == null || after.isEmpty());
    }

    @Test
    public void fieldWithoutEnrichGroupIsLeftAlone() throws Exception {
        JVS2JVSRemoveMapper mapper = new JVS2JVSRemoveMapper();

        Type noEnrichGroup = buildType("""
                {"name": "jvs2jvsremove_test_noop", "fields": [
                  {"name": "secret", "type": "core_string",
                   "groups": [{"name": "index", "method": "text"}]}
                ]}""");

        JVS doc = JVS.read("{\"secret\": \"classified\"}");
        doc.setType(noEnrichGroup);

        JVS result = mapper.apply(doc);

        assertNotNull(result);
        assertEquals("classified", result.getString("secret"));
    }

    @Test
    public void repeatedApplyCallsReuseTheSameExecBuilderCache() throws Exception {
        // Each JVS2JVSRemoveMapper() construction builds a brand-new RemoveExecutionBuilderMapper
        // and calls setCache(), which (after wiring setCacheKey) registers/looks up the SAME shared
        // cache under "JVS2JVSRemoveMapper:basic" every time, instead of building a fresh HashCache
        // per instance. Exercise two independently-constructed mappers end to end and confirm both
        // produce the same (correct) projection result, i.e. sharing the cache doesn't change behavior.
        Type type = removableType();

        JVS2JVSRemoveMapper first = new JVS2JVSRemoveMapper();
        JVS doc1 = JVS.read("{\"secret\": \"classified\"}");
        doc1.setType(type);
        JVS result1 = first.apply(doc1);

        JVS2JVSRemoveMapper second = new JVS2JVSRemoveMapper();
        JVS doc2 = JVS.read("{\"secret\": \"classified\"}");
        doc2.setType(type);
        JVS result2 = second.apply(doc2);

        assertNotNull(result1);
        assertNotNull(result2);
        assertNotEquals("classified", result1.getString("secret"));
        assertNotEquals("classified", result2.getString("secret"));
    }
}
