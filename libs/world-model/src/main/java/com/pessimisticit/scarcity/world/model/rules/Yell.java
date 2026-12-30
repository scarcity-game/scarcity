package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/**
 * {@code yell}: a loud noise (docs/actions.md, "Hearing"). It takes a moment, {@link #DURATION}, so that nobody can
 * yell for ever while no game time passes.
 */
public final class Yell implements Action<Yell.Params> {

    public static final String NAME = "yell";

    /** Seconds of game time it takes. */
    public static final double DURATION = 0.1;

    /**
     * How loud it is a metre away: over any blow, but an ordinary creature hears it within 18 m, not all over an area
     * (some 52 by 44 m), or every fight with a yell in it would wake them all.
     */
    public static final double LOUDNESS = 255.0;

    private final Effect<Noise.Params> noise;

    public Yell(Effect<Noise.Params> noise) {
        this.noise = noise;
    }

    /** The spec of a yell, which needs no collaborators. */
    public static ActionSpec specFor() {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params()));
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
    public double duration(Params params, Actor self) {
        return DURATION;
    }

    @Override
    public List<EffectCall<?>> onStart(Params params, Actor self) {
        String voice = self.entity() instanceof Species species ? species.voice() : null;
        return List.of(noise.call(
                new Noise.Params(Noise.Kind.YELL, LOUDNESS, self.entity().position(), null, self.id(), voice)));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(noise.name()).lasting(DURATION).with("loudness", Description.Unit.NONE, LOUDNESS);
    }
}
