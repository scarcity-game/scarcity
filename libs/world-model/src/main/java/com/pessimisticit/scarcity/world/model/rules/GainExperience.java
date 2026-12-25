package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Progression;

/**
 * {@code gain-experience}: {@code entity} gets the experience of {@code levels}, a share of its character level
 * ({@link Progression#toNext}), counted and levelled up as {@code experience} does with a kill's.
 */
public final class GainExperience extends CreatureEffect<GainExperience.Params> {

    public static final GainExperience INSTANCE = new GainExperience(LevelUp.INSTANCE);

    private final Effect<LevelUp.Params> levelUp;

    private GainExperience(Effect<LevelUp.Params> levelUp) {
        super("gain-experience", Params.class, MessageType.EXPERIENCE);
        this.levelUp = levelUp;
    }

    public record Params(@JsonProperty(required = true) String entity, @JsonProperty(required = true) double levels) implements OnCreature {
        public Params {
            Check.text(entity, "entity");
            Check.positive(levels, "levels");
        }
    }

    /** {@code share}: the experience it got. */
    public record Result(double share, double levelBefore, double levelAfter) {
    }

    @Override
    void apply(Params params, String id, Creature creature, EffectContext ctx) {
        if (creature.attributes() == null) {
            ctx.result(new Skipped("no attributes"));
            return;
        }
        double before = creature.attributes().level();
        double share = params.levels() * Progression.toNext(Progression.characterLevel(before));
        ctx.result(new Result(share, before, Experience.gain(id, share, levelUp, ctx)));
    }
}
