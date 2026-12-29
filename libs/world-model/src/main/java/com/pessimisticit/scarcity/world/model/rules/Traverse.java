package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;
import java.util.Optional;

/**
 * {@code traverse}: takes the stairs {@code params.stairs}, within {@link #REACH}
 * of the entity. Stairs up that lead nowhere (depth 0) can't be taken. What the
 * entity carries crosses with it. It takes {@link #DURATION}; at its end the {@code depart}
 * effect removes the entity from the area (docs/actions.md, "Crossing areas").
 */
public final class Traverse implements Action<Traverse.Params> {

    public static final String NAME = "traverse";

    /** How close the entity must be to the stairs, in distance units. */
    public static final double REACH = 1.0;

    /** Time units a crossing takes. */
    public static final double DURATION = 1.0;

    private final Effect<Depart.Params> depart;

    public Traverse(Effect<Depart.Params> depart) {
        this.depart = depart;
    }

    public record Params(@JsonProperty(required = true) String stairs) {
        public Params {
            Check.of("stairs").text(stairs);
        }

        /** The spec of this crossing, which needs no collaborators. */
        public ActionSpec spec() {
            return new ActionSpec(NAME, WorldJson.MODEL.toObject(this));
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
        return MessageType.MOVEMENT.tag();
    }

    @Override
    public Timing timing() {
        return Timing.END;
    }

    @Override
    public double duration(Params params, Actor self) {
        return DURATION;
    }

    @Override
    public void validate(Params params, Actor self) {
        Entity stairs = self.areaView().entities().get(params.stairs());
        if (stairs == null) {
            throw new InvalidAction("stairs: no entity " + params.stairs() + " in this area");
        }
        if (!(stairs instanceof Stairs taken)) {
            throw new InvalidAction("stairs: " + params.stairs() + " is not stairs");
        }
        if (!taken.leadsDown() && taken.to() == null) {
            throw new InvalidAction("stairs: " + params.stairs() + " lead up, and there is no level above");
        }
        double distance = self.entity().position().distanceTo(stairs.position());
        if (distance > REACH) {
            throw new InvalidAction("stairs: " + distance + " away, more than the reach of " + REACH);
        }
    }

    @Override
    public List<Params> choices(Actor self) {
        return self.seen().stream().filter(Stairs.class::isInstance).map(Stairs.class::cast)
                .filter(stairs -> stairs.leadsDown() || stairs.to() != null)
                .map(stairs -> new Params(stairs.id())).toList();
    }

    @Override
    public Optional<Range> range(Params params, Actor self) {
        Entity stairs = self.areaView().peek(params.stairs());
        return Optional.of(new Range(self.entity().position().distanceTo(stairs.position()), REACH));
    }

    @Override
    public List<EffectCall<?>> onEnd(Params params, Actor self) {
        return List.of(depart.call(new Depart.Params(self.id(), params.stairs())));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(depart.name()).needing("stairs-in-reach").lasting(DURATION)
                .with("reach", Description.Unit.METRES, REACH);
    }
}
