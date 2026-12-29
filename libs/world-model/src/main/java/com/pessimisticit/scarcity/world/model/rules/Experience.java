package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code experience}: what the death of {@code dead} (a creature of exact {@code level}, fraction and all, on side
 * {@code side}) gives the living. {@code die} triggers it, after the dead is gone, with what it needs of it. The
 * amount is its {@link Progression#worth worth}, of its level, challenge and speed; it is split among every entity in
 * the area with attributes (a player or a mob, anywhere, not only those that fought) that is hostile to the dead one
 * ({@link Factions#hostile}, under the area's game's relations, {@link AreaView#factions()}), in
 * proportion to {@link Progression#weight weight}, the exact level to the {@link Progression#SPLIT_POWER}. Each
 * share raises {@code level} by {@link Progression#advance}, carried over every whole level it crosses, and triggers
 * a {@code level-up} for each. The result lists each recipient's weight, share and level before and after. No draws.
 */
public final class Experience implements Effect<Experience.Params> {

    public static final Experience INSTANCE = new Experience(LevelUp.INSTANCE);

    private final Effect<LevelUp.Params> levelUp;

    public Experience(Effect<LevelUp.Params> levelUp) {
        this.levelUp = levelUp;
    }

    /**
     * {@code side} is the dead one's {@link Entity#side}, null for none; {@code level} its exact level, > 0;
     * {@code challenge} its {@link Species#challenge}, {@link Progression#EQUAL} for one of no species, as a character
     * is; {@code speed} its own, in m/s, 0 when it has none.
     */
    public record Params(@JsonProperty(required = true) String dead, String side,
            @JsonProperty(required = true) double level, @JsonProperty(required = true) double challenge,
            @JsonProperty(required = true) double speed) {
        public Params {
            Check.of("dead").text(dead);
            Check.of("level").positive(level);
            Check.of("challenge").positive(challenge);
            Check.of("speed").nonNegative(speed);
        }

        static Params of(String dead, Creature creature) {
            double challenge = creature instanceof Species species ? species.challenge() : Progression.EQUAL;
            return new Params(dead, creature.side(), creature.attributes().level(), challenge * creature.worth(),
                    creature.speed() == null ? 0.0 : creature.speed());
        }
    }

    /** One entity's part: its weight, its share of {@code worth}, and its level before and after. */
    public record Recipient(String entity, double weight, double share, double levelBefore, double levelAfter) {
    }

    /** {@code totalWeight} is the sum of the recipients' weights; {@code recipients} is empty when no one gains. */
    public record Result(String dead, double worth, double totalWeight, List<Recipient> recipients) {
    }

    @Override
    public String name() {
        return "experience";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.EXPERIENCE.involving(areaView, recipients(params, areaView).keySet().toArray(String[]::new));
    }

    /** The living entities that gain, by id. */
    private static Map<String, Entity> recipients(Params params, AreaView areaView) {
        Map<String, Entity> gaining = new LinkedHashMap<>();
        areaView.entities().forEach((id, entity) -> {
            if (!id.equals(params.dead()) && living(entity)
                    && areaView.factions().hostile(entity, params.dead(), params.side())) {
                gaining.put(id, entity);
            }
        });
        return gaining;
    }

    private static boolean living(Entity entity) {
        return entity.attributes() != null && (entity.hp() == null || entity.hp() > 0);
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Map<String, Entity> receiving = recipients(params, ctx);
        double worth = new Progression(params.level()).worth(params.challenge(), params.speed());
        double total = receiving.values().stream().mapToDouble(entity -> new Progression(entity.attributes().level())
                .weight()).sum();
        List<Recipient> parts = new ArrayList<>();
        receiving.forEach((id, entity) -> {
            Attributes attributes = entity.attributes();
            double weight = new Progression(attributes.level()).weight();
            double share = worth * weight / total;
            parts.add(new Recipient(id, weight, share, attributes.level(), gain(id, share, levelUp, ctx)));
        });
        ctx.result(new Result(params.dead(), worth, total, parts));
    }

    /**
     * {@code id}, which has attributes, gains {@code share} experience ({@link Progression#advance}), and one
     * {@code level-up} for each whole level it crosses; its level then.
     */
    static double gain(String id, double share, Effect<LevelUp.Params> levelUp, EffectContext ctx) {
        Attributes before = ctx.peek(id).attributes();
        double after = new Progression(before.level()).advance(share);
        ctx.update(id, current -> current.withAttributes(current.attributes().withLevel(after)));
        for (int reached = before.characterLevel() + 1; reached <= new Progression(after).characterLevel(); reached++) {
            ctx.trigger(levelUp.call(new LevelUp.Params(id, reached)));
        }
        return after;
    }
}
