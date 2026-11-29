package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;

/**
 * {@code break}: a projectile that landed at {@code at} becomes an item (docs/resources.md, "Items and
 * stashes"). A bernoulli draw with {@code p}: true, the {@code debris} item of its {@code mass}; false, one
 * {@code item} of it. Either way the item {@code settle}s at {@code at}.
 */
public final class Break implements Effect<Break.Params> {

    private final Effect<Settle.Params> settle;

    public Break(Effect<Settle.Params> settle) {
        this.settle = settle;
    }

    /** {@code mass} is the projectile's, in g. */
    public record Params(
            @JsonProperty(required = true) Position at,
            @JsonProperty(required = true) double mass,
            @JsonProperty(required = true) double p,
            @JsonProperty(required = true) ItemTemplate item,
            @JsonProperty(required = true) ItemTemplate debris) {
        public Params {
            Check.required(at, "at");
            Check.positive(mass, "mass");
            Check.probability(p, "p");
            Check.required(item, "item");
            Check.required(debris, "debris");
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
        boolean broke = ctx.draw("break", Draws.bernoulli(ctx.random(), params.p())).value();
        ItemTemplate becomes = broke ? params.debris() : params.item();
        ctx.trigger(settle.call(new Settle.Params(params.at(), becomes.of(params.mass()))));
    }
}
