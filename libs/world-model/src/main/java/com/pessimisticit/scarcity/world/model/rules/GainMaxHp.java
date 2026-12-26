package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;

/**
 * {@code gain-max-hp}: {@code entity}'s max hp rises by {@code share} of it for good, hp keeping its share of it
 * ({@link Growth#withMaxHp}).
 */
public final class GainMaxHp extends CreatureEffect<GainMaxHp.Params> {

    public static final GainMaxHp INSTANCE = new GainMaxHp();

    private GainMaxHp() {
        super("gain-max-hp", Params.class, MessageType.ITEM);
    }

    public record Params(@JsonProperty(required = true) String entity,
            @JsonProperty(required = true) double share) implements OnCreature {
        public Params {
            Check.of("entity").text(entity);
            Check.of("share").positive(share);
        }
    }

    public record Result(double maxHpBefore, double maxHpAfter, double hp) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        if (creature.maxHp() == null) {
            ctx.result(new Skipped("no max hp"));
            return;
        }
        Entity after = new Growth(creature).withMaxHp(creature.maxHp() * (1 + params.share()));
        ctx.update(id, _ -> after);
        ctx.result(new Result(creature.maxHp(), after.maxHp(), after.hp()));
    }
}
