package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.List;

/**
 * {@code strike}: a blow at {@code target}, which must be within the reach of the striker's weapon (the one it
 * wields, else its natural weapon, else a fist: {@link Arms}), edge to edge (centre distance minus both radii).
 * At its start it sets off {@code melee-attack}, which draws the hit and the damage. The duration is the
 * weapon's {@code strikeTime}, and for a wielded item times {@code 1 + soft(item kg / strength, MASS_K)}: a
 * heavy weapon in weak hands is slow. The whole is divided by the blow weapon's skill factor
 * ({@link MeleeAttack#skillFactor}): the practised strike quicker.
 */
public final class Strike implements Action<Strike.Params> {

    public static final String NAME = "strike";

    /** Kilograms of wielded item per point of strength at which the strike takes {@code 1 + ln 2} (×1.69) as long. */
    public static final double MASS_K = 2.0;

    private final Effect<MeleeAttack.Params> meleeAttack;

    public Strike(Effect<MeleeAttack.Params> meleeAttack) {
        this.meleeAttack = meleeAttack;
    }

    /** The spec of a strike at {@code target}, which needs no collaborators. */
    public static ActionSpec specFor(String target) {
        return new ActionSpec(NAME, WorldJson.toObject(new Params(target)));
    }

    public record Params(@JsonProperty(required = true) String target) {
        public Params {
            Check.text(target, "target");
        }
    }

    /** How far {@code striker} reaches, edge to edge: its blow weapon's {@code reach}. */
    public static double reach(Entity striker) {
        return new Arms(striker).weapon().reach();
    }

    /** The gap between two circles' edges: centre distance minus both radii; negative when they overlap. */
    public static double gap(Entity first, Entity second) {
        return first.position().distanceTo(second.position()) - first.radius() - second.radius();
    }

    /** Whether {@code target} is within {@code striker}'s reach, edge to edge, as the start rules measure it. */
    public static boolean inReach(Entity striker, Entity target) {
        return gap(striker, target) <= reach(striker);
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
    public double duration(Params params, Entity self) {
        return seconds(self);
    }

    /** The seconds a strike by {@code self} takes, whatever its target. */
    static double seconds(Entity self) {
        Arms arms = new Arms(self);
        double slowing = arms.wielded() ? 1 + Soft.of(arms.kilograms() / self.attributes().strength(), MASS_K) : 1.0;
        return arms.weapon().strikeTime() * slowing / MeleeAttack.skillFactor(self.skill(arms.weapon().skill()));
    }

    @Override
    public void validate(Params params, Actor self) {
        Entity striker = self.entity();
        if (striker.attributes() == null || striker.radius() == null) {
            throw new InvalidAction("actions: " + self.id() + " has no attributes or no radius to strike with");
        }
        if (params.target().equals(self.id())) {
            throw new InvalidAction("target: an entity can't strike itself");
        }
        if (!self.areaView().exists(params.target())) {
            throw new InvalidAction("target: no entity " + params.target() + " in the area");
        }
        Entity target = self.areaView().peek(params.target());
        if (target.radius() == null) {
            throw new InvalidAction("target: " + params.target() + " has no radius; only a circle can be struck");
        }
        double gap = gap(striker, target);
        if (gap > reach(striker)) {
            throw new InvalidAction("target: " + params.target() + " is " + gap + " m away edge to edge, beyond reach "
                    + reach(striker) + " m");
        }
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        return List.of(meleeAttack.call(new MeleeAttack.Params(self.id(), params.target())));
    }
}
