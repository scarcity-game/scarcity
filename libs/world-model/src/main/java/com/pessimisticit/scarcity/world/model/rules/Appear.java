package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Placeholder;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import java.util.List;
import java.util.Map;

/**
 * {@code appear}: replaces {@code placeholder} by the entity it holds, at the
 * placeholder's position and with the entity's own id, carrying the items it left with, their ids kept too. With
 * someone standing there it appears beside them ({@link Placement#beside}). Its trail on the stairs it once left this
 * area by is gone: it is back.
 */
public final class Appear implements Effect<Appear.Params> {

    public static final Appear INSTANCE = new Appear();

    private Appear() {
    }

    public record Params(@JsonProperty(required = true) String placeholder) {
        public Params {
            Check.of("placeholder").text(placeholder);
        }
    }

    /** The {@code effect} result: who arrived, and where. */
    public record Result(String entity, Position at) {
    }

    @Override
    public String name() {
        return "appear";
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
        Placeholder placeholder = (Placeholder) ctx.peek(params.placeholder());
        ctx.destroy(params.placeholder());
        Entity traveller = placeholder.entity();
        Position at = new Placement(ctx).beside(traveller, placeholder.position());
        String id = ctx.create(ctx.areaId(), traveller.withPosition(at));
        placeholder.items().forEach(item -> ctx.createItem(id, item));
        trails(ctx, id).forEach(stairs -> ctx.update(stairs, entity -> ((Stairs) entity).withTaken(null)));
        ctx.result(new Result(id, at));
    }

    /** The ids of the stairs {@code traveller} left its trail on. */
    private static List<String> trails(EffectContext ctx, String traveller) {
        return ctx.entities().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Stairs stairs && stairs.taken() != null
                        && stairs.taken().entity().equals(traveller))
                .map(Map.Entry::getKey).toList();
    }
}
