package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Appearance;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A mob that is a class, not a JSON prototype (docs/resources.md, "Appearance"): {@code Mob} → category
 * (an abstract class: {@code Humanoid}) → faction (an interface: {@code Goblinkin}) → the mob ({@code Goblin}), all in
 * {@code libs/codex}. The category class
 * says how it is drawn and what it can wear, the faction whose side it is on, and the mob class its game values
 * ({@link Profile}) and its colours. Colours never vary: every goblin has the same. {@link Mobs} lists them all, from the game's {@link com.pessimisticit.scarcity.world.model.Content}.
 * The mob class also names the intelligence service that plays it ({@link #intelligence}): its prototype's
 * {@code controller}, which every mob made from it keeps.
 */
public abstract class Species extends Mob implements FactionMember {

    /** The actions of a mob that fights. */
    protected static final List<String> FIGHTER = List.of("step", "wait", "strike");

    /** Fights whatever it is hostile to: the brawler service. */
    protected static final String BRAWLER = "brawler";

    /** Hunts, and flees at low health: the predator service (#1511; world routes it to brawler until then). */
    protected static final String PREDATOR = "predator";

    /** Wanders until confronted: the grazer service (#1512; world routes it to brawler until then). */
    protected static final String GRAZER = "grazer";

    /** Unthinking: the microbe service. */
    protected static final String MICROBE = "microbe";

    protected Species(String prototype, String name, String category) {
        super(prototype, name, category);
    }

    /**
     * A mob's game values, in SI units (docs/resources.md).
     *
     * @param body       null when it leaves no corpse
     * @param bloodColor null when it doesn't bleed
     * @param naturalWeapon what it strikes with ({@link #naturalWeapon})
     */
    public record Profile(double mass, double speed, double vision, double radius, double hp,
            Attributes attributes, List<String> actions, Body body, BloodColor bloodColor,
            WeaponStats naturalWeapon) {
    }

    /** The principal of the intelligence service that plays every mob of the class. */
    protected abstract String intelligence();

    /** Paint slot to colour, one for each slot of its category; the same for every mob of the class. */
    protected abstract Map<String, String> colours();

    /** Its category, its class's colours and no overlays: every mob of a class looks the same, until it wears something. */
    @Override
    protected Appearance prototypeAppearance() {
        return new Appearance(category(), colours(), List.of(), List.of());
    }

    /** {@code blank} with the values of {@code profile} and its faction: a damageable mob others can't stand on. */
    protected static Species made(Species blank, Profile profile) {
        Entity entity = blank.withMass(profile.mass())
                .withSpeed(profile.speed())
                .withVision(profile.vision())
                .withRadius(profile.radius())
                .withDamageable(true)
                .withHp(profile.hp())
                .withMaxHp(profile.hp())
                .withHpPerLevel(profile.hp() * Progression.HP_PER_LEVEL_FRACTION)
                .withAttributes(profile.attributes())
                .withFaction(blank.factionName())
                .withActions(profile.actions())
                .withController(new Controller.Service(blank.intelligence()));
        return (Species) ((Creature) entity).withBody(profile.body()).withBloodColor(profile.bloodColor())
                .withNaturalWeapon(profile.naturalWeapon());
    }

    /** {@code blank} made as {@link #made(Species, Profile)} does, with the natural armour {@code protection}. */
    protected static Species made(Species blank, Profile profile, Protection protection) {
        return (Species) ((Creature) made(blank, profile)).withNaturalProtection(protection);
    }

    /** {@code species} with these skills discovered, each at its level, in this order (they are varied when a den makes the mob). */
    @SafeVarargs
    protected static Species skilled(Species species, Map.Entry<String, Double>... skills) {
        Map<String, Double> byName = new LinkedHashMap<>();
        for (Map.Entry<String, Double> skill : skills) {
            byName.put(skill.getKey(), skill.getValue());
        }
        return (Species) species.withSkills(byName);
    }

    /** An unarmed weapon of {@code types}: accuracy 1, the rest as given. */
    protected static WeaponStats naturalWeapon(double damage, DamageTypes types, double reach, double strikeTime) {
        return new WeaponStats("unarmed", damage, types, 1.0, reach, strikeTime);
    }

    /** {@code pairs} of slot and colour, as a map in their order. */
    protected static Map<String, String> colours(String... pairs) {
        Map<String, String> bySlot = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            bySlot.put(pairs[i], pairs[i + 1]);
        }
        return Collections.unmodifiableMap(bySlot);
    }
}
