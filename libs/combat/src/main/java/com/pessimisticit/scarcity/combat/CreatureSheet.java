package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Hearing;
import java.util.List;

/**
 * What a creature's numbers are and do (docs/actions.md, "Sheet"), worked out by the rules that use them. Nothing is
 * drawn, changed or rounded.
 *
 * @param time the area's game time, which everything here is as of
 * @param health absent for one with no max hp
 * @param level absent for one with no attributes
 * @param stats what each of its stats does
 * @param skills those it has discovered, in the order it found them
 * @param actions what it can do, in the order it lists them, each as the action describes itself
 * @param senses how well it hears and how far it sees
 */
public record CreatureSheet(double time, @JsonInclude(JsonInclude.Include.NON_NULL) Health health,
        @JsonInclude(JsonInclude.Include.NON_NULL) Level level, List<StatEffects.Stat> stats,
        List<SkillSheet> skills, List<ActionSheet> actions, Defence defence, Senses senses) {

    /**
     * @param hearing how much fainter a noise it hears than the faintest one with no skill and no attributes does
     * @param vision the metres it sees; absent for one that doesn't say
     */
    public record Senses(Breakdown hearing, @JsonInclude(JsonInclude.Include.NON_NULL) Breakdown vision) {

        private static Senses of(Factors factors) {
            Entity entity = factors.entity();
            Breakdown hearing = Breakdown.of(Breakdown.ONE, 1.0);
            if (entity.attributes() != null) {
                hearing = hearing.with(Operation.MULTIPLY, StatEffects.INTELLIGENCE, factors.intelligence());
            }
            if (entity.skills().containsKey(Hearing.LISTENING)) {
                hearing = hearing.with(Operation.MULTIPLY, Factors.SKILL, Hearing.LISTENING, factors.listening());
            }
            return new Senses(factors.affected(hearing, Operation.MULTIPLY, Capacity.HEARING)
                    .totalling(new Hearing(factors.own(), factors.time()).keenness()), entity.vision() == null ? null
                    : factors.affected(Breakdown.of("body", entity.vision()), Operation.MULTIPLY, Capacity.VISION)
                            .totalling(factors.own().changed(Capacity.VISION, entity.vision(), factors.time())));
        }
    }

    /**
     * @param level the character level
     * @param toNext the experience that whole level takes; absent at the highest level
     * @param left the experience still missing to the next; absent at the highest level
     */
    public record Level(int level, @JsonInclude(JsonInclude.Include.NON_NULL) Breakdown toNext,
            @JsonInclude(JsonInclude.Include.NON_NULL) Breakdown left) {

        private static Level of(Attributes attributes) {
            int whole = attributes.characterLevel();
            if (new Progression(attributes.level()).highest()) {
                return new Level(whole, null, null);
            }
            Breakdown toNext = Breakdown.of("level-growth", Progression.GROWTH)
                    .with(Operation.POWER, "level", whole)
                    .with(Operation.MULTIPLY, "kills-per-level", Progression.KILLS_PER_LEVEL)
                    .with(Operation.DIVIDE, "youth", new Progression(whole).youth())
                    .totalling(new Progression(whole).toNext());
            Breakdown left = Breakdown.of("next-level", whole + 1.0)
                    .with(Operation.SUBTRACT, "level-now", attributes.level())
                    .with(Operation.MULTIPLY, "to-next", toNext)
                    .totalling(new Progression(attributes.level()).left());
            return new Level(whole, toNext, left);
        }
    }

    /** A skill at {@code level}, and what it multiplies then. */
    public record SkillLevel(double level, double factor) {

        private static SkillLevel of(double level) {
            return new SkillLevel(level, MeleeAttack.skillFactor(level));
        }
    }

    /**
     * A skill it has discovered, without what works on it.
     *
     * @param trained what one point more makes of it, whether or not it has one
     */
    public record SkillSheet(String skill, SkillLevel now, SkillLevel trained) {

        private static List<SkillSheet> of(Entity own) {
            Growth growth = new Growth(own);
            return own.skills().keySet().stream().map(skill -> new SkillSheet(skill, SkillLevel.of(own.skill(skill)),
                    SkillLevel.of(growth.trained(skill, 1)))).toList();
        }
    }

    /** One action it can take. */
    public record ActionSheet(String action, Description description) {
    }

    /** The sheet of the entity {@code id} of the area, whose actions are among {@code catalogue}'s. */
    public static CreatureSheet of(AreaView areaView, String id, Catalogue catalogue) {
        Entity entity = areaView.peek(id).asOf(areaView.time());
        Actor self = new Actor(id, entity, areaView);
        Factors factors = Factors.of(self);
        boolean heals = entity instanceof Creature && entity.hp() != null && entity.maxHp() != null;
        return new CreatureSheet(areaView.time(), heals ? Health.of(factors) : null,
                entity.attributes() == null ? null : Level.of(entity.attributes()), new StatEffects(factors).stats(),
                SkillSheet.of(factors.own()),
                catalogue.actionsOf(self).stream()
                        .map(action -> new ActionSheet(action.name(), description(action, self))).toList(),
                Defence.of(factors), Senses.of(factors));
    }

    /** What {@code action} says of itself, its duration as quick as {@code self} is now. */
    private static Description description(Action<?> action, Actor self) {
        return action.hastened() ? action.describe(self).hastened(self) : action.describe(self);
    }
}
