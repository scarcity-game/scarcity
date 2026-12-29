package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Growth;

/** {@code gain-strength}: {@code entity}'s strength rises by {@code strength} for good, and max hp with it. */
public final class GainStrength extends CreatureEffect<GainStrength.Params> {

    public static final GainStrength INSTANCE = new GainStrength();

    private GainStrength() {
        super("gain-strength", Params.class, MessageType.ITEM);
    }

    public record Params(@JsonProperty(required = true) String entity,
            @JsonProperty(required = true) double strength) implements OnCreature {
        public Params {
            Check.of("entity").text(entity);
            Check.of("strength").positive(strength);
        }
    }

    public record Result(double strengthBefore, double strengthAfter) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        if (creature.attributes() == null) {
            ctx.result(new Skipped("no attributes"));
            return;
        }
        Attributes after = new AttributeGains(params.strength(), 0.0, 0.0).added(creature.attributes());
        ctx.update(id, _ -> new Growth(creature).withAttributes(after));
        ctx.result(new Result(creature.attributes().strength(), after.strength()));
    }
}
