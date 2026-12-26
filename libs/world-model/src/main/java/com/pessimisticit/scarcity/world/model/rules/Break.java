package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;

/**
 * {@code break}: a thrown item that landed at {@code at} may break (docs/items.md, "Items and
 * stashes"). A bernoulli draw with {@code p}: true, it is the {@code debris} item of its mass; false, it stays the
 * {@code item} it was. Either way it {@code settle}s at {@code at}.
 */
public final class Break implements Effect<Break.Params> {

    private final Effect<Settle.Params> settle;

    public Break(Effect<Settle.Params> settle) {
        this.settle = settle;
    }

    /** {@code item} is a typed item without an id. */
    public record Params(
            @JsonProperty(required = true) Position at,
            @JsonProperty(required = true) double p,
            @JsonProperty(required = true) Item item,
            @JsonProperty(required = true) ItemTemplate debris) {
        public Params {
            Check.of("at").required(at);
            Check.of("p").probability(p);
            Check.of("item").required(item);
            Check.of("debris").required(debris);
        }
    }

    @Override
    public String name() {
        return "break";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        boolean broke = Draws.bernoulli(ctx.random(), params.p()).value();
        Item becomes = broke ? params.debris().of(params.item().mass()) : params.item();
        ctx.trigger(settle.call(new Settle.Params(params.at(), becomes)));
    }
}
