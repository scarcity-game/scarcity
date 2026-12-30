package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import java.util.ArrayList;
import java.util.List;

/**
 * What an action is and does when one creature takes it (docs/actions.md, "Sheet"): made by the action itself
 * ({@link Action#describe}), read by a player. Every key is stable, and the client has the words.
 *
 * @param facts its numbers for that creature
 * @param needs what must be so for it to start
 * @param effects what it sets off, by the names of the effects where there is one
 * @param blow the blow it strikes; absent for one that strikes none
 */
public record Description(List<Fact> facts, List<String> needs, List<String> effects,
        @JsonInclude(JsonInclude.Include.NON_NULL) Blow blow) {

    /** What an action that says nothing of itself is described as. */
    static final Description NONE = new Description(List.of(), List.of(), List.of(), null);

    private static final String DURATION = "duration";

    /** What a {@link Fact} is measured in. */
    public enum Unit {
        @JsonProperty("none") NONE,
        @JsonProperty("s") SECONDS,
        @JsonProperty("m") METRES,
        @JsonProperty("m/s") METRES_PER_SECOND,
        @JsonProperty("hp") HP
    }

    /** One number of the action, such as {@code duration}, {@code reach} or {@code loudness} (a metre away). */
    public record Fact(String fact, Unit unit, Breakdown breakdown) {
    }

    /**
     * A blow, before the target's evasion and armour.
     *
     * @param weapon the item it is struck with, by name; absent for a natural weapon
     * @param accuracy what the {@code hit} draw weighs against the target's evasion
     * @param crushing the probability of a crushing hit against an evasion of 1
     * @param procs what else a hit can set off
     */
    public record Blow(@JsonInclude(JsonInclude.Include.NON_NULL) String weapon, String skill, DamageTypes damageTypes,
            Breakdown accuracy, double crushing, List<Proc.Odds> procs, DamageDraw damageDraw) {
    }

    /**
     * The {@code damage} draw of a hit that isn't crushing and sets off no proc, before armour:
     * {@code dist}, truncated to [{@code min}, {@code max}).
     *
     * @param mode the likeliest damage
     * @param left the sd below it
     * @param right the sd above it
     */
    public record DamageDraw(String dist, double mode, double left, double right, Breakdown mean, double min,
            double max) {
    }

    public Description {
        facts = List.copyOf(facts);
        needs = List.copyOf(needs);
        effects = List.copyOf(effects);
    }

    /** An action that sets off {@code effects}. */
    public static Description setsOff(String... effects) {
        return new Description(List.of(), List.of(), List.of(effects), null);
    }

    /** This with one number more. */
    public Description with(String fact, Unit unit, Breakdown breakdown) {
        List<Fact> more = new ArrayList<>(facts);
        more.add(new Fact(fact, unit, breakdown));
        return new Description(more, needs, effects, blow);
    }

    /** This with a number that is the same whoever takes the action. */
    public Description with(String fact, Unit unit, double value) {
        return with(fact, unit, Breakdown.of("always", value));
    }

    /** This, taking {@code seconds} whoever takes it. */
    public Description lasting(double seconds) {
        return with(DURATION, Unit.SECONDS, seconds);
    }

    /** This with its {@code duration}, if it says one, as {@code self} takes it, as quick as it is now. */
    public Description hastened(Actor self) {
        double now = self.areaView().time();
        List<Fact> own = facts.stream().map(fact -> DURATION.equals(fact.fact()) ? new Fact(DURATION, fact.unit(),
                fact.breakdown().affected(Breakdown.Operation.DIVIDE, self.entity(), Capacity.SPEED, now)
                        .totalling(fact.breakdown().value() / self.quickness())) : fact).toList();
        return new Description(own, needs, effects, blow);
    }

    /** This needing all of {@code conditions}. */
    public Description needing(String... conditions) {
        return new Description(facts, List.of(conditions), effects, blow);
    }

    /** This striking {@code struck}. */
    public Description striking(Blow struck) {
        return new Description(facts, needs, effects, struck);
    }
}
