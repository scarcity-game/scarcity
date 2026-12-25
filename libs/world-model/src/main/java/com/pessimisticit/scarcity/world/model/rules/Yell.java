package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;

/**
 * {@code yell}: a loud noise (docs/actions.md, "Hearing"). It takes a moment, {@link #DURATION}, so that nobody can yell
 * for ever while no game time passes.
 */
public final class Yell implements Action<Yell.Params> {

    public static final String NAME = "yell";

    /** Seconds of game time it takes. */
    public static final double DURATION = 0.1;

    /** How loud it is a metre away: far over any blow. */
    public static final double LOUDNESS = 495.0;

    private final Effect<Noise.Params> noise;

    public Yell(Effect<Noise.Params> noise) {
        this.noise = noise;
    }

    /** The spec of a yell, which needs no collaborators. */
    public static ActionSpec specFor() {
        return new ActionSpec(NAME, WorldJson.toObject(new Params()));
    }

    /** It has no params. */
    public record Params() {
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
        return MessageType.NOISE.tag();
    }

    @Override
    public Timing timing() {
        return Timing.START;
    }

    @Override
    public double duration(Params params, Entity self) {
        return DURATION;
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        return List.of(noise.call(new Noise.Params(Noise.Kind.YELL, LOUDNESS, self.entity().position(), null, self.id())));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(noise.name()).lasting(DURATION).with("loudness", Description.Unit.NONE, LOUDNESS);
    }
}
