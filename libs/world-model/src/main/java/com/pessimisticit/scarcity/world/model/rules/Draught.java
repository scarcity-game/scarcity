package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import java.util.List;

/**
 * What drinking a potion does (docs/items.md, "Potions"): effects, all but whom they are on. The rule that has it
 * drunk triggers {@link #on} and asks nothing else, so a new potion is a new item class, and a new sort of potion one
 * more record here. Its components are what a client tells the player before it is drunk.
 */
public sealed interface Draught {

    /** The effects it sets off on {@code drinker}, in order. */
    List<EffectCall<?>> on(String drinker);

    /** The name of the first, by which a client finds its words. */
    @JsonProperty("effect")
    String effect();

    /** Gives back {@code amount} of hp at once, and then works as {@code effectTemplate} says. */
    record Heals(Amount amount, EffectTemplate effectTemplate) implements Draught {
        public Heals {
            Check.of("amount").required(amount);
            Check.of("effectTemplate").required(effectTemplate);
        }

        @Override
        public List<EffectCall<?>> on(String drinker) {
            return List.of(Heal.INSTANCE.call(new Heal.Params(drinker, amount)),
                    Affect.INSTANCE.call(new Affect.Params(drinker, effectTemplate)));
        }

        @Override
        public String effect() {
            return Heal.INSTANCE.name();
        }
    }

    /** Works for a while as {@code effectTemplate} says. */
    record Lasts(EffectTemplate effectTemplate) implements Draught {
        public Lasts {
            Check.of("effectTemplate").required(effectTemplate);
        }

        @Override
        public List<EffectCall<?>> on(String drinker) {
            return List.of(Affect.INSTANCE.call(new Affect.Params(drinker, effectTemplate)));
        }

        @Override
        public String effect() {
            return Affect.INSTANCE.name();
        }
    }

    /** Raises max hp by {@code share} of it, for good. */
    record GivesMaxHp(double share) implements Draught {
        @Override
        public List<EffectCall<?>> on(String drinker) {
            return List.of(GainMaxHp.INSTANCE.call(new GainMaxHp.Params(drinker, share)));
        }

        @Override
        public String effect() {
            return GainMaxHp.INSTANCE.name();
        }
    }

    /** Raises strength by {@code strength}, for good. */
    record GivesStrength(double strength) implements Draught {
        @Override
        public List<EffectCall<?>> on(String drinker) {
            return List.of(GainStrength.INSTANCE.call(new GainStrength.Params(drinker, strength)));
        }

        @Override
        public String effect() {
            return GainStrength.INSTANCE.name();
        }
    }

    /** Gives the experience of {@code levels} (a share of one) of the drinker's character level. */
    record GivesExperience(double levels) implements Draught {
        @Override
        public List<EffectCall<?>> on(String drinker) {
            return List.of(GainExperience.INSTANCE.call(new GainExperience.Params(drinker, levels)));
        }

        @Override
        public String effect() {
            return GainExperience.INSTANCE.name();
        }
    }
}
