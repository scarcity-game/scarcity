package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Soft;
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
 * triggers {@code damage}: a gaussian with mean the weapon's {@code damage} × {@code 1 + soft(strength,
 * STRENGTH_K)} × the weapon skill's factor and sd {@link #DAMAGE_SD} of it, truncated to [0, largest double), so never
 * negative and with no real upper bound, from the source's position and with the weapon's damage types. Hit or miss,
 * the source joins the target's {@code foes} (docs/creatures.md, "Factions"), before the draws.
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

    /** The damage draw's sd, as a fraction of its mean. */
    public static final double DAMAGE_SD = 0.1;

    /** The strength at which it adds ln 2 (×1.69) to a weapon's damage ({@link Soft}). */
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

    private final Effect<Damage.Params> damage;
    private final Effect<DiscoverSkill.Params> discoverSkill;
    private final Effect<Noise.Params> noise;

    public MeleeAttack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill,
            Effect<Noise.Params> noise) {
        this.damage = damage;
        this.discoverSkill = discoverSkill;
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
            Check.text(source, "source");
            Check.text(target, "target");
        }

        /** A blow with the source's weapon. */
        public Params(String source, String target) {
            this(source, target, null);
        }
    }

    /**
     * How well a blow is aimed: {@code weapon × dexterity × skill}.
     *
     * @param weapon the blow weapon's accuracy
     * @param dexterity {@code 1 + soft(dexterity, DEXTERITY_K)}; 1 for a source with no attributes
     * @param skill the {@link #skillFactor} of the source's level in the blow weapon's skill
     */
    public record Accuracy(double weapon, double dexterity, double skill, double value) {
    }

    /**
     * How hard the target is to hit: {@code size × dexterity × dodging × shield × mobility ÷ encumbrance}.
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
     */
    public record Evasion(double size, double dexterity, double dodging, double shield, double encumbrance,
            double armour, double mobility, double value) {
    }

    /**
     * How hard a hit lands, before the draw: {@code weapon × strength × skill}.
     *
     * @param weapon the blow weapon's damage
     * @param strength {@link #strengthFactor}
     * @param skill the {@link #skillFactor} of the source's level in the blow weapon's skill
     * @param mean the mean of the damage draw, the product of the three
     */
    public record Force(double weapon, double strength, double skill, double mean) {
    }

    /** The result of a blow: both sides of the odds, the force a hit would have, and whether it hit. */
    public record Result(Accuracy accuracy, Evasion evasion, Force force, boolean hit) {
    }

    /** A blow before its draws: both sides of the odds, the force of a hit, and what the target wears. */
    record Blow(Accuracy accuracy, Evasion evasion, Force force, Worn worn) {

        /** The blow {@code source}, which has attributes, would strike {@code target} with {@code weapon}. */
        static Blow of(AreaView areaView, String source, String target, WeaponStats weapon) {
            Entity striker = areaView.peek(source);
            double skill = skillFactor(striker.skill(weapon.skill()));
            Worn worn = MeleeAttack.worn(target, areaView);
            return new Blow(MeleeAttack.accuracy(striker.attributes(), weapon, skill),
                    MeleeAttack.evasion(areaView.peek(target), worn),
                    MeleeAttack.force(striker.attributes(), weapon, skill), worn);
        }

        /** The mean of the {@code hit} draw. */
        double hitMean() {
            return Math.log(accuracy.value() / evasion.value());
        }
    }

    /** The result when there was nothing to strike, or nobody to strike with. */
    public record Skipped(String skipped) {
    }

    /** How much {@code strength} multiplies a blow's or a throw's damage: {@code 1 + soft(strength, STRENGTH_K)}. */
    public static double strengthFactor(double strength) {
        return 1 + Soft.of(strength, STRENGTH_K);
    }

    /** How much {@code dexterity} multiplies accuracy and evasion: {@code 1 + soft(dexterity, DEXTERITY_K)}. */
    static double dexterityFactor(double dexterity) {
        return 1 + Soft.of(dexterity, DEXTERITY_K);
    }

    /** How much a skill at {@code level} multiplies what it is for: {@code 1 + soft(level, SKILL_K)}; 1 at 0. */
    public static double skillFactor(double level) {
        return 1 + Soft.of(level, SKILL_K);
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
        ctx.update(params.target(), entity -> entity.withFoe(params.source()));
        Entity source = ctx.peek(params.source());
        WeaponStats weapon = params.shield() == null ? new Arms(source).weapon()
                : Bash.blowOf(ctx.peekItem(params.shield()).mass());
        Blow blow = Blow.of(ctx, params.source(), params.target(), weapon);
        Draw.Gaussian roll = ctx.draw("hit", Draws.gaussian(ctx.random(), blow.hitMean(), HIT_SD));
        boolean hit = roll.value() > 0;
        ctx.result(new Result(blow.accuracy(), blow.evasion(), blow.force(), hit));
        discover(params.source(), List.of(weapon.skill()), ctx);
        discover(params.target(), discoveredBy(target, blow.worn()), ctx);
        if (hit) {
            ctx.trigger(damage.call(Damage.Params.of(params.target(), source.position(),
                    DamageRoll.around(blow.force().mean()), weapon.damageTypes())));
        }
        ctx.trigger(noise.call(new Noise.Params(Noise.Kind.FIGHT, new Din(weapon.damageTypes()).of(hit), source.position(),
                null, params.source())));
    }

    /** What being struck at teaches the target: dodging, and armour and shields when it wears body armour or holds one. */
    private static List<String> discoveredBy(Entity target, Worn worn) {
        if (target.attributes() == null) {
            return List.of();
        }
        List<String> skills = new ArrayList<>(List.of(DODGING));
        if (worn.bodyArmour()) {
            skills.add(ARMOUR);
        }
        if (worn.shield() > 0) {
            skills.add(SHIELDS);
        }
        return skills;
    }

    /** Triggers {@code discover-skill} for each of {@code skills} that {@code id} has not discovered yet. */
    private void discover(String id, List<String> skills, EffectContext ctx) {
        for (String skill : skills) {
            if (!ctx.peek(id).skills().containsKey(skill)) {
                ctx.trigger(discoverSkill.call(new DiscoverSkill.Params(id, skill)));
            }
        }
    }

    /** How hard a hit with {@code weapon} by one with {@code striker} and the skill factor {@code skill} lands. */
    static Force force(Attributes striker, WeaponStats weapon, double skill) {
        double strength = strengthFactor(striker.strength());
        return new Force(weapon.damage(), strength, skill, weapon.damage() * strength * skill);
    }

    /** How well a blow with {@code weapon} by one with {@code striker} and the skill factor {@code skill} is aimed. */
    static Accuracy accuracy(Attributes striker, WeaponStats weapon, double skill) {
        double dexterity = dexterityFactor(striker.dexterity());
        return new Accuracy(weapon.accuracy(), dexterity, skill, weapon.accuracy() * dexterity * skill);
    }

    /** How hard {@code target}, wearing {@code worn}, is to hit. */
    static Evasion evasion(Entity target, Worn worn) {
        Attributes attributes = target.attributes();
        double size = target.radius() == null ? 1.0 : Math.pow(REFERENCE_RADIUS / target.radius(), SIZE_POWER);
        double dexterity = attributes == null ? 1.0 : dexterityFactor(attributes.dexterity());
        double dodging = skillFactor(target.skill(DODGING));
        double shield = 1 + worn.shield() * skillFactor(target.skill(SHIELDS));
        double armour = skillFactor(target.skill(ARMOUR));
        double encumbrance = attributes == null ? 1.0
                : 1 + Soft.of(worn.kilograms() / attributes.strength() / armour, ENCUMBRANCE_K);
        double mobility = target.speed() == null ? IMMOBILE : 1.0;
        return new Evasion(size, dexterity, dodging, shield, encumbrance, armour, mobility,
                size * dexterity * dodging * shield * mobility / encumbrance);
    }

    /**
     * What a holder has equipped that matters to evasion.
     *
     * @param kilograms the mass of every item but its main-hand weapon
     * @param shield the sum of the equipped items' {@link Equippable#evasion}; 0 with none
     * @param bodyArmour whether {@link BodyArmour} is equipped
     */
    record Worn(double kilograms, double shield, boolean bodyArmour) {
    }

    /** Whether {@code equippable} weighs on its holder's evasion: equipped, and not its main-hand weapon. */
    static boolean burdens(Equippable equippable) {
        return equippable.equipped() && !equippable.slots().contains(Slot.HAND_MAIN);
    }

    /** What {@code holder} has equipped that matters to evasion. */
    static Worn worn(String holder, AreaView areaView) {
        double grams = 0;
        double shield = 0;
        boolean bodyArmour = false;
        for (String itemId : areaView.itemsIn(holder)) {
            Item item = areaView.peekItem(itemId);
            if (item instanceof Equippable equippable && burdens(equippable)) {
                grams += equippable.mass();
                shield += equippable.evasion();
                bodyArmour |= equippable instanceof BodyArmour;
            }
        }
        return new Worn(grams / GRAMS_PER_KILOGRAM, shield, bodyArmour);
    }
}
