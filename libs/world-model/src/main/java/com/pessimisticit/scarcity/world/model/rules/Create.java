package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import java.util.List;

/**
 * {@code create}: creates an entity with {@code state} in {@code parent}, makes {@code items} (typed items without
 * ids) its children in order, and starts {@code start} on it if given.
 */
public final class Create implements Effect<Create.Params> {

    public static final Create INSTANCE = new Create();

    private Create() {
    }

    /** {@code start} is null when the new entity starts idle; {@code items} empty (absent) when it holds none. */
    public record Params(
            @JsonProperty(required = true) String parent,
            @JsonProperty(required = true) Entity entity,
            ActionSpec actionSpec,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Item> items) {
        public Params {
            Check.of("parent").text(parent);
            Check.of("state").required(entity);
            items = items == null ? List.of() : List.copyOf(items);
            items.forEach(item -> Check.of("items").required(item));
        }

        /** An entity that holds nothing. */
        public Params(String parent, Entity entity, ActionSpec actionSpec) {
            this(parent, entity, actionSpec, List.of());
        }
    }

    @Override
    public String name() {
        return "create";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        String id = ctx.create(params.parent(), params.entity());
        params.items().forEach(item -> ctx.createItem(id, item));
        if (params.actionSpec() != null) {
            ctx.startAction(id, params.actionSpec());
        }
    }
}
