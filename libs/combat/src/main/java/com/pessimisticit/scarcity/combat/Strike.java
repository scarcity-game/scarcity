package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WorldJson;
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
 * {@code strike}: a blow at {@code target}, which must be within the reach of the striker's weapon (the one it
 * wields, else its natural weapon, else a fist: {@link Arms}), edge to edge (centre distance minus both radii),
 * with no wall or statue on the line between their centres ({@link Reach}).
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
    private final Effect<Cleave.Params> cleave;

    public Strike(Effect<MeleeAttack.Params> meleeAttack, Effect<Cleave.Params> cleave) {
        this.meleeAttack = meleeAttack;
        this.cleave = cleave;
    }

    /** The spec of a strike at {@code target}, which needs no collaborators. */
    public static ActionSpec specFor(String target) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(target)));
    }

    public record Params(@JsonProperty(required = true) String target) {
        public Params {
            Check.of("target").text(target);
        }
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
        return new Arms(self.entity().affected(self.areaView().time())).seconds();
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
        new Reach(striker, target).check(self.areaView(), new Arms(striker).reach());
    }

    @Override
    public List<Params> choices(Actor self) {
        return new Targets(self).ids().stream().map(Params::new).toList();
    }

    @Override
    public Optional<Range> range(Params params, Actor self) {
        return Optional.of(new Reach(self.entity(), self.areaView().peek(params.target()))
                .within(new Arms(self.entity()).reach()));
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        return List.of(cleaves(self) ? cleave.call(new Cleave.Params(self.id(), params.target()))
                : meleeAttack.call(new MeleeAttack.Params(self.id(), params.target())));
    }

    private static boolean cleaves(Actor self) {
        return self.entity().left(Uses.Use.CLEAVE, self.areaView().time()) > 0.0;
    }

    @Override
    public Description describe(Actor self) {
        String effect = cleaves(self) ? cleave.name() : meleeAttack.name();
        return self.entity().attributes() == null
                ? Description.setsOff(effect)
                : new Offence(Factors.of(self)).strike(effect);
    }
}
