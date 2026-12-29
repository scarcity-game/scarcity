package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.Working;
import java.util.ArrayList;
import java.util.List;

/**
 * A number a player is shown and what it is made of (docs/actions.md, "Sheet"). The {@code value} is the
 * rule's own ({@link #totalling}); the steps show how it comes about, and the last one's result is the value but for
 * rounding.
 *
 * @param steps in order, each going on from the result of the one before; the first is the {@code base}
 */
public record Breakdown(double value, List<Step> steps) {

    /** The label of the 1 a factor starts from. */
    public static final String ONE = "one";

    /** What a step does to the result so far. */
    public enum Operation {
        /** Starts from the value. */
        @JsonProperty("base") BASE,
        @JsonProperty("add") ADD,
        @JsonProperty("subtract") SUBTRACT,
        @JsonProperty("multiply") MULTIPLY,
        @JsonProperty("divide") DIVIDE,
        /** Raises it to the power of the value. */
        @JsonProperty("power") POWER,
        /** The rules' diminishing returns with the value as {@code k}: {@link Soft}. */
        @JsonProperty("soft") SOFT;

        /** What the step with {@code value} makes of the result so far, {@code before}. */
        public double apply(double before, double value) {
            return switch (this) {
                case BASE -> value;
                case ADD -> before + value;
                case SUBTRACT -> before - value;
                case MULTIPLY -> before * value;
                case DIVIDE -> before / value;
                case POWER -> Math.pow(before, value);
                case SOFT -> new Soft(value).of(before);
            };
        }
    }

    /**
     * One step.
     *
     * @param label a stable key for what the value is; the client has the words
     * @param name the skill or the item it comes from, when the label is one of those; absent otherwise
     * @param value what the operation applies
     * @param result the result so far, this step included
     * @param steps what the value is made of in turn; absent when it is a given
     */
    public record Step(
            String label,
            @JsonInclude(JsonInclude.Include.NON_NULL) String name,
            Operation operation,
            double value,
            double result,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Step> steps) {

        /** Whether its value is a 1 to which every further step adds. */
        private boolean addsToOne() {
            return steps.size() > 1 && ONE.equals(steps.getFirst().label)
                    && steps.stream().skip(1).allMatch(step -> step.operation == Operation.ADD);
        }

        private Double share() {
            return switch (operation) {
                case MULTIPLY -> value - 1;
                case DIVIDE -> 1 / value - 1;
                case BASE, ADD, SUBTRACT, POWER, SOFT -> null;
            };
        }
    }

    /**
     * What one thing adds to the number, in the number's own unit.
     *
     * @param label a stable key, as a {@link Step}'s
     * @param name likewise
     * @param share what it adds as a share of what it works on, for one that multiplies or divides; absent otherwise
     * @param adds below 0 for one that lessens the number
     * @param steps what the share, or else what it adds, is made of; absent when it is a given
     */
    public record Source(
            String label,
            @JsonInclude(JsonInclude.Include.NON_NULL) String name,
            @JsonInclude(JsonInclude.Include.NON_NULL) Double share,
            double adds,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Step> steps) {
    }

    public Breakdown {
        steps = List.copyOf(steps);
    }

    /**
     * The same number as a sum: what each source adds, in the order of the steps, which come to the value but for
     * rounding. A factor that is itself 1 and what several things add to it is a source for each of those.
     */
    @JsonProperty
    public List<Source> sources() {
        List<Source> sources = new ArrayList<>();
        double before = 0.0;
        for (Step step : steps) {
            if (step.operation == Operation.MULTIPLY && step.addsToOne()) {
                for (Step part : step.steps.subList(1, step.steps.size())) {
                    sources.add(new Source(part.label, part.name, part.value, before * part.value, part.steps));
                }
            } else {
                sources.add(new Source(step.label, step.name, step.share(), step.result - before, step.steps));
            }
            before = step.result;
        }
        return sources;
    }

    /** A breakdown that starts from the given {@code value}. */
    public static Breakdown of(String label, double value) {
        return of(label, null, value);
    }

    public static Breakdown of(String label, String name, double value) {
        return new Breakdown(value, List.of(new Step(label, name, Operation.BASE, value, value, List.of())));
    }

    /** A breakdown that starts from what {@code base} comes to. */
    public static Breakdown of(String label, Breakdown base) {
        return new Breakdown(base.value,
                List.of(new Step(label, null, Operation.BASE, base.value, base.value, base.steps)));
    }

    /** {@code 1 + soft(level, k)}: the factor the stat {@code label} gives at {@code level}. */
    public static Breakdown factor(String label, double level, double k) {
        return of(ONE, 1.0).with(Operation.ADD, label, of(label, level).softened(k));
    }

    /** {@code soft(this, k)}. */
    public Breakdown softened(double k) {
        return with(Operation.SOFT, "diminishing", k);
    }

    public Breakdown with(Operation operation, String label, double value) {
        return with(operation, label, null, new Breakdown(value, List.of()));
    }

    public Breakdown with(Operation operation, String label, Breakdown amount) {
        return with(operation, label, null, amount);
    }

    /** This with one step more, whose value is what {@code amount} comes to. */
    public Breakdown with(Operation operation, String label, String name, Breakdown amount) {
        double result = operation.apply(value, amount.value);
        List<Step> longer = new ArrayList<>(steps);
        longer.add(new Step(label, name, operation, amount.value, result, amount.steps));
        return new Breakdown(result, longer);
    }

    /**
     * This with a step for each effect or enchantment that counts for {@code capacity} of {@code entity} at
     * {@code time}, called by its name; {@code operation} is what the capacity does to this number.
     */
    public Breakdown affected(Operation operation, Entity entity, Capacity capacity, double time) {
        Breakdown affected = this;
        for (Working effect : entity.working(capacity, time)) {
            affected = affected.with(operation, effect.source(), effect.name(),
                    new Breakdown(effect.changes().get(capacity), List.of()));
        }
        return affected;
    }

    /** These steps with the value the rule itself works out, which they come to but for rounding. */
    public Breakdown totalling(double rulesValue) {
        return new Breakdown(rulesValue, steps);
    }
}
