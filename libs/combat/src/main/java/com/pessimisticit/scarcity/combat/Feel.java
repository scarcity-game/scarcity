package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;

/**
 * {@code feel}: {@code target}, a user's creature, was attacked by one it doesn't perceive (docs/actions.md, "Unseen
 * attacks"). Its params are all it learns, so they never say who attacked, how far away or where. It changes nothing.
 */
public final class Feel implements Effect<Feel.Params> {

    public static final Feel INSTANCE = new Feel();

    /**
     * What the target learns.
     *
     * @param direction roughly where the attack came from; null when from right there
     * @param hit whether it hit
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Params(
            @JsonProperty(required = true) String target,
            Compass direction,
            @JsonProperty(required = true) boolean hit) {

        public Params {
            Check.of("target").text(target);
        }
    }

    private Feel() {
    }

    @Override
    public String name() {
        return "feel";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ATTACK.involving(areaView, params.target());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        // The entry is the message.
    }
}
