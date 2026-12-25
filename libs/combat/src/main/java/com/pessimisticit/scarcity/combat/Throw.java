package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.List;

/**
 * {@code throw}: at its start, a {@code line-attack} from the entity's
 * position at the point {@code params.at}; the duration is the recovery.
 * Aiming is the controller's choice; the scatter is drawn here.
 */
public final class Throw implements Action<Throw.Params> {

    public static final String NAME = "throw";

    private final Effect<LineAttack.Params> lineAttack;

    public Throw(Effect<LineAttack.Params> lineAttack) {
        this.lineAttack = lineAttack;
    }

    public record Params(
            @JsonProperty(required = true) Position at,
            @JsonProperty(required = true) double spread,
            @JsonProperty(required = true) double recovery,
            @JsonProperty(required = true) Projectile projectile) {
        public Params {
            Check.required(at, "at");
            Check.nonNegative(spread, "spread");
            Check.positive(recovery, "recovery");
            Check.required(projectile, "projectile");
        }

        /** The spec of a throw of these params, which needs no collaborators: what a controller sends. */
        public ActionSpec spec() {
            return new ActionSpec(NAME, WorldJson.toObject(this));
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
        return MessageType.ATTACK.involving(areaView, self);
    }

    @Override
    public Timing timing() {
        return Timing.START;
    }

    @Override
    public double duration(Params params, Entity self) {
        return params.recovery();
    }

    @Override
    public void validate(Params params, Actor self) {
        if (self.entity().position().equals(params.at())) {
            throw new InvalidAction("at: must differ from the entity's position " + params.at());
        }
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        return List.of(lineAttack.call(new LineAttack.Params(
                self.id(), self.entity().position(), params.at(), params.spread(), params.projectile())));
    }

    @Override
    public Description describe(Actor self) {
        Breakdown mean = Breakdown.of("one-kilogram", LineAttack.THROWN_DAMAGE);
        Factors factors = Factors.of(self);
        double strength = 1.0;
        if (self.entity().attributes() != null) {
            strength = factors.strength().value();
            mean = mean.with(Breakdown.Operation.MULTIPLY, StatEffects.STRENGTH, factors.strength());
        }
        double throwing = MeleeAttack.skillFactor(self.entity().skill(LineAttack.THROWING));
        return Description.setsOff(lineAttack.name()).with("thrown-damage", Description.Unit.HP,
                factors.withSkill(mean, Breakdown.Operation.MULTIPLY, LineAttack.THROWING)
                        .totalling(LineAttack.thrownDamage(1000.0, strength, throwing)));
    }
}
