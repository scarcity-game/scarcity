package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Skills;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * A fighter or creature of the simulation: the prototype it is built on (its class, body and slots) and the values
 * that make it this archetype.
 *
 * @param base the prototype to build on, a mob species such as {@code goblin}
 * @param naturalProtection its hide, scales or chitin; absent (null) keeps the base's
 * @param skills the skills it has discovered, by name, each at its level; absent (null) keeps the base's
 */
public record Archetype(
        @JsonProperty(required = true) String base,
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) double level,
        @JsonProperty(required = true) double strength,
        @JsonProperty(required = true) double dexterity,
        @JsonProperty(required = true) double intelligence,
        @JsonProperty(required = true) double hp,
        @JsonProperty(required = true) double radius,
        @JsonProperty(required = true) double mass,
        Protection naturalProtection,
        Map<String, Double> skills) {

    public Archetype {
        Check.text(base, "base");
        Check.text(name, "name");
        new Attributes(level, strength, dexterity, intelligence);
        Check.positive(hp, "hp");
        Check.positive(radius, "radius");
        Check.positive(mass, "mass");
    }

    /** This archetype at another level. */
    public Archetype atLevel(double newLevel) {
        return new Archetype(base, name, newLevel, strength, dexterity, intelligence, hp, radius, mass,
                naturalProtection, skills);
    }

    /** This archetype with these skills (name to level); null keeps the base's. */
    public Archetype withSkills(Map<String, Double> newSkills) {
        return new Archetype(base, name, level, strength, dexterity, intelligence, hp, radius, mass,
                naturalProtection, newSkills);
    }

    /**
     * One of this archetype, as the game makes a creature: its attributes, hp and natural weapon, natural armour and
     * skills (each above 0) drawn around these ({@link Draws#vary}, unlogged), with no blood (a bleed would only add stains) and only {@code strike} to do.
     */
    Entity entity(String id, Controller controller, RandomGenerator rng) {
        Attributes attributes = new Attributes(level, strength, dexterity, intelligence).vary(rng);
        double drawnHp = Draws.vary(rng, hp, Draws.VARIATION).value();
        Entity entity = Prototypes.get(base).withName(name).withRadius(radius).withMass(mass)
                .withAttributes(attributes).withHp(drawnHp).withMaxHp(drawnHp).withActions(List.of(Strike.NAME))
                .withController(controller);
        if (entity instanceof Creature creature) {
            Creature armoured = naturalProtection == null ? creature : creature.withNaturalProtection(naturalProtection);
            entity = armoured.withBloodColor(null).withNaturalWeaponVaried(rng).withNaturalProtectionVaried(rng);
        }
        if (skills != null) {
            entity = entity.withSkills(skills);
        }
        entity = entity.withSkills(Skills.varied(entity.skills(), rng));
        return entity.<Entity>withId(id).withVersion(1);
    }
}
