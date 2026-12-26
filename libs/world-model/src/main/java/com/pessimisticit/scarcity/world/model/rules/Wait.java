package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Timing;

/** {@code wait}: nothing, for {@code params.duration}. */
public final class Wait implements Action<Wait.Params> {

    public static final Wait INSTANCE = new Wait();

    private Wait() {
    }

    public record Params(@JsonProperty(required = true) double duration) {
        public Params {
            Check.of("duration").positive(duration);
        }
    }

    @Override
    public String name() {
        return "wait";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, String self, AreaView areaView) {
        return MessageType.WAIT.tag();
    }

    @Override
    public Timing timing() {
        return Timing.NONE;
    }

    /** Time passes no quicker for the quick. */
    @Override
    public boolean hastened() {
        return false;
    }

    @Override
    public double duration(Params params, Actor self) {
        return params.duration();
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff("wait");
    }
}
