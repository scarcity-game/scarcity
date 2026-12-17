package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Prototypes;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The {@link Fighter} at a level, with a loadout and the skills its points were spent on.
 *
 * @param level its level (whole: the character level)
 * @param loadout the loadout's name
 * @param items the item prototypes it carries, all equipped
 * @param skills its skills, by name, each at its level
 */
record FighterBuild(Fighter fighter, double level, String loadout, List<String> items, Map<String, Double> skills)
        implements Combatant {

    FighterBuild {
        items = List.copyOf(items);
        skills = Map.copyOf(skills);
    }

    @Override
    public String name() {
        return fighter.name();
    }

    /**
     * Its attributes, hp and per-level hp drawn around the roster's ({@link Draws#vary}, unlogged), then its hp as
     * {@code level-up} leaves it: {@code hpPerLevel} for each character level after the first. Its skills are as
     * given, not drawn (they are points it spent); its gear is made as a kit's is ({@link Gear#loadout}). It has no
     * blood and only {@code strike} to do.
     */
    @Override
    public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
        Attributes attributes = new Attributes(level, fighter.strength(), fighter.dexterity(), fighter.intelligence())
                .vary(rng);
        double baseHp = Draws.vary(rng, fighter.maxHp(), Draws.VARIATION).value();
        double perLevel = Draws.vary(rng, fighter.maxHp() * Progression.HP_PER_LEVEL_FRACTION, Draws.VARIATION).value();
        double hp = baseHp + (attributes.characterLevel() - 1) * perLevel;
        Creature creature = (Creature) Prototypes.get(fighter.base()).withName(fighter.name())
                .withRadius(fighter.radius()).withMass(fighter.mass()).withAttributes(attributes)
                .withHp(hp).withMaxHp(hp).withHpPerLevel(perLevel).withActions(List.of(Strike.NAME))
                .withSkills(skills).withController(controller);
        creature = creature.withNaturalWeapon(null).withNaturalProtection(null).withBloodColor(null);
        Entity entity = creature.<Entity>withId(id).withVersion(1);
        Gear gear = Gear.loadout(items, firstItem, rng);
        return new Made(gear.fitted((Creature) entity), gear);
    }
}
