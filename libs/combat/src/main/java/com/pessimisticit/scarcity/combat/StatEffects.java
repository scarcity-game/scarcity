package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.Hearing;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What each stat of a creature does (docs/actions.md, "Sheet"). A rule that starts to read a stat gets one entry in
 * {@link #ENTRIES}, whose amount comes from the method the rule itself calls.
 */
final class StatEffects {

    static final String STRENGTH = "strength";
    static final String DEXTERITY = "dexterity";
    static final String INTELLIGENCE = "intelligence";
    /** The mass of all it has equipped but the main-hand weapon. */
    private static final String WORN = "worn";
    /** The mass of its main-hand weapon. */
    private static final String WIELDED = "wielded";
    /** Stands in {@link #ENTRIES} for every skill of a weapon. */
    private static final String WEAPON_SKILL = "weapon skill";

    private static final String ACCURACY = "accuracy";
    private static final String BLOW_DAMAGE = "blow-damage";
    private static final String THROW_DAMAGE = "throw-damage";
    private static final String THROW_RANGE = "throw-range";
    private static final String STRIKE_TIME = "strike-time";
    private static final String EVASION = "evasion";
    private static final String HEARING = "hearing";
    private static final String REGENERATION = "regeneration";
    private static final String MAX_HP_FACTOR = "max-hp-factor";

    /**
     * One thing {@code stat} does.
     *
     * @param amount the factor or amount now; null when it does nothing with what the creature has in hand
     */
    private record Entry(String stat, String effect, Operation operation,
            Amount amount) {
    }

    /** By how much a stat acts now: {@code stat} is the one, for an entry that stands for several. */
    @FunctionalInterface
    private interface Amount {

        Breakdown of(Factors factors, String stat);
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry(STRENGTH, BLOW_DAMAGE, Operation.MULTIPLY, StatEffects::blow),
            new Entry(STRENGTH, THROW_DAMAGE, Operation.MULTIPLY, StatEffects::thrown),
            new Entry(STRENGTH, "blow-damage-below", Operation.DIVIDE, (of, _) -> of.shortening(of.arms().weapon())),
            new Entry(STRENGTH, "throw-damage-below", Operation.DIVIDE,
                    (of, _) -> of.missile() == null ? null : of.shortening(of.missile().thrown())),
            new Entry(STRENGTH, THROW_RANGE, Operation.MULTIPLY, StatEffects::thrown),
            new Entry(STRENGTH, STRIKE_TIME, Operation.MULTIPLY, (of, _) -> of.slowing()),
            new Entry(STRENGTH, EVASION, Operation.DIVIDE, (of, _) -> of.encumbrance()),
            new Entry(STRENGTH, MAX_HP_FACTOR, Operation.ADD, (of, _) -> of.strengthsMaxHp()),
            new Entry(STRENGTH, REGENERATION, Operation.ADD, (of, _) -> of.strengthsRegeneration()),
            new Entry(DEXTERITY, BLOW_DAMAGE, Operation.MULTIPLY, StatEffects::blow),
            new Entry(DEXTERITY, THROW_DAMAGE, Operation.MULTIPLY, StatEffects::thrown),
            new Entry(DEXTERITY, "blow-damage-above", Operation.MULTIPLY,
                    (of, _) -> of.lengthening(of.arms().weapon())),
            new Entry(DEXTERITY, "throw-damage-above", Operation.MULTIPLY,
                    (of, _) -> of.missile() == null ? null : of.lengthening(of.missile().thrown())),
            new Entry(DEXTERITY, THROW_RANGE, Operation.MULTIPLY, StatEffects::thrown),
            new Entry(DEXTERITY, ACCURACY, Operation.MULTIPLY, (of, _) -> of.dexterity()),
            new Entry(DEXTERITY, EVASION, Operation.MULTIPLY, (of, _) -> of.dexterity()),
            new Entry(DEXTERITY, "step-noise", Operation.DIVIDE, (of, _) -> of.quietness()),
            new Entry(DEXTERITY, MAX_HP_FACTOR, Operation.ADD, (of, _) -> of.dexteritysMaxHp()),
            new Entry(DEXTERITY, REGENERATION, Operation.ADD, (of, _) -> of.dexteritysRegeneration()),
            new Entry(INTELLIGENCE, HEARING, Operation.MULTIPLY, (of, _) -> of.intelligence()),
            new Entry(WORN, EVASION, Operation.DIVIDE, (of, _) -> of.encumbrance()),
            new Entry(WIELDED, STRIKE_TIME, Operation.MULTIPLY, (of, _) -> of.slowing()),
            new Entry(WEAPON_SKILL, ACCURACY, Operation.MULTIPLY, Factors::skill),
            new Entry(WEAPON_SKILL, BLOW_DAMAGE, Operation.MULTIPLY, Factors::skill),
            new Entry(WEAPON_SKILL, STRIKE_TIME, Operation.DIVIDE, Factors::skill),
            new Entry(LineAttack.THROWING, THROW_DAMAGE, Operation.MULTIPLY, Factors::skill),
            new Entry(LineAttack.THROWING, "throw-accuracy", Operation.MULTIPLY, Factors::skill),
            new Entry(LineAttack.THROWING, "throw-time", Operation.DIVIDE, Factors::skill),
            new Entry(MeleeAttack.DODGING, EVASION, Operation.MULTIPLY, Factors::skill),
            new Entry(MeleeAttack.ARMOUR, "worn-load", Operation.DIVIDE, Factors::skill),
            new Entry(MeleeAttack.SHIELDS, "shield-evasion", Operation.MULTIPLY, Factors::skill),
            new Entry(MeleeAttack.SHIELDS, "bash-accuracy", Operation.MULTIPLY, Factors::skill),
            new Entry(MeleeAttack.SHIELDS, "bash-damage", Operation.MULTIPLY, Factors::skill),
            new Entry(MeleeAttack.SHIELDS, "bash-time", Operation.DIVIDE, Factors::skill),
            new Entry(Hearing.LISTENING, HEARING, Operation.MULTIPLY, (of, _) -> of.listening()),
            new Entry(Progression.TOUGHNESS, "max-hp", Operation.MULTIPLY, (of, _) -> of.toughness()));

    private static final Set<String> WEAPON_SKILLS = Stream.concat(Stream.of(Arms.FIST.skill()),
            ItemPrototypes.standard().all().values().stream().filter(Weapon.class::isInstance).map(Weapon.class::cast)
                    .map(weapon -> weapon.weapon().skill())).collect(Collectors.toUnmodifiableSet());

    /**
     * What {@code stat} and the other attribute multiply its blows by; null for dexterity with a weapon of no finesse.
     */
    private static Breakdown blow(Factors factors, String stat) {
        WeaponStats weapon = factors.arms().weapon();
        return splits(weapon, stat) ? factors.attributes(weapon) : null;
    }

    /** The same for what it carries to throw; null with nothing. */
    private static Breakdown thrown(Factors factors, String stat) {
        return factors.missile() != null && splits(factors.missile().thrown(), stat) ? factors.throwing() : null;
    }

    private static boolean splits(WeaponStats weapon, String stat) {
        return STRENGTH.equals(stat) || weapon.finesse() != null;
    }

    /** What a {@link Stat} is. */
    public enum Kind {
        @JsonProperty("attribute") ATTRIBUTE,
        @JsonProperty("skill") SKILL,
        /** What it has equipped weighs so many kilograms. */
        @JsonProperty("load") LOAD
    }

    /**
     * One thing a stat affects.
     *
     * @param effect a stable key; the client has the words
     * @param operation what it does to that: {@code multiply}, {@code divide} or {@code add}
     * @param breakdown by how much now
     */
    public record StatEffect(String effect, Operation operation, Breakdown breakdown) {
    }

    /**
     * A stat and all it affects.
     *
     * @param stat the attribute's or the skill's name, {@code worn} or {@code wielded}
     */
    public record Stat(String stat, Kind kind, double value, List<StatEffect> effects) {
    }

    private final Factors factors;

    StatEffects(Factors factors) {
        this.factors = factors;
    }

    /** Every stat of the creature: its attributes, what it wears and wields, then its skills in the order found. */
    List<Stat> stats() {
        List<Stat> stats = new ArrayList<>();
        Attributes attributes = factors.entity().attributes();
        if (attributes != null) {
            stats.add(stat(STRENGTH, Kind.ATTRIBUTE, attributes.strength()));
            stats.add(stat(DEXTERITY, Kind.ATTRIBUTE, attributes.dexterity()));
            stats.add(stat(INTELLIGENCE, Kind.ATTRIBUTE, attributes.intelligence()));
            stats.add(stat(WORN, Kind.LOAD, factors.worn().kilograms()));
            if (factors.arms().wielded()) {
                stats.add(stat(WIELDED, Kind.LOAD, factors.arms().kilograms()));
            }
        }
        factors.entity().skills().forEach((name, level) -> stats.add(stat(name, Kind.SKILL, level)));
        return List.copyOf(stats);
    }

    private Stat stat(String name, Kind kind, double value) {
        String key = kind == Kind.SKILL && WEAPON_SKILLS.contains(name) ? WEAPON_SKILL : name;
        List<StatEffect> effects = ENTRIES.stream().filter(entry -> entry.stat().equals(key))
                .map(entry -> new StatEffect(entry.effect(), entry.operation(), entry.amount().of(factors, name)))
                .filter(effect -> effect.breakdown() != null)
                .toList();
        return new Stat(name, kind, value, effects);
    }
}
