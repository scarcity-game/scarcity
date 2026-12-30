package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.codex.mob.Humanoid;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.character.Race;
import java.util.Map;

/**
 * The human: a {@link Humanoid} body of 70 kg, quick rather than strong, growing evenly in every attribute, fighting
 * with the rules' fist, and as apt as any at every skill: the baseline other races are measured against. Its values
 * are tuned in {@code libs/combat-sim} (#1518).
 */
public final class Human implements Race {

    /** Its name, a human character's prototype. */
    public static final String NAME = "human";

    private static final Profile PROFILE = new Profile(Humanoid.CATEGORY, 70_000.0, 1.0, 10.0, 0.25, 12.0, 1.15,
            Progression.REGENERATION, new Attributes(1.0, 3.0, 5.0, 3.0), new AttributeGains(0.15, 0.15, 0.15),
            new Body(true), BloodColor.RED,
            new WeaponStats("unarmed", 1.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 1.0, 0.0, null));

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Profile profile() {
        return PROFILE;
    }

    @Override
    public Map<String, Double> aptitudeModifiers() {
        return Map.of();
    }
}
