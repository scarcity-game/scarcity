package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import java.util.List;

/**
 * How dangerous each creature {@code self} sees is to a character of its level (docs/actions.md, "Odds"): by the two
 * character levels and what the creature was made as, never by how either is now.
 */
public record Threats(Actor self) {

    /**
     * How a creature's {@link Creature#hardness} changes with the levels: times ((its level + {@code HEAD_START}) /
     * (one's own + {@code HEAD_START})) to the {@code POWER}. Both are fitted to who wins the simulated fights of
     * {@code libs/combat-sim} ({@link Grade}).
     */
    private static final double HEAD_START = 5.0;
    private static final double POWER = 4.0;

    /**
     * How dangerous a creature is, by its hardness for a character of one's level. The bounds are fitted to how many
     * of 100 simulated fights to the death a character with its level's usual gear wins.
     */
    public enum Grade {
        /** It wins 98 or more. */
        @JsonProperty("easy") EASY(1.0 / 3.0),
        /** It wins 80 or more. */
        @JsonProperty("fair") FAIR(2.0 / 3.0),
        /** It wins about half or more. */
        @JsonProperty("hard") HARD(1.0),
        /** It wins fewer. */
        @JsonProperty("deadly") DEADLY(Double.POSITIVE_INFINITY);

        private final double most;

        Grade(double most) {
            this.most = most;
        }

        private static Grade of(double hardness) {
            for (Grade grade : values()) {
                if (hardness <= grade.most) {
                    return grade;
                }
            }
            return DEADLY;
        }
    }

    /** What one creature is to {@code self}. */
    public record Threat(String entity, Grade threat) {
    }

    /**
     * Of each creature in sight that can be hurt, by id.
     *
     * @throws InvalidAction if {@code self} has no attributes, and so no level
     */
    public List<Threat> all() {
        Attributes own = self.entity().attributes();
        if (own == null) {
            throw new InvalidAction("entity: " + self.id() + " has no attributes");
        }
        return new Targets(self).ids().stream()
                .map(id -> new Threat(id, grade(self.areaView().peek(id), own.characterLevel()))).toList();
    }

    /** One without attributes can't strike. */
    private static Grade grade(Entity foe, int level) {
        if (foe.attributes() == null || !(foe instanceof Creature creature)) {
            return Grade.EASY;
        }
        double levels = (foe.attributes().characterLevel() + HEAD_START) / (level + HEAD_START);
        return Grade.of(creature.hardness() * Math.pow(levels, POWER));
    }
}
