package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.OptionalDouble;

/**
 * {@code rest}: a {@code wait} with an eye open. It ends early when its entity hears something or a mob comes into its
 * sight (docs/actions.md, "Interruption").
 */
public final class Rest implements Action<Rest.Params> {

    public static final Rest INSTANCE = new Rest();

    /** The longest one, in seconds of game time: an advance has to be done while its user waits for it. */
    public static final double MAX_DURATION = 60.0;

    private Rest() {
    }

    /**
     * How long.
     *
     * @param duration the most seconds of game time it takes
     * @param untilWhole whether it ends sooner once the entity has all its hp back; null: no
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Params(@JsonProperty(required = true) double duration, Boolean untilWhole) {
        public Params {
            Check.of("duration").positive(duration);
            if (duration > MAX_DURATION) {
                throw new IllegalArgumentException("duration: at most " + MAX_DURATION + ", got " + duration);
            }
        }
    }

    @Override
    public String name() {
        return "rest";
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
    public boolean watchful() {
        return true;
    }

    @Override
    public void validate(Params params, Actor self) {
        if (Boolean.TRUE.equals(params.untilWhole()) && isWhole(self)) {
            throw new InvalidAction("untilWhole: the entity has no hp to get back");
        }
    }

    @Override
    public double duration(Params params, Actor self) {
        return Boolean.TRUE.equals(params.untilWhole())
                ? Math.min(params.duration(), untilWhole(self).orElse(params.duration())) : params.duration();
    }

    /** Whether {@code self} has no hp to get back, so that a rest until it is whole can't start. */
    public boolean isWhole(Actor self) {
        return untilWhole(self).isEmpty();
    }

    /** The seconds from now until it is whole; empty when it is, or regains nothing. */
    private static OptionalDouble untilWhole(Actor self) {
        Entity now = self.entity().asOf(self.areaView().time());
        return now instanceof Creature creature ? creature.secondsUntilWhole() : OptionalDouble.empty();
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff("rest").with("longest-duration", Description.Unit.SECONDS, MAX_DURATION);
    }
}
