package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stairs;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * {@code depart}: removes {@code entity} and the items it carries from the area and reports them as a
 * {@link Departure} by {@code stairs}. Stairs that lead nowhere yet are linked here to the ids their level and paired
 * stairs will be made with, and so is every other stairs down here that leads to the same place
 * ({@link Stairs#leadsTo}), so the links are in this advance's log; the caller makes the level and the pairs. A player
 * or npc leaves its trail on the stairs ({@link Stairs#taken}), which mobs may follow ({@link Pursuit}). The result
 * always names the area the entity goes to, and whether it is made for this crossing.
 */
public final class Depart implements Effect<Depart.Params> {

    public static final Depart INSTANCE = new Depart();

    private Depart() {
    }

    public record Params(@JsonProperty(required = true) String entity, @JsonProperty(required = true) String stairs) {
        public Params {
            Check.of("entity").text(entity);
            Check.of("stairs").text(stairs);
        }
    }

    /**
     * The {@code effect} result: where it went.
     *
     * @param made whether the level is made for this crossing (a first visit)
     */
    public record Result(String toStairs, String toArea, boolean made) {
    }

    @Override
    public String name() {
        return "depart";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.MOVEMENT.tag();
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Entity traveller = ctx.peek(params.entity()).withAction(null);
        Stairs stairs = (Stairs) ctx.peek(params.stairs());
        String toStairs = stairs.to();
        String toArea = stairs.toArea();
        boolean made = toStairs == null;
        if (made) {
            toStairs = ResourceKind.ENTITY.newId(ctx.random());
            toArea = ResourceKind.AREA.newId(ctx.random());
            link(params.stairs(), toStairs, toArea, ctx);
            for (String other : unmadeBeside(stairs, params.stairs(), ctx)) {
                link(other, ResourceKind.ENTITY.newId(ctx.random()), toArea, ctx);
            }
        }
        if (traveller.occupies()) {
            Stairs.Taken trail = new Stairs.Taken(params.entity(), traveller.side(), ctx.time());
            ctx.update(params.stairs(), entity -> ((Stairs) entity).withTaken(trail));
        }
        List<Item> items = ctx.itemsIn(params.entity()).stream().map(ctx::peekItem).toList();
        ctx.itemsIn(params.entity()).forEach(ctx::destroyItem);
        ctx.destroy(params.entity());
        ctx.depart(new Departure(traveller, items, params.stairs(), toStairs, toArea, made, ctx.time()));
        ctx.result(new Result(toStairs, toArea, made));
    }

    private static void link(String stairs, String toStairs, String toArea, EffectContext ctx) {
        ctx.update(stairs, entity -> ((Stairs) entity).withTo(toStairs, toArea));
    }

    /** The ids of the other stairs down here that lead where {@code taken} do and have no level yet, in order. */
    private static List<String> unmadeBeside(Stairs taken, String id, EffectContext ctx) {
        return ctx.entities().entrySet().stream()
                .filter(entry -> !entry.getKey().equals(id))
                .filter(entry -> entry.getValue() instanceof Stairs stairs && stairs.unmade()
                        && Objects.equals(stairs.leadsTo(), taken.leadsTo()))
                .map(Map.Entry::getKey).sorted().toList();
    }
}
