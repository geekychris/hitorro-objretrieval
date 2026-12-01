package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.jsontypesystem.projections.plan.ProjectionEngine;
import com.hitorro.util.json.String2JsonMapper;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * HITORRO-4: {@code JVS2SolrMapper.getMapper()} returns a plain
 * {@code com.hitorro.jsontypesystem.executors.IndexExecutionBuilderMapper} — the same production
 * class jsontypesystem's own {@code IndexProjectionDifferentialTest} already differentially
 * proves — so once that mapper opts into the PLAN engine
 * ({@code IndexExecutionBuilderMapper#supportsPlanEngine() == true}), {@code JVS2SolrMapper}
 * inherits the switch transitively through {@code BaseProjectionMapper.project()} ->
 * {@code cache.get(type)} -> {@code mapper.apply(type)} -> {@code BaseProjectionFactoryMapper.apply()}.
 * No hitorro-objretrieval code change was needed for the dispatch itself.
 *
 * <p>This is a real gap in {@code JVS2SolrMapper}'s design worth calling out plainly, not papering
 * over: despite the class name, {@code apply()} never builds an
 * {@code org.apache.solr.common.SolrInputDocument} (see
 * {@link JVS2SolrMapperCharacterizationTest}) — this repo has no Solr-document-construction code
 * at all today, under either engine. So there is no separate "SolrSink" to port; the PLAN-engine
 * work that applies here is entirely the one {@code IndexExecutionBuilderMapper} already does.</p>
 *
 * <p>Needs the same {@code solr_fields.json}/{@code HT_BIN} config as
 * {@link JVS2SolrMapperCharacterizationTest} — skips loudly (not silently) if unavailable, same as
 * that class.</p>
 */
public class JVS2SolrMapperPlanEngineDifferentialTest {

    private static final String2JsonMapper jsonMapper = new String2JsonMapper();

    private static Type buildType(String json) {
        Type t = new Type();
        t.init(jsonMapper.apply(json));
        return t;
    }

    private static Type indexableType() {
        return buildType("""
                {"name": "jvs2solr_diff_test", "fields": [
                  {"name": "title", "type": "core_string",
                   "groups": [{"name": "index", "method": "text"}]},
                  {"name": "did", "type": "core_string",
                   "groups": [{"name": "index", "method": "identifier"}]}
                ]}""");
    }

    @After
    public void clearFlag() {
        System.clearProperty(ProjectionEngine.PROPERTY);
    }

    @Test
    public void legacyAndPlanEngineProduceTheSameProjectedTarget() throws Exception {
        // Deliberately two DISTINCT Type instances (Type has no equals/hashCode override, so
        // Type.getExecBuilderCache's shared-per-name HashCache<Type, ExecutionBuilder> keys by
        // object identity): reusing one Type object across both calls would let the cache's first
        // (legacy) build of the plan satisfy the second (PLAN) lookup without ever re-invoking
        // IndexExecutionBuilderMapper.apply() under the new flag state, making this test pass
        // even if the PLAN wiring were broken.
        String payload = "{\"title\": \"hello world\", \"did\": \"doc-1\"}";

        System.clearProperty(ProjectionEngine.PROPERTY);
        JVS legacyDoc = JVS.read(payload);
        legacyDoc.setType(indexableType());
        JVS legacyResult;
        try {
            legacyResult = new JVS2SolrMapper().apply(legacyDoc);
        } catch (IllegalStateException e) {
            JVS2SolrMapperCharacterizationTest.skipLoudly(e);
            return;
        }

        System.setProperty(ProjectionEngine.PROPERTY, ProjectionEngine.PLAN_VALUE);
        JVS planDoc = JVS.read(payload);
        planDoc.setType(indexableType());
        JVS planResult;
        try {
            planResult = new JVS2SolrMapper().apply(planDoc);
        } catch (IllegalStateException e) {
            JVS2SolrMapperCharacterizationTest.skipLoudly(e);
            return;
        }

        assertNotNull(legacyResult);
        assertNotNull(planResult);
        assertEquals(legacyResult.getJsonNode().toString(), planResult.getJsonNode().toString());
    }
}
