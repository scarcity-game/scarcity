package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Objects;
import tools.jackson.databind.node.ObjectNode;

/** An effect to run with its typed params, as an action or another effect sets it off. */
public record EffectCall<P extends Record>(Effect<P> effect, P params) {

    public EffectCall {
        Objects.requireNonNull(effect, "effect");
        Objects.requireNonNull(params, "params");
    }

    /** The effect's name, for the log. */
    public String type() {
        return effect.name();
    }

    /** The params as the log writes them. */
    public ObjectNode paramsJson() {
        return WorldJson.MODEL.toObject(params);
    }

    /** The effect's tag in the log, from the area before it runs (docs/log.md, "Messages"). */
    public LogTag logTag(AreaView areaView, String source) {
        return effect.logTag(params, areaView, source);
    }

    public void run(EffectContext ctx) {
        effect.run(params, ctx);
    }
}
