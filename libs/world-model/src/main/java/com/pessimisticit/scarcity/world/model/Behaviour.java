package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * How an entity picks its next action by itself (docs/action-types.md,
 * "Behaviours"). The JSON {@code kind} selects the implementation; nothing
 * else looks at it. A new kind is one more record here.
 *
 * <p>Only the shape is checked when a behaviour is read. Whether it can start
 * (weights positive and finite, at least one choice, types listed in the
 * entity's {@code actions}) is decided when it is used: an invalid behaviour
 * starts nothing, it doesn't make the entity unreadable.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({
    @JsonSubTypes.Type(value = Behaviour.Repeat.class, name = "repeat"),
    @JsonSubTypes.Type(value = Behaviour.Random.class, name = "random")
})
public sealed interface Behaviour permits Behaviour.Repeat, Behaviour.Random {

    /**
     * The next action to start; a random pick's draw is not logged. Whether
     * its type is in the entity's {@code actions} and its params are valid
     * is the catalogue's check.
     *
     * @throws InvalidAction if this behaviour can't pick (a random one with
     *     no choices, or a weight that isn't positive and finite)
     */
    ActionSpec next(RandomGenerator rng);

    /**
     * Every action this behaviour may pick. The engine checks them all
     * before {@link #next} draws, so a behaviour with one choice that can't
     * start starts nothing and consumes no draw (docs/action-types.md).
     */
    List<ActionSpec> options();

    /** The same action every time; no draw. */
    record Repeat(@JsonProperty(required = true) ActionSpec actionSpec) implements Behaviour {
        public Repeat {
            Check.of("action").required(actionSpec);
        }

        @Override
        public ActionSpec next(RandomGenerator rng) {
            return actionSpec;
        }

        @Override
        public List<ActionSpec> options() {
            return List.of(actionSpec);
        }
    }

    /** One of {@code choices}, with probability weight / sum of weights. */
    record Random(@JsonProperty(required = true) List<Choice> choices) implements Behaviour {
        public Random {
            choices = List.copyOf(Check.of("choices").required(choices));
        }

        @Override
        public ActionSpec next(RandomGenerator rng) {
            int index;
            try {
                index = new Draws(rng).categorical(choices.stream().map(Choice::weight).toList()).value();
            } catch (IllegalArgumentException e) {
                throw new InvalidAction("random behaviour: " + e.getMessage(), e);
            }
            return choices.get(index).actionSpec();
        }

        @Override
        public List<ActionSpec> options() {
            return choices.stream().map(Choice::actionSpec).toList();
        }
    }

    /** One choice of a {@link Random} behaviour. */
    record Choice(
            @JsonProperty(required = true) double weight,
            @JsonProperty(required = true) ActionSpec actionSpec) {
        public Choice {
            Check.of("action").required(actionSpec);
        }
    }
}
