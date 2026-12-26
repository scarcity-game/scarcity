package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;

/**
 * {@code heal}: {@code entity} gets back {@code amount} at once, up to its max hp. What the last blow
 * holds back of its regeneration stays held back.
 */
public final class Heal extends CreatureEffect<Heal.Params> {

    public static final Heal INSTANCE = new Heal();

    private Heal() {
        super("heal", Params.class, MessageType.ITEM);
    }

    public record Params(@JsonProperty(required = true) String entity,
            @JsonProperty(required = true) Amount amount) implements OnCreature {
        public Params {
            Check.of("entity").text(entity);
            Check.of("amount").required(amount);
        }
    }

    public record Result(double hpBefore, double hpAfter, double maxHp) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        if (creature.maxHp() == null) {
            ctx.result(new Skipped("no max hp"));
            return;
        }
        double after = Math.min(creature.maxHp(), creature.hp() + params.amount().of(creature.maxHp()));
        ctx.update(id, _ -> creature.withHp(after).asOf(ctx.time()));
        ctx.result(new Result(creature.hp(), after, creature.maxHp()));
    }
}
