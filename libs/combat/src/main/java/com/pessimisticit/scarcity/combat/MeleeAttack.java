package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code melee-attack}: {@code source}'s blow at {@code target}: the source's {@link Accuracy} against the target's
 * {@link Evasion} (#1483). The hit is a gaussian with mean {@code ln(accuracy / evasion)} and sd {@link #HIT_SD}; it
 * hits when the value is above 0. So equal accuracy and evasion hit half the time, twice the evasion's accuracy 84%,
 * half of it 16%, and no odds ever reach 0 or 1. The blow is struck with the source's weapon ({@link Arms}), or
 * with the {@code shield} it names ({@link Bash#blowOf}); skipped when that shield is gone. A hit
 * triggers {@code damage}: a split gaussian with mode the weapon's {@code damage} × {@code 1 + soft(power,
 * STRENGTH_K)} × the weapon skill's factor, truncated to [0, largest double), so never negative and with no real upper
 * bound, from the source's position and with the weapon's damage types. Its sds are {@link #DAMAGE_SD} of the mode,
 * the one below shortened by strength and the one above lengthened by dexterity ({@link Handling}). A crushing hit
 * ({@link #crushingAbove}) has {@link #CRUSHING_DAMAGE} times the mode and sds, and the weapon's {@link Procs}, drawn
 * between the two, multiply them too. Hit or miss, the source joins the target's {@code foes} (docs/creatures.md,
 * "Factions"), before the draws.
 *
 * <p>Skills (docs/creatures.md, "Skills"): each is a factor {@code 1 + soft(skill, SKILL_K)}, 1 for one not
 * discovered ({@link #skillFactor}), and no draw changes. The weapon's skill multiplies accuracy and damage;
 * {@code dodging} multiplies evasion, a shield's evasion bonus grows with {@code shields}, and {@code armour} eases
 * encumbrance. Hit or miss, the blow discovers its weapon's skill for the source, and {@code dodging} for a target
 * with attributes, {@code armour} for one wearing body armour and {@code shields} for one holding a shield
 * ({@code discover-skill}, triggered before any damage).
 */
public final class MeleeAttack implements Effect<MeleeAttack.Params> {

    public static final String NAME = "melee-attack";

    /** The hit draw's sd, on the log scale of accuracy over evasion. */
    public static final double HIT_SD = 0.7;

    /** How many times the target's evasion the accuracy has to be for half of all blows to be crushing. */
    public static final double CRUSHING = 2.0;

    /**
     * What the {@link #HIT_SD} of the luck comes to when it decides whether a hit is crushing. Smaller is steeper: at
     * this one 1.8% of blows are crushing when accuracy and evasion are equal, and never 2% ({@link #crushingAbove}).
     */
    public static final double CRUSHING_SD = 0.33;

    /** How many times the damage a crushing hit does. */
    public static final double CRUSHING_DAMAGE = 1.5;

    /** The dexterity at which it adds ln 2 (×1.69) to accuracy and evasion ({@link Soft}). */
    public static final double DEXTERITY_K = 5.0;

    /** The radius, in metres, of a target of size 1: a human's. Smaller targets are harder to hit. */
    public static final double REFERENCE_RADIUS = 0.25;

    /** How strongly size matters: evasion's size term is {@code (REFERENCE_RADIUS / radius)^SIZE_POWER}. */
    public static final double SIZE_POWER = 0.3;

    /** Worn kilograms per point of strength at which encumbrance divides evasion by 1.69 ({@link Soft}). */
    public static final double ENCUMBRANCE_K = 10.0;

    /** The evasion factor of a target that can't move (no {@code speed}). */
    public static final double IMMOBILE = 0.25;

    /** The damage draw's sds, as a fraction of its mode, before strength and dexterity. */
    public static final double DAMAGE_SD = 0.1;

    /** The strength that divides the damage draw's lower sd by 1.69, and dexterity that multiplies its upper so. */
    public static final double TAIL_K = 4.0;

    /** The strength, or dexterity by a weapon's finesse, that adds ln 2 (×1.69) to its damage ({@link Soft}). */
    public static final double STRENGTH_K = 4.0;

    /** The skill level at which a skill adds ln 2 (×1.69) to what it multiplies ({@link Soft}). */
    public static final double SKILL_K = 9.0;

    /** The skill a target discovers when struck at. */
    public static final String DODGING = "dodging";

    /** The skill discovered by a target wearing body armour. */
    public static final String ARMOUR = "armour";

    /** The skill discovered by a target holding a shield. */
    public static final String SHIELDS = "shields";

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Attack attack;
    private final Effect<Noise.Params> noise;

    public MeleeAttack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill,
            Effect<Noise.Params> noise) {
        this.attack = new Attack(damage, discoverSkill, Procs.STANDARD, true);
        this.noise = noise;
    }

    /**
     * @param shield the id of the shield the blow is struck with ({@link Bash}); null for the source's weapon
     *     ({@link Arms})
     */
    public record Params(
            @JsonProperty(required = true) String source,
            @JsonProperty(required = true) String target,
            String shield) {
        public Params {
            Check.of("source").text(source);
            Check.of("target").text(target);
        }

        /** A blow with the source's weapon. */
        public Params(String source, String target) {
            this(source, target, null);
        }
    }

    /**
     * How well a blow is aimed: {@code weapon × dexterity × skill × effects}.
     *
     * @param weapon the blow weapon's accuracy
     * @param dexterity {@code 1 + soft(dexterity, DEXTERITY_K)}; 1 for a source with no attributes
     * @param skill the {@link #skillFactor} of the source's level in the blow weapon's skill
     * @param effects what works on the source for a while multiplies it by ({@link Capacity#ACCURACY}); 1 with nothing
     */
    public record Accuracy(double weapon, double dexterity, double skill, double effects, double value) {
    }

    /**
     * How hard the target is to hit: {@code size × dexterity × dodging × shield × mobility × effects ÷ encumbrance}.
     *
     * @param size {@code (REFERENCE_RADIUS / radius)^SIZE_POWER}; 1 for a target with no radius
     * @param dexterity {@code 1 + soft(dexterity, DEXTERITY_K)}; 1 for a target with no attributes
     * @param dodging the {@link #skillFactor} of the target's {@code dodging}
     * @param shield {@code 1 + the equipped shields' evasion × the skillFactor of the target's shields skill}; 1 with
     *     no shield
     * @param encumbrance {@code 1 + soft(worn kg / strength / armour, ENCUMBRANCE_K)}: every equipped item but the
     *     main-hand weapon; 1 with nothing worn or no attributes
     * @param armour the {@link #skillFactor} of the target's {@code armour}, which divides the worn kilograms
     * @param mobility 1, or {@link #IMMOBILE} for a target with no {@code speed}
     * @param effects what works on the target multiplies it by ({@link Capacity#EVASION}); 1 with nothing
     */
    public record Evasion(double size, double dexterity, double dodging, double shield, double encumbrance,
            double armour, double mobility, double effects, double value) {
    }

    /**
     * How hard a hit lands, before the draw: {@code weapon × attributes × skill}.
     *
     * @param weapon the blow weapon's damage
     * @param attributes {@link Handling#attributeFactor}: strength and dexterity, as the weapon splits them
     * @param skill the {@link #skillFactor} of the source's level in the blow weapon's skill
     * @param mode the likeliest damage, the product of the three: what the damage draw is about
     * @param left the draw's sd below the mode, as a fraction of it: {@link #DAMAGE_SD} ÷ what strength shortens it by
     * @param right the sd above the mode, likewise: {@link #DAMAGE_SD} × what dexterity lengthens it by
     */
    public record Force(double weapon, double attributes, double skill, double mode, double left, double right) {
    }

    /**
     * The result of a blow: both sides of the odds, the force a hit would have, and whether it hit.
     *
     * @param dodged true when it would have hit, and one of the target's dodges ({@link Uses.Use#DODGE}) made it miss;
     *     absent otherwise
     * @param crushing true when it hit and was crushing; absent otherwise
     * @param procs the names of the weapon's procs that the hit set off; absent for none
     */
    public record Result(Accuracy accuracy, Evasion evasion, Force force, boolean hit, Boolean dodged,
            Boolean crushing, List<String> procs) {
    }

    /** A blow before its draws: both sides of the odds, the force of a hit, and what the target wears. */
    record Blow(Accuracy accuracy, Evasion evasion, Force force, Worn worn) {

        /** The blow {@code source} would strike {@code target} with {@code weapon}. */
        static Blow of(AreaView areaView, String source, String target, WeaponStats weapon) {
            double now = areaView.time();
            Entity striker = areaView.peek(source).affected(now);
            double skill = skillFactor(striker.skill(weapon.skill()));
            Worn worn = Worn.of(target, areaView);
            Handling handling = new Handling(striker.attributes(), weapon);
            return new Blow(handling.accuracy(skill, striker.changed(Capacity.ACCURACY, 1.0, now)),
                    worn.evasion(areaView.peek(target).affected(now), now), handling.force(skill), worn);
        }

        /** The mean of the {@code hit} draw. */
        double hitMean() {
            return Math.log(accuracy.value() / evasion.value());
        }
    }

    /** The result when there was nothing to strike, or nobody to strike with. */
    public record Skipped(String skipped) {
    }

    /**
     * What a {@code hit} draw of {@code mean} is above when the hit is crushing. The accuracy has to beat
     * {@link #CRUSHING} times the evasion with luck that counts for less than it does for a hit:
     * {@code mean + luck × CRUSHING_SD / HIT_SD > ln(CRUSHING)}, solved for the draw, {@code mean + luck}. Not below 0,
     * since only a hit crushes: from 3.7 times the evasion on, every hit does.
     */
    static double crushingAbove(double mean) {
        return Math.max(0.0, mean + (Math.log(CRUSHING) - mean) * HIT_SD / CRUSHING_SD);
    }

    /** How much {@code dexterity} multiplies accuracy and evasion: {@code 1 + soft(dexterity, DEXTERITY_K)}. */
    static double dexterityFactor(double dexterity) {
        return 1 + new Soft(DEXTERITY_K).of(dexterity);
    }

    /** How much a skill at {@code level} multiplies what it is for: {@code 1 + soft(level, SKILL_K)}; 1 at 0. */
    public static double skillFactor(double level) {
        return 1 + new Soft(SKILL_K).of(level);
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ATTACK.involving(areaView, params.source(), params.target());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        if (!ctx.exists(params.source()) || !ctx.exists(params.target())) {
            ctx.result(new Skipped("gone"));
            return;
        }
        Attributes striker = ctx.peek(params.source()).attributes();
        Entity target = ctx.peek(params.target());
        if (striker == null || !target.damageable()) {
            ctx.result(new Skipped(striker == null ? "no attributes" : "no hp"));
            return;
        }
        if (params.shield() != null && !ctx.items().containsKey(params.shield())) {
            ctx.result(new Skipped("no shield"));
            return;
        }
        WeaponStats weapon = params.shield() == null ? new Arms(ctx.peek(params.source())).weapon()
                : Bash.blowOf(ctx.peekItem(params.shield()).mass());
        Attack.Outcome outcome = attack.run(params.source(), params.target(), weapon, ctx);
        Blow blow = outcome.blow();
        ctx.result(new Result(blow.accuracy(), blow.evasion(), blow.force(), outcome.hit(), outcome.dodged(),
                outcome.crushing(), outcome.procs()));
        ctx.trigger(noise.call(new Noise.Params(Noise.Kind.FIGHT, new Din(weapon.damageTypes()).of(outcome.hit()),
                ctx.peek(params.source()).position(), null, params.source())));
    }

    /**
     * What a holder has equipped that matters to evasion.
     *
     * @param items every equipped item but the main-hand weapon, in the order the holder holds them
     * @param kilograms their mass
     * @param shield the sum of their {@link Equippable#evasion}; 0 with none
     * @param bodyArmour whether {@link BodyArmour} is among them
     */
    record Worn(List<Equippable> items, double kilograms, double shield, boolean bodyArmour) {

        /** What {@code holder} has equipped that matters to evasion. */
        static Worn of(String holder, AreaView areaView) {
            List<Equippable> items = new ArrayList<>();
            double grams = 0;
            double shield = 0;
            boolean bodyArmour = false;
            for (String itemId : areaView.itemsIn(holder)) {
                Item item = areaView.peekItem(itemId);
                if (item instanceof Equippable equippable && equippable.equipped()
                        && !equippable.slots().contains(Slot.HAND_MAIN)) {
                    items.add(equippable);
                    grams += equippable.mass();
                    shield += equippable.evasion();
                    bodyArmour |= equippable instanceof BodyArmour;
                }
            }
            return new Worn(items, grams / GRAMS_PER_KILOGRAM, shield, bodyArmour);
        }

        /** How hard {@code target}, as it is at {@code time} and wearing this, is to hit. */
        Evasion evasion(Entity target, double time) {
            Attributes attributes = target.attributes();
            double size = target.radius() == null ? 1.0 : Math.pow(REFERENCE_RADIUS / target.radius(), SIZE_POWER);
            double dexterity = attributes == null ? 1.0 : dexterityFactor(attributes.dexterity());
            double dodging = skillFactor(target.skill(DODGING));
            double shielding = 1 + shield * skillFactor(target.skill(SHIELDS));
            double armour = skillFactor(target.skill(ARMOUR));
            double encumbrance = attributes == null ? 1.0
                    : 1 + new Soft(ENCUMBRANCE_K).of(kilograms / attributes.strength() / armour);
            double mobility = target.speed() == null ? IMMOBILE : 1.0;
            double effects = target.changed(Capacity.EVASION, 1.0, time);
            return new Evasion(size, dexterity, dodging, shielding, encumbrance, armour, mobility, effects,
                    size * dexterity * dodging * shielding * mobility * effects / encumbrance);
        }
    }
}
