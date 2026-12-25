package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.combat.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;

/**
 * What a creature's numbers are and do (docs/actions.md, "Sheet"), worked out by the rules that use them. Nothing is
 * drawn, changed or rounded.
 *
 * @param time the area's game time, which everything here is as of
 * @param health absent for one with no max hp
 * @param level absent for one with no attributes
 * @param stats what each of its stats does
 * @param offence each weapon in use
 */
public record CreatureSheet(double time, @JsonInclude(JsonInclude.Include.NON_NULL) Health health,
        @JsonInclude(JsonInclude.Include.NON_NULL) Level level, List<StatEffects.Stat> stats,
        List<Offence.Attack> offence, Defence defence) {

    /**
     * @param level the character level
     * @param toNext the experience that whole level takes
     * @param left the experience still missing to the next
     */
    public record Level(int level, Breakdown toNext, Breakdown left) {

        private static Level of(Attributes attributes) {
            int whole = attributes.characterLevel();
            Breakdown toNext = Breakdown.of("level", whole)
                    .with(Operation.POWER, "exponent", Progression.TO_NEXT_POWER)
                    .with(Operation.MULTIPLY, "first-level", Progression.TO_NEXT_BASE)
                    .totalling(Progression.toNext(whole));
            Breakdown left = Breakdown.of("next-level", whole + 1.0)
                    .with(Operation.SUBTRACT, "level-now", attributes.level())
                    .with(Operation.MULTIPLY, "to-next", toNext)
                    .totalling(Progression.left(attributes.level()));
            return new Level(whole, toNext, left);
        }
    }

    /** The sheet of the entity {@code id} of the area. */
    public static CreatureSheet of(AreaView areaView, String id) {
        Factors factors = Factors.of(areaView, id);
        Entity entity = factors.entity();
        boolean heals = entity instanceof Creature && entity.hp() != null && entity.maxHp() != null;
        return new CreatureSheet(areaView.area().time(), heals ? Health.of(factors) : null,
                entity.attributes() == null ? null : Level.of(entity.attributes()), new StatEffects(factors).stats(),
                new Offence(factors).attacks(), Defence.of(factors));
    }
}
