package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import java.util.Map;

/**
 * What drinking a potion does (docs/items.md, "Potions"): an effect, all but whom it is on. The rule that has it
 * drunk triggers {@link #on} and asks nothing else, so a new potion is a new item class, and a new sort of potion one
 * more record here. Its components are what a client tells the player before it is drunk.
 */
public sealed interface Draught {

    /** The effect it sets off on {@code drinker}. */
    EffectCall<?> on(String drinker);

    /** The name of that effect, by which a client finds its words. */
    @JsonProperty("effect")
    String effect();

    /** Gives back at once {@code share} of max hp. */
    record Heals(double share) implements Draught {
        @Override
        public EffectCall<?> on(String drinker) {
            return Heal.INSTANCE.call(new Heal.Params(drinker, share));
        }

        @Override
        public String effect() {
            return Heal.INSTANCE.name();
        }
    }

    /** Works for {@code seconds} as the {@link TimedEffect} {@code name}. */
    record Lasts(String name, double seconds, Map<Capacity, Double> changes) implements Draught {
        public Lasts {
            Check.positive(seconds, "seconds");
            changes = TimedEffect.checked(changes);
        }

        @Override
        public EffectCall<?> on(String drinker) {
            return Affect.INSTANCE.call(new Affect.Params(drinker, name, seconds, changes));
        }

        @Override
        public String effect() {
            return Affect.INSTANCE.name();
        }
    }

    /** Raises max hp by {@code share} of it, for good. */
    record GivesMaxHp(double share) implements Draught {
        @Override
        public EffectCall<?> on(String drinker) {
            return GainMaxHp.INSTANCE.call(new GainMaxHp.Params(drinker, share));
        }

        @Override
        public String effect() {
            return GainMaxHp.INSTANCE.name();
        }
    }

    /** Raises strength by {@code strength}, for good. */
    record GivesStrength(double strength) implements Draught {
        @Override
        public EffectCall<?> on(String drinker) {
            return GainStrength.INSTANCE.call(new GainStrength.Params(drinker, strength));
        }

        @Override
        public String effect() {
            return GainStrength.INSTANCE.name();
        }
    }

    /** Gives the experience of {@code levels} (a share of one) of the drinker's character level. */
    record GivesExperience(double levels) implements Draught {
        @Override
        public EffectCall<?> on(String drinker) {
            return GainExperience.INSTANCE.call(new GainExperience.Params(drinker, levels));
        }

        @Override
        public String effect() {
            return GainExperience.INSTANCE.name();
        }
    }
}
