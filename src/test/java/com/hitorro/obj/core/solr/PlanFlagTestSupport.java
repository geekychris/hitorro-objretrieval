package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.Type;
import com.hitorro.jsontypesystem.projections.plan.ProjectionEngine;
import com.hitorro.util.json.String2JsonMapper;

import java.util.function.Supplier;

/** Runs code with {@code hitorro.projection.engine} set or cleared, and puts the previous value back. */
public final class PlanFlagTestSupport {

    private PlanFlagTestSupport() {
    }

    public static final String TYPE_JSON = """
            {"name": "objretrieval_plan_test", "fields": [
              {"name": "scratch", "type": "core_string", "groups": [{"name": "enrich", "tags": ["basic"]}]},
              {"name": "tagged",  "type": "core_string", "groups": [{"name": "enrich", "tags": ["special"]}]},
              {"name": "plain",   "type": "core_string", "groups": [{"name": "enrich"}]},
              {"name": "keep",    "type": "core_string"}
            ]}""";

    public static final String DOC = "{\"scratch\":\"s\",\"tagged\":\"t\",\"plain\":\"p\",\"keep\":\"k\"}";

    public static Type type() {
        Type t = new Type();
        t.init(new String2JsonMapper().apply(TYPE_JSON));
        return t;
    }

    public static <T> T withEngine(boolean plan, Supplier<T> body) {
        String saved = System.getProperty(ProjectionEngine.PROPERTY);
        try {
            if (plan) {
                System.setProperty(ProjectionEngine.PROPERTY, ProjectionEngine.PLAN_VALUE);
            } else {
                System.clearProperty(ProjectionEngine.PROPERTY);
            }
            return body.get();
        } finally {
            if (saved == null) {
                System.clearProperty(ProjectionEngine.PROPERTY);
            } else {
                System.setProperty(ProjectionEngine.PROPERTY, saved);
            }
        }
    }
}
