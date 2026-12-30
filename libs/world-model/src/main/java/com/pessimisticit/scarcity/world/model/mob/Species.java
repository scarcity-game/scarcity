package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Appearance;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Skills;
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
import java.util.random.RandomGenerator;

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

    /** Wanders until confronted: the grazer service (#1512; k8s routes it to brawler until that is seen to run). */
    protected static final String GRAZER = "grazer";

    /** Unthinking: the microbe service. */
    protected static final String MICROBE = "microbe";

    /** The least and the most a mob's level is of its species': beyond them the species would say nothing. */
    private static final double LEAST = 0.6;
    private static final double MOST = 1.6;

    /** And the most levels it is off: at high levels a few make another mob of it. */
    private static final double LEVELS = 6.0;

    /**
     * The powers of the level that a mob's values grow with ({@link #atLevel}): about those the species follow, tuned
     * so that one of another level is as hard for that level as its species is ({@code libs/combat-sim}, floors.md).
     */
    private static final double HP_GROWTH = 1.0;
    private static final double STRENGTH_GROWTH = 0.7;
    private static final double DAMAGE_GROWTH = 0.7;
    private static final double ARMOUR_GROWTH = 0.85;
    private static final double SKILL_GROWTH = 0.7;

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

    @Override
    public final double hardness() {
        return challenge() * worth();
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

    /**
     * How near, in metres between their centres, something it is hostile to may come, played by the grazer service,
     * before that counts as confronting it. A blow always does.
     */
    public double confrontedWithin() {
        return 2.0;
    }

    /** Whether, played by the grazer service, it flees when it is confronted; false: it fights back. */
    public boolean timid() {
        return false;
    }

    /** The lowest level a {@link Variant} of this species has. */
    public final double leastLevel() {
        double own = attributes().level();
        return Math.max(LEAST * own, own - LEVELS);
    }

    /** The highest level a {@link Variant} of this species has. */
    public final double mostLevel() {
        double own = attributes().level();
        return Math.min(Progression.MAX_LEVEL, Math.min(MOST * own, own + LEVELS));
    }

    /**
     * The same mob as strong as one of {@code newLevel}: its hp, strength, natural weapon and armour, and skills on the
     * curve that the game's species follow from level to level. How big, fast and nimble it is stays: that is what
     * makes it one of its species.
     */
    public final Species atLevel(double newLevel) {
        double ratio = newLevel / attributes().level();
        double tougher = Math.pow(ratio, HP_GROWTH);
        Creature stronger = (Creature) withHp(tougher * hp()).withMaxHp(tougher * maxHp())
                .withHpPerLevel(tougher * hpPerLevel())
                .withAttributes(attributes().withLevel(newLevel)
                        .withStrength(Math.pow(ratio, STRENGTH_GROWTH) * attributes().strength()))
                .withSkills(new Skills(skills()).times(Math.pow(ratio, SKILL_GROWTH)));
        stronger = stronger.withNaturalWeapon(naturalWeapon().scaled(Math.pow(ratio, DAMAGE_GROWTH), 1.0));
        return (Species) (naturalProtection() == null ? stronger
                : stronger.withNaturalProtection(naturalProtection().times(Math.pow(ratio, ARMOUR_GROWTH))));
    }

    /** The same mob of a level varied about its own ({@link Draws#vary}, unlogged), and as strong as that. */
    public final Species withLevelVaried(RandomGenerator rng) {
        double drawn = new Draws(rng).vary(attributes().level(), Draws.VARIATION).value();
        return atLevel(Math.min(Progression.MAX_LEVEL, drawn));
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
                .withHpPerLevel(Progression.HP_PER_LEVEL_FRACTION * profile.hp() / profile.attributes().healthFactor())
                .withAttributes(profile.attributes())
                .withFaction(factionName())
                .withActions(actionsOf(profile))
                .withSkills(profile.skills())
                .withController(new Controller.Service(intelligence()));
        return (Species) ((Creature) entity).withBody(profile.body()).withBloodColor(profile.bloodColor())
                .withNaturalWeapon(profile.naturalWeapon()).withNaturalProtection(profile.naturalProtection())
                .withRegeneration(profile.regeneration());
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
