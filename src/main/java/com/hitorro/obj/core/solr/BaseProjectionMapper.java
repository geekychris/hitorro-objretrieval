package com.hitorro.obj.core.solr;

import com.hitorro.jsontypesystem.BaseT;
import com.hitorro.jsontypesystem.Group;
import com.hitorro.jsontypesystem.JVS;
import com.hitorro.jsontypesystem.Type;
import com.hitorro.jsontypesystem.executors.BaseProjectionFactoryMapper;
import com.hitorro.jsontypesystem.executors.ExecutionBuilder;
import com.hitorro.jsontypesystem.executors.ExecutorAction;
import com.hitorro.jsontypesystem.executors.ProjectionContext;
import com.hitorro.util.core.ArrayUtil;
import com.hitorro.util.core.ListUtil;
import com.hitorro.util.core.events.cache.HashCache;
import com.hitorro.util.core.iterator.mappers.BaseMapper;
import com.hitorro.util.core.map.MapUtil;
import com.hitorro.util.core.string.StringUtil;
import com.hitorro.util.core.thread.ThreadStash;
import com.hitorro.util.json.keys.propaccess.PropaccessError;

import java.util.List;
import java.util.Set;
import com.hitorro.jsontypesystem.projections.plan.PlanOutputs;
import com.hitorro.jsontypesystem.projections.plan.ProjectionRunner;
import com.hitorro.jsontypesystem.projections.plan.TagSelection;

import java.util.function.Predicate;

public abstract class BaseProjectionMapper<ACTION extends ExecutorAction> extends BaseMapper<JVS, JVS> {
    protected ThreadStash<ProjectionContext> ts = new ThreadStash<ProjectionContext>() {
        @Override
        public ProjectionContext getNew() {
            return new ProjectionContext();
        }
    };

    protected HashCache<Type, ExecutionBuilder> cache;
    private String[] tags;

    protected abstract HashCache<Type, ExecutionBuilder> getCache();

    protected void setCache(String... tags) {
        this.tags = tags;
        BaseProjectionFactoryMapper mapper = getMapper();
        if (ArrayUtil.nullOrEmpty(tags)) {
            String[] basic = {"basic"};
            mapper.setPredicate(mapper.getPredicate().and(new GroupTagPredicated(basic).or(new GroupTagNull())));
        } else {
            mapper.setPredicate(mapper.getPredicate().and(new GroupTagPredicated(tags).or(new GroupTagNull())));
        }
        // Use a unique cache key that includes the tag set to avoid collisions
        String cacheKey = buildCacheKey(tags);
        mapper.setCacheKey(cacheKey);
        cache = Type.getExecBuilderCache(cacheKey, mapper);
    }

    private String buildCacheKey(String[] tags) {
        if (ArrayUtil.nullOrEmpty(tags)) {
            return getClass().getSimpleName() + ":basic";
        }
        StringBuilder sb = new StringBuilder(getClass().getSimpleName());
        sb.append(':');
        for (int i = 0; i < tags.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(tags[i]);
        }
        return sb.toString();
    }

    public abstract BaseProjectionFactoryMapper<ACTION> getMapper();

    /**
     * HITORRO-72: the PLAN-engine path, taken only when {@code -Dhitorro.projection.engine=PLAN} is set.
     * Runs the registered kind through {@code ProjectionRunner} with this mapper's own tag rule
     * (no tags: basic plus untagged groups) and lets it edit {@code jvs} in place, as legacy does.
     * A document without a type is returned as is.
     */
    protected JVS projectWithPlan(String kind, JVS jvs) {
        Type type = jvs.getType();
        if (type == null) {
            return jvs;
        }
        ProjectionRunner.run(kind, type, jvs, PlanOutputs.create().editSource(jvs),
                TagSelection.objretrievalDefault(tags));
        return jvs;
    }

    protected ProjectionContext project(final JVS jvs) {
        ProjectionContext pc = ts.get();
        pc.source = jvs;
        pc.target = new JVS();
        try {
            cache.get((Type) jvs.getType()).getCurrentNode().project(pc);
        } catch (PropaccessError propaccessError) {
            return null;
        }
        return pc;
    }
}


class GroupTagPredicated implements Predicate<BaseT> {
    private final Set<String> tags;

    public GroupTagPredicated(String[] tagsIn) {
        tags = MapUtil.getSet(tagsIn);
    }

    @Override
    public boolean test(final BaseT b) {
        if (b instanceof Group group) {
            for (String s : group.getTags()) {
                if (tags.contains(s)) {
                    return true;
                }
            }
        }

        return false;
    }
}

class GroupTagNull implements Predicate<BaseT> {
    public GroupTagNull() {
    }

    @Override
    public boolean test(final BaseT b) {
        if (b instanceof Group group) {
            List<String> tags = group.getTags();
            return ListUtil.nullOrEmpty(tags);
        }

        return false;
    }
}
