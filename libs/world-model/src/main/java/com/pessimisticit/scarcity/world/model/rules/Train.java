package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;

/**
 * {@code train}: spends {@code params.points} of the entity's unspent {@code skillPoints} on {@code params.skill},
 * one it has discovered (docs/resources.md, "Skills"). It takes {@link #SECONDS_PER_POINT} for each point: a point
 * is a moment of practice, not free, so training in the middle of a fight costs the turns it takes, yet two points
 * (a level's worth) are over in 2 s. At its end triggers {@code raise-skill}.
 */
public final class Train implements Action<Train.Params> {

    public static final String NAME = "train";

    /** Seconds each point spent takes. */
    public static final double SECONDS_PER_POINT = 1.0;

    private final Effect<RaiseSkill.Params> raiseSkill;

    public Train(Effect<RaiseSkill.Params> raiseSkill) {
        this.raiseSkill = raiseSkill;
    }

    public record Params(@JsonProperty(required = true) String skill, @JsonProperty(required = true) int points) {
        public Params {
            Check.text(skill, "skill");
            if (points < 1) {
                throw new IllegalArgumentException("points: must be >= 1, got " + points);
            }
        }
    }

    /** The spec of a training of {@code points} in {@code skill}, which needs no collaborators: what a controller sends. */
    public static ActionSpec specFor(String skill, int points) {
        return new ActionSpec(NAME, WorldJson.toObject(new Params(skill, points)));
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
        return MessageType.SKILL.involving(areaView, self);
    }

    @Override
    public Timing timing() {
        return Timing.END;
    }

    @Override
    public double duration(Params params, Entity self) {
        return params.points() * SECONDS_PER_POINT;
    }

    @Override
    public void validate(Params params, Actor self) {
        Entity trainee = self.entity();
        if (!trainee.skills().containsKey(params.skill())) {
            throw new InvalidAction("skill: " + params.skill() + " is not discovered, only " + trainee.skills().keySet());
        }
        int unspent = trainee.skillPoints() == null ? 0 : trainee.skillPoints();
        if (params.points() > unspent) {
            throw new InvalidAction("points: " + params.points() + " is more than the " + unspent + " unspent");
        }
    }

    @Override
    public List<EffectCall<?>> onEnd(Params params, Actor self) {
        return List.of(raiseSkill.call(new RaiseSkill.Params(self.id(), params.skill(), params.points())));
    }
}
