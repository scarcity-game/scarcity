package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Compass;

/**
 * {@code hear}: {@code listener} heard a noise (docs/actions.md, "Hearing"). Its params are all it learns, so they
 * never say where the noise was or who made it. The first one from out of sight discovers {@link Hearing#LISTENING}.
 */
public final class Hear implements Effect<Hear.Params> {

    /**
     * What a listener learns.
     *
     * @param loudness how loud the noise was where the listener is
     * @param direction roughly where it came from; null when it was right here
     * @param seen whether the listener sees what made it
     * @param voice what a mob's yell sounds like; null for a plain one, and any other noise
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Params(
            @JsonProperty(required = true) String listener,
            @JsonProperty(required = true) Noise.Kind kind,
            @JsonProperty(required = true) double loudness,
            Compass direction,
            @JsonProperty(required = true) boolean seen,
            String voice) {

        public Params {
            Check.of("listener").text(listener);
            Check.of("kind").required(kind);
            Check.of("loudness").positive(loudness);
        }

        /** A noise of its kind's own sound. */
        public Params(String listener, Noise.Kind kind, double loudness, Compass direction, boolean seen) {
            this(listener, kind, loudness, direction, seen, null);
        }
    }

    private final Effect<DiscoverSkill.Params> discoverSkill;

    public Hear(Effect<DiscoverSkill.Params> discoverSkill) {
        this.discoverSkill = discoverSkill;
    }

    @Override
    public String name() {
        return "hear";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    /** What is heard and not seen matters more: the entry is all the player has of it. */
    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return params.seen() ? MessageType.NOISE.tag() : MessageType.NOISE.involving(areaView, params.listener());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        ctx.alert(params.listener());
        if (!params.seen() && ctx.exists(params.listener())
                && !ctx.peek(params.listener()).skills().containsKey(Hearing.LISTENING)) {
            ctx.trigger(discoverSkill.call(new DiscoverSkill.Params(params.listener(), Hearing.LISTENING)));
        }
    }
}
