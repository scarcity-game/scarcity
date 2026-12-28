package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * A mob, an npc or a player: an entity that may have a {@link Body} (docs/creatures.md, "Bodies"),
 * from its prototype, and so leaves a corpse when it dies. {@code body} is null, and absent in
 * JSON, on one that has none (a pebble in flight, the orbiter). {@code bloodColor} is the colour of
 * the blood it bleeds when hit ({@code bleed}), absent on one that doesn't bleed (an ooze, a spectre).
 * {@code category} is its body {@link Category} (docs/items.md, "Equipment"), from its prototype, which
 * gives it its equipment {@link #slots()}; absent on one stored before categories, which wears nothing.
 * {@code wearing} names the item prototypes it has equipped, in slot order, which dress its {@link #appearance()};
 * the engine keeps it in step with its items, absent when it wears nothing. {@code naturalWeapon} is what it strikes
 * with bare-handed (fists, a bite, claws), from its prototype and varied when it is made; {@code wielding} is its
 * equipped main-hand item's weapon, which the engine keeps in step with its items, absent when it wields none
 * (docs/items.md, "Weapons"). {@code naturalProtection} is its hide, scales or chitin per damage type, from its
 * prototype and varied when it is made; {@code wornProtection} is what its equipped items add
 * ({@code protection × coverage}, summed), which the engine keeps in step like {@code wielding}; with both absent it
 * has none (docs/items.md, "Armour"). {@code regeneration} is the share of its max hp it regains each game second,
 * from its race or species; {@code healing} is where it is in regaining it, absent on one that is whole
 * (docs/creatures.md, "Regeneration"). {@code timedEffects} is what works on it for a while, absent for nothing
 * ("Timed effects"). {@code kills} is how many it has killed, absent for none. {@code might} is what a prize it holds
 * multiplies its attributes and skills by, kept in step like {@code wielding} (docs/items.md, "The prize").
 */
public abstract class Creature extends Entity {

    private Body body;

    private BloodColor bloodColor;

    private String category;

    private List<String> wearing;

    private WeaponStats naturalWeapon;

    private Wielding wielding;

    private Protection naturalProtection;

    private Protection wornProtection;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Map<String, Double> aptitudes;

    private AttributeGains attributeGains;

    private Double regeneration;

    private Double regenerationWhenStruck;

    private Healing healing;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<TimedEffect> timedEffects;

    private Integer kills;

    private Double might;

    /** For Jackson. */
    protected Creature() {
    }

    protected Creature(String prototype, String name) {
        super(prototype, name);
    }

    /** One of {@code category}, which a mob class says (docs/creatures.md, "Appearance"). */
    protected Creature(String prototype, String name, String category) {
        super(prototype, name);
        this.category = category;
    }

    /** What its body is made of; null when it has none, and leaves no corpse. */
    public Body body() {
        return body;
    }

    /** The colour of its blood; empty when it doesn't bleed. */
    public Optional<BloodColor> bloodColor() {
        return Optional.ofNullable(bloodColor);
    }

    /** The name of its body {@link Category}; null when it has none. */
    public String category() {
        return category;
    }

    /**
     * The slots it can wear items in, its category's; null (absent in JSON) when there are none. Derived, so it
     * is written (for a client to list) and dropped on read, never a second source.
     */
    @JsonProperty("slots")
    public List<Slot> slots() {
        List<Slot> slots = category == null ? List.of() : Category.of(category).orElseThrow().slots();
        return slots.isEmpty() ? null : slots;
    }

    /** Read and dropped: {@link #slots} is derived from the category. */
    @JsonSetter("slots")
    @SuppressWarnings("unused")
    private void writtenSlots(List<Slot> ignored) {
        // Derived again from the category.
    }

    /**
     * The actions it can take (docs/actions.md, "Start rules"): its own {@code actions}, then those each item it
     * wears offers ({@link Equippable#actions}, by its {@link #wearing}), each once. Asked, never stored: nothing to
     * undo when an item comes off.
     */
    public final List<String> availableActions() {
        if (wearing().isEmpty()) {
            return actions();
        }
        Set<String> available = new LinkedHashSet<>(actions());
        for (String entry : wearing()) {
            if (ItemPrototypes.standard().get(Quality.prototypeOfWorn(entry)) instanceof Equippable equippable) {
                available.addAll(equippable.actions());
            }
        }
        return List.copyOf(available);
    }

    /**
     * The items it has equipped, in slot order; empty when none. Each entry is the item's prototype, with its
     * quality's word in front when it has one ({@code fine-longsword}: {@link Quality#worn}).
     */
    public List<String> wearing() {
        return wearing == null ? List.of() : wearing;
    }

    /** The same creature wearing these items ({@link #wearing}), in slot order; empty: nothing. */
    public final Creature withWearing(List<String> entries) {
        Creature copy = copy();
        copy.wearing = entries.isEmpty() ? null : List.copyOf(entries);
        return copy;
    }

    /** What it strikes with bare-handed; null when its prototype gives none (a default fist then). */
    public WeaponStats naturalWeapon() {
        return naturalWeapon;
    }

    /** The same creature with this natural weapon; null drops it. */
    public final Creature withNaturalWeapon(WeaponStats newNaturalWeapon) {
        Creature copy = copy();
        copy.naturalWeapon = newNaturalWeapon;
        return copy;
    }

    /** The same creature with its natural weapon varied about its own ({@link WeaponStats#vary}, unlogged). */
    public final Creature withNaturalWeaponVaried(RandomGenerator rng) {
        return naturalWeapon == null ? this : withNaturalWeapon(naturalWeapon.vary(rng));
    }

    /** Its hide, scales or chitin; null when it has none. */
    public Protection naturalProtection() {
        return naturalProtection;
    }

    /** The same creature with this natural armour; null drops it. */
    public final Creature withNaturalProtection(Protection newNaturalProtection) {
        Creature copy = copy();
        copy.naturalProtection = newNaturalProtection;
        return copy;
    }

    /** The same creature with its natural armour varied about its own ({@link Protection#vary}, unlogged). */
    public final Creature withNaturalProtectionVaried(RandomGenerator rng) {
        return naturalProtection == null ? this : withNaturalProtection(naturalProtection.vary(rng));
    }

    /** What its equipped items add to its armour; null when they add none. */
    public Protection wornProtection() {
        return wornProtection;
    }

    /** The same creature with this worn armour; null: none. */
    public final Creature withWornProtection(Protection newWornProtection) {
        Creature copy = copy();
        copy.wornProtection = newWornProtection;
        return copy;
    }

    /** Its armour against each damage type: its natural armour plus what it wears; {@link Protection#NONE} if none. */
    public Protection protection() {
        Protection natural = naturalProtection == null ? Protection.NONE : naturalProtection;
        return wornProtection == null ? natural : natural.plus(wornProtection);
    }

    /** What a prize it holds multiplies its attributes and skills by; null when it holds none. */
    public Double might() {
        return might;
    }

    /** The same creature with this might; null: none. */
    public final Creature withMight(Double newMight) {
        Creature copy = copy();
        copy.might = newMight;
        return copy;
    }

    /** The weapon in its main hand, with its mass; null when it wields none. */
    public Wielding wielding() {
        return wielding;
    }

    /** The same creature wielding this; null: no weapon. */
    public final Creature withWielding(Wielding newWielding) {
        Creature copy = copy();
        copy.wielding = newWielding;
        return copy;
    }

    /** Its prototype's appearance dressed in what it wears that is drawn; null when it has none. */
    @Override
    public Appearance appearance() {
        Appearance own = prototypeAppearance();
        if (own == null || wearing == null) {
            return own;
        }
        return own.dressed(wearing.stream().flatMap(item -> Appearances.standard().worn(item).stream()).toList());
    }

    /** Whether it has every one of {@code wanted} among its {@link #slots()}. */
    public boolean fits(List<Slot> wanted) {
        List<Slot> own = slots();
        return own != null && own.containsAll(wanted);
    }

    /**
     * How fast its skills rise, name to multiplier (> 0) of the levels a spent skill point buys; a skill not in it
     * rises at 1.0 (docs/creatures.md, "Skills"). Never null.
     */
    public Map<String, Double> aptitudes() {
        return aptitudes;
    }

    /** Its aptitude for skill {@code name}: the levels one skill point buys in it, 1.0 when it has none listed. */
    public double aptitude(String name) {
        return aptitudes.getOrDefault(name, 1.0);
    }

    /** The same creature with these aptitudes (name to multiplier, in order); empty or null: 1.0 for every skill. */
    public final Creature withAptitudes(Map<String, Double> newAptitudes) {
        Creature copy = copy();
        copy.aptitudes = newAptitudes;
        copy.validate();
        return copy;
    }

    /** The share of max hp it regains a game second, before attributes; null: {@link Progression#REGENERATION}. */
    public Double regeneration() {
        return regeneration;
    }

    /** The same creature regaining this share of its max hp each game second; null: the usual. */
    public final Creature withRegeneration(Double newRegeneration) {
        Creature copy = copy();
        copy.regeneration = newRegeneration;
        copy.validate();
        return copy;
    }

    /** The share of its regeneration a blow can't hold back; null: {@link Progression#REGENERATION_WHEN_STRUCK}. */
    public Double regenerationWhenStruck() {
        return regenerationWhenStruck;
    }

    /** The same creature keeping this share of its regeneration when it is struck; null: the usual. */
    public final Creature withRegenerationWhenStruck(Double newShare) {
        Creature copy = copy();
        copy.regenerationWhenStruck = newShare;
        copy.validate();
        return copy;
    }

    /** Where it is in regaining its hp; null when it is whole, or was hurt before this was kept. */
    public Healing healing() {
        return healing;
    }

    private EffectList effects() {
        return timedEffects == null ? EffectList.NONE : new EffectList(timedEffects);
    }

    @Override
    public final List<TimedEffect> timedEffects(double time) {
        return effects().at(time);
    }

    @Override
    public final Creature withEffect(TimedEffect effect, double time) {
        return withEffects(effects().with(effect, time));
    }

    @Override
    public final Creature spent(Uses.Use use, double amount, double time) {
        return withEffects(effects().spent(use, amount, time));
    }

    @Override
    public final Creature fought(double time) {
        return withEffects(effects().fought(time));
    }

    private Creature withEffects(EffectList effectList) {
        if (effectList.equals(effects())) {
            return this;
        }
        Creature copy = copy();
        copy.timedEffects = effectList.stored();
        return copy;
    }

    /** With the strength it has now ({@link Capacity#STRENGTH}), and the attributes and skills its might makes. */
    @Override
    public final Entity affected(double time) {
        if (attributes() == null || might == null && timedEffects(time).isEmpty()) {
            return this;
        }
        Attributes now = attributes().withStrength(changed(Capacity.STRENGTH, attributes().strength(), time));
        return might == null ? withAttributes(now)
                : withAttributes(now.times(might)).withSkills(new Skills(skills()).times(might));
    }

    @Override
    public final Entity onClock(double from, double to) {
        if (from == to || healing == null && timedEffects == null) {
            return this;
        }
        Creature now = (Creature) asOf(from);
        Healing moved = now.healing == null ? null
                : new Healing(now.healing.at() + (to - from), now.healing.suppression());
        return now.withHealing(moved).withEffects(now.effects().later(to - from));
    }

    /** The hp it regains each game second when nothing suppresses it or works on it; 0 for one with no max hp. */
    public double hpPerSecond() {
        if (maxHp() == null) {
            return 0.0;
        }
        double factor = attributes() == null ? 1.0 : attributes().regenerationFactor();
        return regenerationShare() * maxHp() * factor;
    }

    /** The same with the strength it has at {@code time}. */
    public double hpPerSecond(double time) {
        return ((Creature) affected(time)).hpPerSecond();
    }

    /** The share of its max hp it regains each game second before its attributes raise it: its own, else the usual. */
    public double regenerationShare() {
        return regeneration == null ? Progression.REGENERATION : regeneration;
    }

    /** Its hp at {@code time}, for one with a {@link #healing}: what it has regained added, never above its max hp. */
    private double hpAt(double time) {
        return Math.min(maxHp(), hp() + regained(time));
    }

    /** The hp it regains from {@code healing.at} to {@code time}, exactly: part by part, between its effects' ends. */
    private double regained(double time) {
        double from = healing.at();
        double sum = 0.0;
        while (true) {
            double to = Math.min(time, Math.min(changesAt(Capacity.STRENGTH, from), changesAt(Capacity.MENDING, from)));
            sum += hpPerSecond(from) * (healing.seconds(to) - healing.seconds(from))
                    + changed(Capacity.MENDING, 0.0, from) * (to - from);
            if (to >= time) {
                return sum;
            }
            from = to;
        }
    }

    /**
     * The seconds from its {@code healing.at} until {@link #asOf} makes it whole, if nothing strikes it: the least
     * number that does. Empty for one that is regaining nothing (whole, dead or without a max hp).
     */
    public OptionalDouble secondsUntilWhole() {
        if (healing == null || maxHp() == null || hp() <= 0.0 || hp() >= maxHp()) {
            return OptionalDouble.empty();
        }
        double about = (maxHp() - hp()) / hpPerSecond() + healing.suppression() * Healing.FADE;
        return OptionalDouble.of(Healing.least(about, seconds -> hpAt(healing.at() + seconds) >= maxHp()));
    }

    /**
     * The same creature with the hp it has regained by {@code time}, never above its max hp, and without the timed
     * effects that have ended. One that is dead, whole or has no max hp regains none; one hurt with no {@link #healing}
     * starts regaining from {@code time}.
     */
    @Override
    public final Entity asOf(double time) {
        Creature healed = healedBy(time);
        boolean whole = healed.hp() == null || healed.maxHp() == null || healed.hp() >= healed.maxHp();
        return healed.withEffects(healed.effects().asOf(time, whole));
    }

    private Creature healedBy(double time) {
        if (hp() == null || maxHp() == null || hp() <= 0.0) {
            return this;
        }
        if (hp() >= maxHp()) {
            return withHealing(null);
        }
        if (healing == null) {
            return withHealing(new Healing(time, 0.0));
        }
        double regained = hpAt(time);
        Creature healed = (Creature) withHp(regained);
        return healed.withHealing(regained >= maxHp() ? null : healing.asOf(time));
    }

    /**
     * The same creature as a blow at {@code time} leaves it, with {@code newHp}: its regeneration held back to the
     * share it keeps ({@link #regenerationWhenStruck}). Damage that lasts (a poison's) is no blow: healing stays as is.
     */
    public final Creature struck(double newHp, double time) {
        double kept = regenerationWhenStruck == null ? Progression.REGENERATION_WHEN_STRUCK : regenerationWhenStruck;
        return ((Creature) withHp(newHp)).withHealing(Healing.struck(time, kept));
    }

    private Creature withHealing(Healing newHealing) {
        if (Objects.equals(healing, newHealing)) {
            return this;
        }
        Creature copy = copy();
        copy.healing = newHealing;
        return copy;
    }

    /** How many its own actions have killed. */
    public int kills() {
        return kills == null ? 0 : kills;
    }

    /** The same creature with one more kill. */
    public final Creature withKill() {
        Creature copy = copy();
        copy.kills = kills() + 1;
        return copy;
    }

    /** What each level up adds to its attributes; null: nothing. */
    public AttributeGains attributeGains() {
        return attributeGains;
    }

    /** The same creature gaining these attributes each level up; null: none. */
    public final Creature withAttributeGains(AttributeGains newAttributeGains) {
        Creature copy = copy();
        copy.attributeGains = newAttributeGains;
        copy.validate();
        return copy;
    }

    /** The same creature with this blood; null: it doesn't bleed. */
    public final Creature withBloodColor(BloodColor newBloodColor) {
        Creature copy = copy();
        copy.bloodColor = newBloodColor;
        return copy;
    }

    /** The same creature with this body; null drops it. */
    public final Creature withBody(Body newBody) {
        Creature copy = copy();
        copy.body = newBody;
        return copy;
    }

    @Override
    protected void validate() {
        super.validate();
        aptitudes = new Aptitudes(aptitudes).bySkill();
        regeneration = Check.of("regeneration").optionalPositive(regeneration);
        if (regenerationWhenStruck != null) {
            Check.of("regenerationWhenStruck").probability(regenerationWhenStruck);
        }
        if (attributeGains != null && attributes() == null) {
            throw new IllegalArgumentException("attributeGains: only a creature with attributes has them");
        }
        timedEffects = timedEffects == null ? null : List.copyOf(timedEffects);
        Category.require(category);
    }
}
