package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.util.json.String2JsonMapper;
import com.hitorro.obj.testsupport.HtTestConfig;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * HITORRO-4: pins {@link JVS2SolrMapper#apply(JVS)}'s current behavior — it returns {@code pc.target},
 * a plain projected {@link JVS} (NOT a {@code SolrInputDocument}), built via
 * {@code IndexExecutionBuilderMapper} / {@code IndexerAction}, exercised through the real mapper
 * ({@code getMapper()} / {@code setCache()} / {@code project()}) rather than a hand-rolled plan.
 *
 * <p>Needs the core types and {@code solr_fields.json} under {@code HT_BIN} ({@code IndexerAction}
 * resolves a {@code SolrFieldType} per index method from it). {@link HtTestConfig#assumeIndexConfig()}
 * skips the tests, with a line on stderr, when they are missing; on a plain checkout
 * {@code HtBinFallback} supplies them.</p>
 */
public class JVS2SolrMapperCharacterizationTest {

    private static final String2JsonMapper jsonMapper = new String2JsonMapper();

    private static Type buildType(String json) {
        Type t = new Type();
        t.init(jsonMapper.apply(json));
        return t;
    }

    private static Type indexableType() {
        return buildType("""
                {"name": "jvs2solr_test", "fields": [
                  {"name": "title", "type": "core_string",
                   "groups": [{"name": "index", "method": "text"}]}
                ]}""");
    }

    @Before
    public void requireIndexConfig() {
        HtTestConfig.assumeIndexConfig();
    }

    @Test
    public void applyProjectsIntoANewTargetJVS_notASolrInputDocument() throws Exception {
        JVS2SolrMapper mapper = new JVS2SolrMapper();
        JVS doc = JVS.read("{\"title\": \"hello world\"}");
        doc.setType(indexableType());

        JVS result = mapper.apply(doc);

        assertNotNull(result);
        assertNotSame("apply() must return a projected target, not the mutated source", doc, result);
        // JVS2SolrMapper.apply ultimately returns pc.target -- a plain JVS, never a
        // org.apache.solr.common.SolrInputDocument.
        assertTrue(result instanceof JVS);
    }

    @Test
    public void sourceDocumentIsLeftUnmodified() throws Exception {
        JVS2SolrMapper mapper = new JVS2SolrMapper();
        JVS doc = JVS.read("{\"title\": \"hello world\"}");
        doc.setType(indexableType());

        mapper.apply(doc);

        // Unlike JVS2JVSRemoveMapper, the index projection writes to pc.target and never mutates
        // pc.source.
        assertEquals("hello world", doc.getString("title"));
    }
}
