package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import java.util.ArrayList;
import java.util.List;

/**
 * What a blow and a throw share ({@link MeleeAttack}, {@link LineAttack}): the target counts the attacker among its
 * {@code foes}, hit or miss; the logged {@code hit} draw decides; both discover the skills they used; and a hit
 * triggers {@code damage}.
 */
final class Attack {

    private final Effect<Damage.Params> damage;
    private final Effect<DiscoverSkill.Params> discoverSkill;

    Attack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill) {
        this.damage = damage;
        this.discoverSkill = discoverSkill;
    }

    /** What came of it. */
    record Outcome(MeleeAttack.Blow blow, boolean hit) {
    }

    /** {@code source} attacks {@code target}, which has hp, with {@code weapon}. */
    Outcome run(String source, String target, WeaponStats weapon, EffectContext ctx) {
        ctx.update(target, entity -> entity.withFoe(source));
        MeleeAttack.Blow blow = MeleeAttack.Blow.of(ctx, source, target, weapon);
        Draw.Gaussian roll = ctx.draw("hit", Draws.gaussian(ctx.random(), blow.hitMean(), MeleeAttack.HIT_SD));
        boolean hit = roll.value() > 0;
        discover(source, List.of(weapon.skill()), ctx);
        discover(target, taught(ctx.peek(target), blow.worn()), ctx);
        if (hit) {
            ctx.trigger(damage.call(Damage.Params.of(target, ctx.peek(source).position(),
                    DamageRoll.around(blow.force().mean()), weapon.damageTypes())));
        }
        return new Outcome(blow, hit);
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
