package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import java.util.Map;

/**
 * {@code affect}: the timed effect {@code name} works on {@code entity} for {@code seconds}, from now, or for that much
 * longer when it works already (docs/creatures.md, "Timed effects"). Nothing ends it: every rule that reads a number
 * looks at the time.
 */
public final class Affect extends CreatureEffect<Affect.Params> {

    public static final Affect INSTANCE = new Affect();

    private Affect() {
        super("affect", Params.class, MessageType.ITEM);
    }

    public record Params(
            @JsonProperty(required = true) String entity,
            @JsonProperty(required = true) String name,
            @JsonProperty(required = true) double seconds,
            @JsonProperty(required = true) Map<Capacity, Double> changes) implements OnCreature {
        public Params {
            Check.text(entity, "entity");
            Check.text(name, "name");
            Check.positive(seconds, "seconds");
            changes = TimedEffect.checked(changes);
        }
    }

    /** {@code longer}: it worked already. */
    public record Result(double until, boolean longer) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        double now = ctx.time();
        double from = creature.timedEffects(now).stream().filter(effect -> effect.name().equals(params.name()))
                .mapToDouble(TimedEffect::until).findFirst().orElse(now);
        TimedEffect effect = new TimedEffect(params.name(), from + params.seconds(), params.changes());
        ctx.update(id, _ -> creature.withTimedEffect(effect));
        ctx.result(new Result(effect.until(), from > now));
    }
}
