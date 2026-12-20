package com.pessimisticit.scarcity.world.model.character;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.WeaponStats;

/**
 * A character's race (docs/resources.md, "Characters"): its body and what it is born with. One class each in
 * {@code libs/codex}, listed by the game's {@link com.pessimisticit.scarcity.world.model.Content}; its name is the
 * character's {@code prototype}, whose appearance is in {@code /appearances.json}.
 */
public interface Race {

    /** Its name, the {@code prototype} of a character of it. */
    String name();

    /** What a character of it starts from, before the draws that vary it. */
    Profile profile();

    /**
     * A race's values, in SI units (docs/resources.md): its body {@code category}, mass, speed, vision, radius, the
     * hp of a level-1 character, its attributes (level 1.0), body, blood and bare-handed weapon.
     */
    record Profile(String category, double mass, double speed, double vision, double radius, double hp,
            Attributes attributes, Body body, BloodColor bloodColor, WeaponStats naturalWeapon) {
        public Profile {
            Check.text(category, "category");
            Check.positive(mass, "mass");
            Check.positive(speed, "speed");
            Check.positive(vision, "vision");
            Check.positive(radius, "radius");
            Check.positive(hp, "hp");
            Check.required(attributes, "attributes");
            Check.required(naturalWeapon, "naturalWeapon");
        }
    }
}
