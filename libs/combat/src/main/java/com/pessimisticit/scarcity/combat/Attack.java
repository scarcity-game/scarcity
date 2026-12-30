package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import java.util.ArrayList;
import java.util.List;

/**
 * What a blow and a throw share ({@link MeleeAttack}, {@link LineAttack}): the target counts the attacker among its
 * {@code foes}, hit or miss; the logged {@code hit} draw decides, and says whether a hit is crushing
 * ({@link MeleeAttack#crushingAbove}); both discover the skills they used; and a hit triggers {@code damage}, unless
 * the target dodges it.
 */
final class Attack {

    private final Effect<Damage.Params> damage;
    private final Effect<DiscoverSkill.Params> discoverSkill;

    Attack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill) {
        this.damage = damage;
        this.discoverSkill = discoverSkill;
    }

    /** What came of it; {@code dodged} and {@code crushing} are true or, for one that wasn't, null. */
    record Outcome(MeleeAttack.Blow blow, boolean hit, Boolean dodged, Boolean crushing) {
    }

    /**
     * An attack at {@code target} that has been drawn.
     *
     * @param onTarget it hits, unless it is dodged
     * @param crushing it is crushing if it hits
     */
    record Aimed(String target, MeleeAttack.Blow blow, boolean onTarget, boolean crushing) {

        /** The draw of the damage it does. */
        DamageRoll damageRoll() {
            return DamageRoll.around(blow.force().mean() * (crushing ? MeleeAttack.CRUSHING_DAMAGE : 1.0));
        }
    }

    /** {@code source} attacks {@code target}, which has hp, with {@code weapon}. */
    Outcome run(String source, String target, WeaponStats weapon, EffectContext ctx) {
        Aimed aimed = aim(source, target, weapon, ctx);
        boolean dodged = aimed.onTarget() && !lands(source, aimed, weapon, ctx);
        boolean hit = aimed.onTarget() && !dodged;
        fought(source, hit, List.of(target), ctx);
        return new Outcome(aimed.blow(), hit, dodged ? true : null, hit && aimed.crushing() ? true : null);
    }

    /** Draws whether {@code source} hits {@code target}; both learn from it. */
    Aimed aim(String source, String target, WeaponStats weapon, EffectContext ctx) {
        ctx.update(target, entity -> entity.withFoe(source));
        MeleeAttack.Blow blow = MeleeAttack.Blow.of(ctx, source, target, weapon);
        Draw.Gaussian roll = ctx.draw("hit", ctx.draws().gaussian(blow.hitMean(), MeleeAttack.HIT_SD));
        discover(source, List.of(weapon.skill()), ctx);
        discover(target, taught(ctx.peek(target), blow.worn()), ctx);
        return new Aimed(target, blow, roll.value() > 0,
                roll.value() > MeleeAttack.crushingAbove(blow.hitMean()));
    }

    /** Hurts the target of {@code aimed}, unless it has a dodge left, which this spends; whether it hurt it. */
    boolean lands(String source, Aimed aimed, WeaponStats weapon, EffectContext ctx) {
        String target = aimed.target();
        Entity struck = ctx.peek(target);
        if (struck.left(Uses.Use.DODGE, ctx.time()) > 0.0) {
            change(target, struck.spent(Uses.Use.DODGE, 1.0, ctx.time()), ctx);
            return false;
        }
        ctx.trigger(damage.call(Damage.Params.of(target, ctx.peek(source).position(), aimed.damageRoll(),
                weapon.damageTypes())));
        return true;
    }

    /** What a blow does to the effects on both sides: one that {@code hit} is counted, and any is a fight. */
    void fought(String source, boolean hit, List<String> targets, EffectContext ctx) {
        double now = ctx.time();
        Entity striker = ctx.peek(source);
        change(source, (hit ? striker.spent(Uses.Use.LAND, 1.0, now) : striker).fought(now), ctx);
        targets.forEach(target -> change(target, ctx.peek(target).fought(now), ctx));
    }

    /** Makes {@code id} {@code after}, unless it is that already: nothing is written of one on which nothing works. */
    static void change(String id, Entity after, EffectContext ctx) {
        if (!after.equals(ctx.peek(id))) {
            ctx.update(id, _ -> after);
        }
    }

    /** What being attacked teaches: dodging, and armour and shields to one that wears body armour or holds one. */
    private static List<String> taught(Entity target, MeleeAttack.Worn worn) {
        if (target.attributes() == null) {
            return List.of();
        }
        List<String> skills = new ArrayList<>(List.of(MeleeAttack.DODGING));
        if (worn.bodyArmour()) {
            skills.add(MeleeAttack.ARMOUR);
        }
        if (worn.shield() > 0) {
            skills.add(MeleeAttack.SHIELDS);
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
}
