package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.Proc;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.ArrayList;
import java.util.List;

/**
 * What a blow and a throw share ({@link MeleeAttack}, {@link LineAttack}): the target counts the attacker among its
 * {@code foes}, hit or miss; the logged {@code hit} draw decides, and says whether a hit is crushing
 * ({@link MeleeAttack#crushingAbove}); both discover the skills they used; and a hit draws the
 * weapon's {@link Procs} and triggers {@code damage}, then what they set off, unless the target dodges it. Hit or
 * miss, a target that doesn't perceive the attacker learns which way it came from (docs/actions.md, "Unseen
 * attacks").
 */
final class Attack {

    private final Effect<Damage.Params> damage;
    private final Effect<DiscoverSkill.Params> discoverSkill;
    private final Procs procs;
    private final Effect<Feel.Params> feel;

    /** Whether these are melee blows, whose damage names the striker: a throw's doesn't. */
    private final boolean melee;

    Attack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill, Procs procs, boolean melee) {
        this.damage = damage;
        this.discoverSkill = discoverSkill;
        this.procs = procs;
        this.feel = Feel.INSTANCE;
        this.melee = melee;
    }

    /**
     * What came of it; {@code dodged} and {@code crushing} are true or, for one that wasn't, null, and {@code procs}
     * the names of those it set off, null for none.
     */
    record Outcome(MeleeAttack.Blow blow, boolean hit, Boolean dodged, Boolean crushing, List<String> procs) {
    }

    /** What came of a hit: the target {@code dodged} it, or it set off these {@code procs}, by name; null for none. */
    record Landing(boolean dodged, List<String> procs) {

        private static final Landing DODGED = new Landing(true, null);

        private static Landing of(List<Proc> setOff) {
            return new Landing(false, setOff.isEmpty() ? null : setOff.stream().map(Proc::name).toList());
        }
    }

    /**
     * An attack at {@code target} that has been drawn.
     *
     * @param onTarget it hits, unless it is dodged
     * @param crushing it is crushing if it hits
     */
    record Aimed(String target, MeleeAttack.Blow blow, boolean onTarget, boolean crushing) {

        /** The draw of the damage it does, {@code factor} being what its procs multiply it by. */
        DamageRoll damageRoll(double factor) {
            return DamageRoll.of(blow.force(), crushing ? MeleeAttack.CRUSHING_DAMAGE * factor : factor);
        }
    }

    /** {@code source} attacks {@code target}, which has hp, with {@code weapon}. */
    Outcome run(String source, String target, WeaponStats weapon, EffectContext ctx) {
        Aimed aimed = aim(source, target, weapon, ctx);
        if (!aimed.onTarget()) {
            sensed(source, target, false, ctx);
            fought(source, false, List.of(target), ctx);
            return new Outcome(aimed.blow(), false, null, null, null);
        }
        Landing landing = land(source, aimed, weapon, ctx);
        boolean hit = !landing.dodged();
        fought(source, hit, List.of(target), ctx);
        return new Outcome(aimed.blow(), hit, hit ? null : true, hit && aimed.crushing() ? true : null,
                landing.procs());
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

    /** Hurts the target of {@code aimed}, unless it has a dodge left, which this spends. */
    Landing land(String source, Aimed aimed, WeaponStats weapon, EffectContext ctx) {
        String target = aimed.target();
        Entity struck = ctx.peek(target);
        if (struck.left(Uses.Use.DODGE, ctx.time()) > 0.0) {
            change(target, struck.spent(Uses.Use.DODGE, 1.0, ctx.time()), ctx);
            sensed(source, target, false, ctx);
            return Landing.DODGED;
        }
        Entity striker = ctx.peek(source);
        List<Proc> setOff = procs.draw(striker, weapon, ctx);
        // Before the damage, which may kill the target: what it felt is still its to be told.
        sensed(source, target, true, ctx);
        ctx.trigger(damage.call(Damage.Params.of(target, striker.position(), aimed.damageRoll(Procs.damage(setOff)),
                weapon.damageTypes(), melee ? source : null)));
        setOff.forEach(proc -> proc.effects(source, target).forEach(ctx::trigger));
        return Landing.of(setOff);
    }

    /**
     * Tells {@code target}, if it doesn't perceive {@code source}, which way an attack that {@code hit} or not came
     * from: one a user plays by an effect of its own, a mob into its memory, an npc not at all. No draws.
     */
    void sensed(String source, String target, boolean hit, EffectContext ctx) {
        Entity struck = ctx.peek(target);
        boolean user = ctx.playedByUser(target);
        if (!user && !struck.keepsMemory()) {
            return;
        }
        Entity striker = ctx.peek(source);
        if (Sight.of(struck, ctx).perceives(striker)) {
            return;
        }
        Compass direction = struck.position().compassTo(striker.position());
        if (user) {
            ctx.trigger(feel.call(new Feel.Params(target, direction, hit)));
        } else {
            ctx.attacked(target, new UnseenAttack(direction, ctx.time()));
        }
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
