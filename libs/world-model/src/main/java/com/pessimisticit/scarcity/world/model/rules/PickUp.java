package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;
import java.util.Optional;

/**
 * {@code pick-up}: takes {@code params.item} from a stash whose position is within {@link #REACH} of the entity's.
 * It takes {@link #DURATION}; at its end the {@code take} effect moves the item to the entity.
 */
public final class PickUp extends ItemAction {

    public static final String NAME = "pick-up";

    /** How close the stash's position must be to the entity's, in metres. */
    public static final double REACH = 1.0;

    /** Seconds it takes. */
    public static final double DURATION = 1.0;

    private final Effect<Take.Params> take;

    /** The action on the item {@code item}. */
    public static ActionSpec spec(String item) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(item)));
    }

    public PickUp(Effect<Take.Params> take) {
        super(NAME, DURATION);
        this.take = take;
    }

    @Override
    void check(Item item, String holder, Actor self) {
        Entity stash = self.areaView().peek(holder);
        if (!(stash instanceof Stash)) {
            throw new InvalidAction("item: " + item.name() + " is not on the floor, but held by " + holder);
        }
        double distance = self.entity().position().distanceTo(stash.position());
        if (distance > REACH) {
            throw new InvalidAction("item: " + distance + " away, more than the reach of " + REACH);
        }
    }

    @Override
    public List<Params> choices(Actor self) {
        return self.seen().stream().filter(Stash.class::isInstance)
                .flatMap(stash -> self.areaView().itemsIn(stash.id()).stream()).map(Params::new).toList();
    }

    @Override
    public Optional<Range> range(Params params, Actor self) {
        return self.areaView().holderOf(params.item()).map(self.areaView()::peek)
                .map(stash -> new Range(self.entity().position().distanceTo(stash.position()), REACH));
    }

    @Override
    EffectCall<?> call(String item, Actor self) {
        return take.call(new Take.Params(item, self.id()));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(take.name()).needing("item-on-floor").lasting(DURATION)
                .with("reach", Description.Unit.METRES, REACH);
    }
}
