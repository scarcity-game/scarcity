package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.stream.Stream;

/**
 * What a mob remembers (docs/actions.md, "Memory"). world keeps it, apart from the resources clients read, and sends
 * it with each of the mob's turns. Keys it doesn't know are ignored, so an older pod reads what a newer one saved.
 *
 * @param lastSeen the creatures it is hostile to, where it last perceived each; latest first, at most {@link #MAX_SEEN}
 * @param heard the noises it heard, latest first, at most {@link #MAX_HEARD}; none reads as empty, as in a memory
 *     stored before mobs could hear
 * @param unseenAttack the latest attack by one it didn't perceive; null for none
 * @param mind what its intelligence keeps in mind for it; null for nothing
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Memory(@JsonProperty(required = true) List<LastSeen> lastSeen,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Heard> heard,
        @JsonInclude(JsonInclude.Include.NON_NULL) UnseenAttack unseenAttack,
        @JsonInclude(JsonInclude.Include.NON_NULL) Mind mind) {

    /** The most creatures it remembers; it forgets the ones seen longest ago. */
    public static final int MAX_SEEN = 16;

    /** The most noises it remembers; it forgets the ones heard longest ago. */
    public static final int MAX_HEARD = 8;

    /** How long, in seconds of game time, it remembers a noise or an unseen attack. */
    public static final double MAX_HEARD_AGE = 60.0;

    /** Nothing remembered. */
    public static final Memory NONE = new Memory(List.of(), null);

    public Memory {
        lastSeen = List.copyOf(Check.of("lastSeen").required(lastSeen));
        heard = heard == null ? List.of() : List.copyOf(heard);
    }

    /** With nothing heard, and not attacked. */
    public Memory(List<LastSeen> lastSeen, Mind mind) {
        this(lastSeen, List.of(), null, mind);
    }

    /** The same, having heard {@code noise}, the latest. */
    public Memory hearing(Heard noise) {
        return new Memory(lastSeen,
                Stream.concat(Stream.of(noise), heardBy(noise.time()).stream()).limit(MAX_HEARD).toList(),
                unseenAttackBy(noise.time()), mind);
    }

    /** The same, attacked by one it didn't perceive: {@code attack}, the latest. */
    public Memory attacked(UnseenAttack attack) {
        return new Memory(lastSeen, heardBy(attack.time()), attack, mind);
    }

    /** The noises it still remembers at game time {@code time}. */
    public List<Heard> heardBy(double time) {
        return heard.stream().filter(noise -> time - noise.time() <= MAX_HEARD_AGE).toList();
    }

    /** The unseen attack it still remembers at game time {@code time}; null for none. */
    public UnseenAttack unseenAttackBy(double time) {
        return unseenAttack != null && time - unseenAttack.time() <= MAX_HEARD_AGE ? unseenAttack : null;
    }

    /** The same, with {@code newMind} in mind; null: nothing. */
    public Memory withMind(Mind newMind) {
        return new Memory(lastSeen, heard, unseenAttack, newMind);
    }
}
