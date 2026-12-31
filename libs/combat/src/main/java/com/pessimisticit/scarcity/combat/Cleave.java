package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WeaponStats;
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
 * {@code cleave}: what a strike sets off instead of {@code melee-attack} while the striker has cleaves left
 * ({@link Uses.Use#CLEAVE}). It draws a {@code hit} against {@code target}, then against every other enemy within the
 * weapon's reach, by id; if any hits, every one of them is hit, each with its own {@code damage}, crushing for those
 * whose own draw was. Enemies are those
 * either of the two would attack ({@link Factions}): it never strikes a neutral but the target itself. It spends one
 * cleave if it hit and there was more than one to hit.
 */
public final class Cleave implements Effect<Cleave.Params> {

    public static final String NAME = "cleave";

    private final Attack attack;
    private final Effect<Noise.Params> noise;

    public Cleave(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill,
            Effect<Noise.Params> noise) {
        this.attack = new Attack(damage, discoverSkill, Procs.STANDARD, true);
        this.noise = noise;
    }

    public record Params(@JsonProperty(required = true) String source, @JsonProperty(required = true) String target) {
        public Params {
            Check.of("source").text(source);
            Check.of("target").text(target);
        }
    }

    /**
     * One of those struck at.
     *
     * @param onTarget whether its own draw hit
     * @param dodged true when it was to be hit and dodged; absent otherwise
     * @param crushing true when it was hit and its own draw was crushing; absent otherwise
     * @param procs the names of the procs that its hit set off; absent for none
     */
    public record Struck(String target, MeleeAttack.Evasion evasion, boolean onTarget,
            @JsonInclude(JsonInclude.Include.NON_NULL) Boolean dodged,
            @JsonInclude(JsonInclude.Include.NON_NULL) Boolean crushing,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<String> procs) {

        private static Struck missed(Attack.Aimed aimed) {
            return new Struck(aimed.target(), aimed.blow().evasion(), false, null, null, null);
        }

        private static Struck hit(Attack.Aimed aimed, Attack.Landing landing) {
            return new Struck(aimed.target(), aimed.blow().evasion(), aimed.onTarget(),
                    landing.dodged() ? true : null, aimed.crushing() && !landing.dodged() ? true : null,
                    landing.procs());
        }
    }

    /** The result: the striker's side, everyone struck at in the order drawn, and whether they were hit. */
    public record Result(MeleeAttack.Accuracy accuracy, MeleeAttack.Force force, List<Struck> struck, boolean hit) {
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
        String source = params.source();
        if (!ctx.exists(source) || !ctx.exists(params.target()) || !ctx.peek(params.target()).damageable()) {
            ctx.result(new MeleeAttack.Skipped("gone"));
            return;
        }
        WeaponStats weapon = new Arms(ctx.peek(source)).weapon();
        List<String> targets = targets(params, ctx);
        List<Attack.Aimed> aimed = targets.stream().map(target -> attack.aim(source, target, weapon, ctx)).toList();
        boolean hit = aimed.stream().anyMatch(Attack.Aimed::onTarget);
        List<Struck> struck = new ArrayList<>();
        for (Attack.Aimed each : aimed) {
            if (hit) {
                struck.add(Struck.hit(each, attack.land(source, each, weapon, ctx)));
            } else {
                attack.sensed(source, each.target(), false, ctx);
                struck.add(Struck.missed(each));
            }
        }
        boolean landed = hit && struck.stream().anyMatch(each -> each.dodged() == null);
        attack.fought(source, landed, targets, ctx);
        if (landed && targets.size() > 1) {
            Attack.change(source, ctx.peek(source).spent(Uses.Use.CLEAVE, 1.0, ctx.time()), ctx);
        }
        MeleeAttack.Blow blow = aimed.getFirst().blow();
        ctx.result(new Result(blow.accuracy(), blow.force(), struck, landed));
        ctx.trigger(noise.call(new Noise.Params(Noise.Kind.FIGHT, new Din(weapon.damageTypes()).of(landed),
                ctx.peek(source).position(), null, source)));
    }

    /** The target, then the other enemies in reach, by id. */
    private static List<String> targets(Params params, EffectContext ctx) {
        Entity striker = ctx.peek(params.source());
        List<String> targets = new ArrayList<>(List.of(params.target()));
        ctx.entities().entrySet().stream()
                .filter(other -> !List.of(params.source(), params.target()).contains(other.getKey()))
                .filter(other -> other.getValue().damageable() && other.getValue().radius() != null)
                .filter(other -> enemies(params.source(), other.getKey(), ctx))
                .filter(other -> new Reach(striker, other.getValue()).inReach(ctx))
                .forEach(other -> targets.add(other.getKey()));
        return targets;
    }

    /** Whether either of the two would attack the other. */
    private static boolean enemies(String one, String other, AreaView areaView) {
        return hostile(one, other, areaView) || hostile(other, one, areaView);
    }

    private static boolean hostile(String self, String other, AreaView areaView) {
        return areaView.factions().hostile(areaView.peek(self), other, areaView.peek(other).side());
    }
}
