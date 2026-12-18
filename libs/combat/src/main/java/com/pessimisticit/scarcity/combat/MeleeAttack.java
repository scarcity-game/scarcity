package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Weapon;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;

/**
 * {@code melee-attack}: {@code source}'s blow at {@code target}: the source's {@link Accuracy} against the target's
 * {@link Evasion} (#1483). The hit is a gaussian with mean {@code ln(accuracy / evasion)} and sd {@link #HIT_SD}; it
 * hits when the value is above 0. So equal accuracy and evasion hit half the time, twice the evasion's accuracy 84%,
 * half of it 16%, and no odds ever reach 0 or 1. The blow is struck with the source's weapon ({@link Arms}). A hit
 * triggers {@code damage}: a gaussian with mean the weapon's {@code damage} × {@code 1 + soft(strength,
 * STRENGTH_K)} and sd {@link #DAMAGE_SD} of it, truncated to [0, largest double), so never negative and with no real
 * upper bound, from the source's position and with the weapon's damage types. Hit or miss, the source joins the target's {@code foes}
 * (docs/resources.md, "Factions"), before the draws.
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
    public static final double SIZE_POWER = 0.5;

    /** Worn kilograms per point of strength at which encumbrance divides evasion by 1.69 ({@link Soft}). */
    public static final double ENCUMBRANCE_K = 10.0;

    /** The evasion factor of a target that can't move (no {@code speed}). */
    public static final double IMMOBILE = 0.25;

    /** The damage draw's sd, as a fraction of its mean. */
    public static final double DAMAGE_SD = 0.1;

    /** The strength at which it adds ln 2 (×1.69) to a weapon's damage ({@link Soft}). */
    public static final double STRENGTH_K = 4.0;

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Effect<Damage.Params> damage;

    public MeleeAttack(Effect<Damage.Params> damage) {
        this.damage = damage;
    }

    public record Params(
            @JsonProperty(required = true) String source,
            @JsonProperty(required = true) String target) {
        public Params {
            Check.text(source, "source");
            Check.text(target, "target");
        }
    }

    /**
     * How well a blow is aimed: {@code weapon × dexterity}.
     *
     * @param weapon the blow weapon's accuracy
     * @param dexterity {@code 1 + soft(dexterity, DEXTERITY_K)}; 1 for a source with no attributes
     */
    public record Accuracy(double weapon, double dexterity, double value) {
    }

    /**
     * How hard the target is to hit: {@code size × dexterity × mobility ÷ encumbrance}.
     *
     * @param size {@code (REFERENCE_RADIUS / radius)^SIZE_POWER}; 1 for a target with no radius
     * @param dexterity {@code 1 + soft(dexterity, DEXTERITY_K)}; 1 for a target with no attributes
     * @param encumbrance {@code 1 + soft(worn kg / strength, ENCUMBRANCE_K)}: every equipped item but the main-hand
     *     weapon; 1 with nothing worn or no attributes
     * @param mobility 1, or {@link #IMMOBILE} for a target with no {@code speed}
     */
    public record Evasion(double size, double dexterity, double encumbrance, double mobility, double value) {
    }

    /** The result of a blow: both sides of the odds, and whether it hit. */
    public record Result(Accuracy accuracy, Evasion evasion, boolean hit) {
    }

    /** The result when there was nothing to strike, or nobody to strike with. */
    public record Skipped(String skipped) {
    }

    /** How much {@code strength} multiplies a blow's or a throw's damage: {@code 1 + soft(strength, STRENGTH_K)}. */
    public static double strengthFactor(double strength) {
        return 1 + Soft.of(strength, STRENGTH_K);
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
        ctx.update(params.target(), entity -> entity.withFoe(params.source()));
        Weapon weapon = new Arms(ctx.peek(params.source())).weapon();
        Accuracy accuracy = accuracy(striker, weapon);
        Evasion evasion = evasion(params.target(), ctx);
        double mean = Math.log(accuracy.value() / evasion.value());
        Draw.Gaussian roll = ctx.draw("hit", Draws.gaussian(ctx.random(), mean, HIT_SD));
        boolean hit = roll.value() > 0;
        ctx.result(new Result(accuracy, evasion, hit));
        if (hit) {
            DamageRoll damageRoll = DamageRoll.around(weapon.damage() * strengthFactor(striker.strength()));
            ctx.trigger(damage.call(Damage.Params.of(params.target(), ctx.peek(params.source()).position(), damageRoll,
                    weapon.damageTypes())));
        }
    }

    private Accuracy accuracy(Attributes striker, Weapon weapon) {
        double dexterity = 1 + Soft.of(striker.dexterity(), DEXTERITY_K);
        return new Accuracy(weapon.accuracy(), dexterity, weapon.accuracy() * dexterity);
    }

    private Evasion evasion(String targetId, AreaView areaView) {
        Entity target = areaView.peek(targetId);
        Attributes attributes = target.attributes();
        double size = target.radius() == null ? 1.0 : Math.pow(REFERENCE_RADIUS / target.radius(), SIZE_POWER);
        double dexterity = attributes == null ? 1.0 : 1 + Soft.of(attributes.dexterity(), DEXTERITY_K);
        double encumbrance = attributes == null ? 1.0
                : 1 + Soft.of(wornKilograms(targetId, areaView) / attributes.strength(), ENCUMBRANCE_K);
        double mobility = target.speed() == null ? IMMOBILE : 1.0;
        return new Evasion(size, dexterity, encumbrance, mobility, size * dexterity * mobility / encumbrance);
    }

    /** The mass of every item {@code holder} has equipped but its main-hand weapon, in kilograms. */
    private double wornKilograms(String holder, AreaView areaView) {
        double grams = 0;
        for (String itemId : areaView.itemsIn(holder)) {
            Item item = areaView.peekItem(itemId);
            if (item.equipped() && !item.slots().contains(Slot.HAND_MAIN)) {
                grams += item.mass();
            }
        }
        return grams / GRAMS_PER_KILOGRAM;
    }
}
