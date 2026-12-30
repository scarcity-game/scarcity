package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Range;
import java.util.List;
import java.util.Optional;

/**
 * {@code bash}: a blow with the shield the basher holds at {@code target}, offered by every {@link Shield}
 * ({@link Shield#BASH}). The target must be within {@link #REACH}, edge to edge, and not behind a wall, as for a
 * {@link Strike}. At its start it sets off
 * {@code melee-attack} struck with the shield ({@link #blowOf}), which draws the hit and the damage as a strike's,
 * with the {@code shields} skill for the weapon's. It takes {@link #BASH_TIME} divided by that skill's factor
 * ({@link MeleeAttack#skillFactor}).
 */
public final class Bash implements Action<Bash.Params> {

    public static final String NAME = Shield.BASH;

    /** Metres, edge to edge, a shield reaches beyond its holder's radius. */
    public static final double REACH = 0.2;

    /** Seconds a bash takes, before the {@code shields} skill. */
    public static final double BASH_TIME = 1.2;

    /** A bash's damage with a shield of no mass; it grows with the shield's ({@link #MASS_K}). */
    public static final double BASE_DAMAGE = 1.0;

    /** Kilograms of shield at which a bash does {@code 1 + ln 2} (×1.69) the {@link #BASE_DAMAGE} ({@link Soft}). */
    public static final double MASS_K = 4.0;

    /** A bash's accuracy: a shield is clumsier than a weapon. */
    public static final double ACCURACY = 0.9;

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Effect<MeleeAttack.Params> meleeAttack;

    public Bash(Effect<MeleeAttack.Params> meleeAttack) {
        this.meleeAttack = meleeAttack;
    }

    /** The spec of a bash at {@code target}, which needs no collaborators. */
    public static ActionSpec specFor(String target) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(target)));
    }

    public record Params(@JsonProperty(required = true) String target) {
        public Params {
            Check.of("target").text(target);
        }
    }

    /**
     * What a bash with a shield of {@code grams} is struck with: {@code shields} skill, bludgeoning damage
     * {@code BASE_DAMAGE × (1 + soft(kg, MASS_K))}, {@link #ACCURACY}, {@link #REACH} and {@link #BASH_TIME}.
     */
    public static WeaponStats blowOf(double grams) {
        double damage = BASE_DAMAGE * (1 + new Soft(MASS_K).of(grams / GRAMS_PER_KILOGRAM));
        return new WeaponStats(MeleeAttack.SHIELDS, damage, DamageTypes.BLUDGEONING, ACCURACY, REACH, BASH_TIME, 0.0,
                null);
    }

    /** The id of the first shield {@code holder} has equipped, in the order it holds them; empty with none. */
    public static Optional<String> shieldOf(String holder, AreaView areaView) {
        return areaView.itemsIn(holder).stream()
                .filter(id -> areaView.peekItem(id) instanceof Shield shield && shield.equipped())
                .findFirst();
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
    public LogTag logTag(Params params, String self, AreaView areaView) {
        return MessageType.ATTACK.involving(areaView, self, params.target());
    }

    @Override
    public Timing timing() {
        return Timing.START;
    }

    @Override
    public double duration(Params params, Actor self) {
        return seconds(self.entity().affected(self.areaView().time()).skill(MeleeAttack.SHIELDS));
    }

    /** The seconds a bash takes at {@code level} of the {@code shields} skill. */
    static double seconds(double level) {
        return BASH_TIME / MeleeAttack.skillFactor(level);
    }

    @Override
    public void validate(Params params, Actor self) {
        Entity basher = self.entity();
        if (basher.attributes() == null || basher.radius() == null) {
            throw new InvalidAction("actions: " + self.id() + " has no attributes or no radius to bash with");
        }
        if (shieldOf(self.id(), self.areaView()).isEmpty()) {
            throw new InvalidAction("actions: " + self.id() + " holds no shield to bash with");
        }
        if (params.target().equals(self.id())) {
            throw new InvalidAction("target: an entity can't bash itself");
        }
        if (!self.areaView().exists(params.target())) {
            throw new InvalidAction("target: no entity " + params.target() + " in the area");
        }
        Entity target = self.areaView().peek(params.target());
        if (target.radius() == null) {
            throw new InvalidAction("target: " + params.target() + " has no radius; only a circle can be bashed");
        }
        new Reach(basher, target).check(self.areaView(), REACH);
    }

    @Override
    public List<Params> choices(Actor self) {
        return new Targets(self).ids().stream().map(Params::new).toList();
    }

    @Override
    public Optional<Range> range(Params params, Actor self) {
        return Optional.of(new Reach(self.entity(), self.areaView().peek(params.target())).within(REACH));
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        String shield = shieldOf(self.id(), self.areaView()).orElseThrow();
        return List.of(meleeAttack.call(new MeleeAttack.Params(self.id(), params.target(), shield)));
    }

    @Override
    public Description describe(Actor self) {
        Description description = Description.setsOff(meleeAttack.name());
        return self.entity().attributes() == null ? description : shieldOf(self.id(), self.areaView())
                .map(shield -> new Offence(Factors.of(self))
                        .bash((Shield) self.areaView().peekItem(shield), meleeAttack.name()))
                .orElse(description);
    }
}
