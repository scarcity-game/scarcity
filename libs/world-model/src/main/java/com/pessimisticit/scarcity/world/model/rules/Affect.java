package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import com.pessimisticit.scarcity.world.model.TimedEffect;

/**
 * {@code affect}: what {@code effectTemplate} says works on {@code entity} from now on, together with what is left of
 * the same kind (docs/creatures.md, "Timed effects"). Nothing else ends or counts it down but the rules that use it up:
 * every rule that reads a number looks at the time.
 */
public final class Affect extends CreatureEffect<Affect.Params> {

    public static final Affect INSTANCE = new Affect();

    private Affect() {
        super("affect", Params.class, MessageType.ITEM);
    }

    public record Params(
            @JsonProperty(required = true) String entity,
            @JsonProperty(required = true) EffectTemplate effectTemplate) implements OnCreature {
        public Params {
            Check.of("entity").text(entity);
            Check.of("effectTemplate").required(effectTemplate);
        }
    }

    /** The effect as it works on it now; {@code again}: one of the kind worked on it already. */
    public record Result(TimedEffect timedEffect, boolean again) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        double now = ctx.time();
        String kind = params.effectTemplate().name();
        boolean again = creature.timedEffects(now).stream().anyMatch(effect -> effect.name().equals(kind));
        double maxHp = creature.maxHp() == null ? 0.0 : creature.maxHp();
        Creature affected = creature.withEffect(params.effectTemplate().on(maxHp, now), now);
        ctx.update(id, _ -> affected);
        TimedEffect works = affected.timedEffects(now).stream()
                .filter(effect -> effect.name().equals(kind)).findFirst().orElseThrow();
        ctx.result(new Result(works, again));
    }
}
