package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** What a mob remembers of whom it saw (docs/actions.md, "Memory"). */
class MemoryTest {

    private static final Position THERE = new Position(4.0, 0.0);
    private static final Position ELSEWHERE = new Position(0.0, 4.0);
    /** Between the origin and {@link #THERE}. */
    private static final Shape.Polygon WALL = new Shape.Polygon(List.of(
            new Position(2.0, -5.0), new Position(2.5, -5.0), new Position(2.5, 5.0), new Position(2.0, 5.0)));

    private static Entity goblin(int number, Position at) {
        return Prototypes.standard().get("goblin").withPosition(at)
                .withId("entity:00000000-0000-4000-8000-0000000001" + String.format("%02d", number));
    }

    /** A mob at the origin that sees 8 m past {@code walls}. */
    private static Sight sight(Shape.Polygon... walls) {
        return new Sight(goblin(99, new Position(0.0, 0.0)), 8.0, List.of(walls));
    }

    private static Memory seen(double time, Entity... entities) {
        return sight().remembered(Memory.NONE, List.of(entities), time);
    }

    @Test
    void oneSeenAgainIsWhereItIsNow() {
        Memory memory = sight().remembered(seen(1.0, goblin(1, THERE)), List.of(goblin(1, ELSEWHERE)), 2.0);
        assertThat(memory.lastSeen()).containsExactly(new LastSeen(goblin(1, THERE).id(), ELSEWHERE, 2.0));
    }

    @Test
    void oneOutOfSightStaysWhereItWasUntilThatPlaceHasBeenSearched() {
        Memory memory = seen(1.0, goblin(1, THERE));
        assertThat(sight().remembered(memory, List.of(), 5.0)).as("seen empty, from 4 m away").isEqualTo(memory);
        Entity beside = goblin(99, new Position(THERE.x() - 1.2, 0.0));
        assertThat(new Sight(beside, 8.0, List.of()).remembered(memory, List.of(), 5.0)).as("it went there")
                .isEqualTo(Memory.NONE);
        assertThat(new Sight(beside, 8.0, List.of(new Shape.Polygon(List.of(new Position(3.2, -5.0),
                new Position(3.4, -5.0), new Position(3.4, 5.0), new Position(3.2, 5.0)))))
                .remembered(memory, List.of(), 5.0))
                .as("a wall is between").isEqualTo(memory);
    }

    @Test
    void theLatestSeenComeFirstAndTheOldestAreForgottenPastTheMost() {
        Memory memory = Memory.NONE;
        for (int i = 0; i < Memory.MAX_SEEN + 4; i++) {
            memory = sight(WALL).remembered(memory, List.of(goblin(i, THERE)), i);
        }
        assertThat(memory.lastSeen()).extracting(LastSeen::time).containsExactlyElementsOf(
                IntStream.range(0, Memory.MAX_SEEN).mapToObj(rank -> (double) (Memory.MAX_SEEN + 3 - rank)).toList());
    }

    @Test
    void itRemembersTheLatestUnseenAttackAsLongAsANoise() {
        Memory memory = Memory.NONE.attacked(new UnseenAttack(Compass.EAST, 1.0))
                .attacked(new UnseenAttack(Compass.WEST, 5.0)).hearing(noise(6.0));
        assertThat(memory.unseenAttack()).isEqualTo(new UnseenAttack(Compass.WEST, 5.0));
        assertThat(sight().remembered(memory, List.of(), 65.0).unseenAttack()).isNotNull();
        assertThat(sight().remembered(memory, List.of(), 65.1).unseenAttack()).isNull();
        String json = WorldJson.MODEL.toJson(memory);
        assertThat(WorldJson.MODEL.fromJson(json, Memory.class)).isEqualTo(memory);
        assertThat(WorldJson.MODEL.toJson(Memory.NONE)).doesNotContain("unseenAttack");
    }

    private static Heard noise(double time) {
        return new Heard(Noise.Kind.FIGHT, 2.0, Compass.WEST, time);
    }

    @Test
    void theLatestNoisesComeFirstAndTheOldestAreForgottenPastTheMost() {
        Memory memory = Memory.NONE;
        for (int i = 0; i < Memory.MAX_HEARD + 3; i++) {
            memory = memory.hearing(noise(i));
        }
        assertThat(memory.heard()).extracting(Heard::time).containsExactlyElementsOf(
                IntStream.range(0, Memory.MAX_HEARD).mapToObj(rank -> (double) (Memory.MAX_HEARD + 2 - rank)).toList());
    }

    @Test
    void anOldNoiseIsForgottenAtTheNextNoiseOrLookRound() {
        Memory memory = seen(1.0, goblin(1, THERE)).hearing(noise(1.0)).hearing(noise(5.0));
        double later = 1.0 + Memory.MAX_HEARD_AGE;
        assertThat(sight().remembered(memory, List.of(), later)).as("just young enough").isEqualTo(memory);
        assertThat(sight().remembered(memory, List.of(), later + 1).heard()).containsExactly(noise(5.0));
        assertThat(memory.hearing(noise(later + 1)).heard()).containsExactly(noise(later + 1), noise(5.0));
    }

    @Test
    void whatANewerPodSavedReadsWithoutTheKeysItAdded() {
        Memory memory = seen(1.5, goblin(1, THERE)).withMind(new Mind(Mind.Mode.HUNT, 1.0, null, null));
        ObjectNode newer = WorldJson.MODEL.toObject(memory);
        newer.putArray("smelt").addObject().put("of", "blood");
        ((ObjectNode) newer.path("lastSeen").path(0)).put("sure", 0.5);
        ((ObjectNode) newer.path("mind")).put("mood", "sulky");
        assertThat(WorldJson.MODEL.fromJson(newer.toString(), Memory.class)).isEqualTo(memory);
    }

    @Test
    void itReadsBackFromItsJson() {
        Memory memory = seen(1.5, goblin(1, THERE)).hearing(noise(2.0))
                .hearing(new Heard(Noise.Kind.YELL, 9.0, null, 3.0));
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(memory), Memory.class)).isEqualTo(memory);
    }

    @Test
    void oneStoredBeforeMobsCouldHearStillReads() {
        assertThat(WorldJson.MODEL.fromJson("{\"lastSeen\":[]}", Memory.class)).isEqualTo(Memory.NONE);
        assertThat(WorldJson.MODEL.toJson(Memory.NONE)).isEqualTo("{\"lastSeen\":[]}");
    }
}
