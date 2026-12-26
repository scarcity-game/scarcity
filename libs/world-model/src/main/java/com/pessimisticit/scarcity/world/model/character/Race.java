package com.pessimisticit.scarcity.world.model.character;

import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.Map;

/**
 * A character's race (docs/creatures.md, "Characters"): its body, what it is born with, how its attributes grow and
 * how it bends its class's aptitudes. One class each in
 * {@code libs/codex}, listed by the game's {@link com.pessimisticit.scarcity.world.model.Content}; its name is the
 * character's {@code prototype}, whose appearance is in {@code /appearances.json}.
 */
public interface Race {

    /** Its name, the {@code prototype} of a character of it. */
    String name();

    /** What a character of it starts from, before the draws that vary it. */
    Profile profile();

    /**
     * What it multiplies its class's aptitudes by, skill name to modifier (> 0), in order; a skill not in it keeps the
     * class's. Empty for a race as apt as any.
     */
    Map<String, Double> aptitudeModifiers();

    /**
     * A race's values, in SI units (docs/creatures.md): its body {@code category}, mass, speed, vision, radius, the
     * hp of a level-1 character and the hp each new level adds (both before toughness multiplies them), the share of its
     * max hp it regains each game second (before its attributes raise it), its
     * attributes (level 1.0) and what each level adds to them, body, blood and bare-handed weapon.
     */
    record Profile(String category, double mass, double speed, double vision, double radius, double hp,
            double hpPerLevel, double regeneration, Attributes attributes, AttributeGains attributeGains, Body body, BloodColor bloodColor,
            WeaponStats naturalWeapon) {
        public Profile {
            Check.of("category").text(category);
            Check.of("mass").positive(mass);
            Check.of("speed").positive(speed);
            Check.of("vision").positive(vision);
            Check.of("radius").positive(radius);
            Check.of("hp").positive(hp);
            Check.of("hpPerLevel").positive(hpPerLevel);
            Check.of("regeneration").positive(regeneration);
            Check.of("attributes").required(attributes);
            Check.of("attributeGains").required(attributeGains);
            Check.of("naturalWeapon").required(naturalWeapon);
        }
    }
}
