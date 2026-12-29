package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Appearance;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A mob that is a class, not a JSON prototype (docs/creatures.md, "Appearance"): {@code Mob} → category
 * (an abstract class: {@code Humanoid}) → faction (an interface: {@code Goblinkin}) → the mob ({@code Goblin}), all in
 * {@code libs/codex}. The category class
 * says how it is drawn and what it can wear, the faction whose side it is on, and the mob class its game values
 * ({@link SpeciesProfile}) and its colours. Colours never vary: every goblin has the same. {@link Mobs} lists them all,
 * from the game's {@link com.pessimisticit.scarcity.world.model.Content}.
 * The mob class also names the intelligence service that plays it ({@link #intelligence}): its prototype's
 * {@code controller}, which every mob made from it keeps.
 */
public abstract class Species extends Mob implements FactionMember {

    /** Fights whatever it is hostile to: the brawler service. */
    protected static final String BRAWLER = "brawler";

    /** Hunts, and flees at low health: the predator service. */
    protected static final String PREDATOR = "predator";

    /** Wanders until confronted: the grazer service (#1512; world routes it to brawler until then). */
    protected static final String GRAZER = "grazer";

    /** Unthinking: the microbe service. */
    protected static final String MICROBE = "microbe";

    protected Species(String prototype, String name, String category) {
        super(prototype, name, category);
    }

    /** Its game values: every mob of the class is made from them. */
    protected abstract SpeciesProfile profile();

    /**
     * How hard it is for a character of its level, which its death's experience is a multiple of
     * ({@link Progression#worth}). Its class's, not stored, so what a mob already in a game is worth follows the class.
     */
    public final double challenge() {
        return profile().challenge();
    }

    /** The principal of the intelligence service that plays every mob of the class. */
    protected abstract String intelligence();

    /**
     * Whether, played by the microbe service, it drifts toward what it is hostile to when it senses it (an ooze, a
     * zombie); false: it wanders whoever is near (an insect).
     */
    public boolean drifts() {
        return false;
    }

    /**
     * What a {@code yell} of one may sound like, each a word that is verb and noun alike ({@code howl}); its category
     * or its class says. None: it has no voice, and can't yell.
     */
    protected List<String> voices() {
        return List.of();
    }

    /** What this one's {@code yell} sounds like, always the same of its species' {@link #voices}; it must have some. */
    public final String voice() {
        List<String> voices = voices();
        return voices.get(Math.floorMod(Objects.hashCode(id()), voices.size()));
    }

    /** Whether, played by the predator service, it closes in on its quarry together with others of its species. */
    public boolean packs() {
        return false;
    }

    /**
     * The share of its max hp below which, played by the predator service, it flees; each mob's own varies around it.
     * 0: it never does.
     */
    public double fleesBelow() {
        return 0.3;
    }

    /** Paint slot to colour, one for each slot of its category; the same for every mob of the class. */
    protected abstract Map<String, String> colours();

    /**
     * Its category, its class's colours and no overlays: every mob of a class looks the same, until it wears something.
     */
    @Override
    protected Appearance prototypeAppearance() {
        return new Appearance(category(), colours(), List.of(), List.of());
    }

    /**
     * The prototype of the class: a blank of it given the values of its {@link #profile}, its faction and its
     * intelligence. A damageable mob others can't stand on. One that thinks (any but the microbe service's) can take
     * stairs too, after someone (docs/actions.md, "Pursuit"), and pick a prize up. Each can {@code sleep}.
     */
    final Species prototypeEntity() {
        SpeciesProfile profile = profile();
        Entity entity = withMass(profile.mass())
                .withSpeed(profile.speed())
                .withVision(profile.vision())
                .withRadius(profile.radius())
                .withDamageable(true)
                .withHp(profile.hp())
                .withMaxHp(profile.hp())
                .withHpPerLevel(profile.hp() * Progression.HP_PER_LEVEL_FRACTION)
                .withAttributes(profile.attributes())
                .withFaction(factionName())
                .withActions(actionsOf(profile))
                .withSkills(profile.skills())
                .withController(new Controller.Service(intelligence()));
        return (Species) ((Creature) entity).withBody(profile.body()).withBloodColor(profile.bloodColor())
                .withNaturalWeapon(profile.naturalWeapon()).withNaturalProtection(profile.naturalProtection())
                .withRegeneration(profile.regeneration())
                .withRegenerationWhenStruck(profile.regenerationWhenStruck());
    }

    private List<String> actionsOf(SpeciesProfile profile) {
        List<String> actions = new ArrayList<>(profile.actions());
        if (!MICROBE.equals(intelligence())) {
            actions.add(Traverse.NAME);
            actions.add(PickUp.NAME);
        }
        if (!voices().isEmpty()) {
            actions.add(Yell.NAME);
        }
        actions.add(Sleep.NAME);
        return actions;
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
