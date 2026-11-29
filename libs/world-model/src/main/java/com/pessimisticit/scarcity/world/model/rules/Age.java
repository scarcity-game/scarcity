package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;

/**
 * {@code age}: one stage of something that ages ({@link Ageing}). After {@code params.duration} it
 * triggers {@code next-stage} of itself. Started by effects, never chosen: a duration can't draw, so
 * whatever starts it draws the wait first ({@link #start}).
 */
public final class Age implements Action<Age.Params> {

    public static final String NAME = "age";

    /** The level of ageing's log entries: things changing slowly in the background. */
    public static final int LEVEL = 1;

    private final Effect<NextStage.Params> nextStage;

    public Age(Effect<NextStage.Params> nextStage) {
        this.nextStage = nextStage;
    }

    public record Params(@JsonProperty(required = true) double duration) {
        public Params {
            Check.positive(duration, "duration");
        }
    }

    /** Draws how long {@code entity}'s stage lasts, under {@code ageing}, starts its {@code age}, and returns the wait. */
    public static double start(EffectContext ctx, String entity, Ageing ageing) {
        double wait = ageing.drawWait(ctx);
        ctx.startAction(entity, new ActionSpec(NAME, WorldJson.toObject(new Params(wait))));
        return wait;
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
    public Timing timing() {
        return Timing.END;
    }

    @Override
    public double duration(Params params, Entity self) {
        return params.duration();
    }

    /** Background: an {@link MessageType#EVENT} at level {@link #LEVEL}. */
    @Override
    public LogTag logTag(Params params, String self, AreaView areaView) {
        return new LogTag(MessageType.EVENT, LEVEL);
    }

    @Override
    public List<EffectCall<?>> onEnd(Params params, Actor self) {
        return List.of(nextStage.call(new NextStage.Params(self.id())));
    }
}
