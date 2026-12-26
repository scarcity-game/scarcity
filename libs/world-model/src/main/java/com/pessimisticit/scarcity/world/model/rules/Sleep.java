package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;

/**
 * {@code sleep}: its entity is dormant (docs/actions.md, "Dormant mobs"). It never ends by itself
 * ({@link ActionInProgress#FOREVER}), so it takes no turn until an interruption wakes it.
 */
public final class Sleep implements Action<Sleep.Params> {

    public static final String NAME = "sleep";

    public static final Sleep INSTANCE = new Sleep();

    private Sleep() {
    }

    /** It has no params. */
    public record Params() {
    }

    /** The spec of a sleep. */
    public static ActionSpec specFor() {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params()));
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
        return ActionInProgress.FOREVER;
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(NAME);
    }
}
