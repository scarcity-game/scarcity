package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import java.util.List;

/**
 * How a fight with each creature {@code self} sees would go, blow for blow, as both are now (docs/actions.md, "Odds").
 * Nothing is drawn and nothing changes.
 */
public record Threats(Actor self) {

    /**
     * How dangerous a creature is, by how many times longer one lasts against it than it does. The bounds are what that
     * comes to in simulated fights to the death ({@code libs/combat-sim}, its character at levels 1 to 20).
     */
    public enum Grade {
        /** From 3 times as long: it wins 98 of 100 fights or more, and each costs it a third of its hp or less. */
        @JsonProperty("easy") EASY(3.0),
        /** From half as long again: it wins 8 of 10 or more, for up to half of its hp. */
        @JsonProperty("fair") FAIR(1.5),
        /** From as long: it wins little more than half of them. */
        @JsonProperty("hard") HARD(1.0),
        /** Less: it is likelier to die than the creature. */
        @JsonProperty("deadly") DEADLY(0.0);

        private final double least;

        Grade(double least) {
            this.least = least;
        }

        static Grade of(double ratio) {
            for (Grade grade : values()) {
                if (ratio >= grade.least) {
                    return grade;
                }
            }
            return DEADLY;
        }
    }

    /**
     * What one creature is to {@code self}.
     *
     * @param lasts the seconds {@code self} lasts on average while it strikes; null for one that can't hurt it
     * @param foeLasts the seconds it lasts on average while {@code self} strikes
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Threat(String entity, Grade threat, Double lasts, double foeLasts) {
    }

    /**
     * Of each creature in sight that can be hurt, by id.
     *
     * @throws InvalidAction if {@code self} has no attributes to strike with, or no hp
     */
    public List<Threat> all() {
        if (self.entity().attributes() == null || !self.entity().damageable()) {
            throw new InvalidAction("entity: " + self.id() + " has no attributes to strike with, or no hp");
        }
        return new Targets(self).ids().stream().map(this::of).toList();
    }

    private Threat of(String foe) {
        double lasts = new Bout(self.areaView(), self.id(), foe, 0.0).secondsToLive();
        double foeLasts = new Bout(self.areaView(), foe, self.id(), 0.0).secondsToLive();
        return new Threat(foe, Grade.of(lasts / foeLasts), Double.isInfinite(lasts) ? null : lasts, foeLasts);
    }
}
