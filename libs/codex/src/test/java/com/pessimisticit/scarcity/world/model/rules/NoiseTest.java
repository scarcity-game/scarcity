package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Span;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@code noise}, {@code hear} and who hears what (docs/actions.md, "Hearing"). */
class NoiseTest {

    private static final String LISTENER = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final String MAKER = "entity:00000000-0000-4000-8000-0000000000a2";
    private static final String INNER_WALL = "entity:00000000-0000-4000-8000-0000000000a3";
    private static final Position MIDDLE = new Position(2.0, 4.0);
    private static final Catalogue CATALOGUE = Catalogue.standard();
    private static final Hear HEAR = new Hear(DiscoverSkill.INSTANCE);

    /** A goblin a user plays, with these attributes and no skills. */
    private static Entity listener(Position at) {
        return new EntityTemplate("goblin").at(at).withController(new Controller.User("user-1"))
                .withAttributes(new Attributes(1.0, 3.0, 3.0, 3.0)).withSkills(Map.of());
    }

    private static FakeContext ctx(Map<String, Entity> entities) {
        return new FakeContext(TestArea.ROOM, TestArea.enclosed(entities), new ScriptedRandom());
    }

    private static Noise.Params at(Position from, double loudness) {
        return new Noise.Params(Noise.Kind.FIGHT, loudness, from, null, null);
    }

    private static List<Hear.Params> heard(FakeContext ctx, Noise.Params noise) {
        new Noise(HEAR).run(noise, ctx);
        return ctx.triggered.stream().map(call -> (Hear.Params) call.params()).toList();
    }

    @Test
    void loudnessFallsWithTheSquareOfTheDistanceFromAMetreOn() {
        Noise.Params noise = at(MIDDLE, 36.0);
        assertThat(noise.loudnessAt(new Position(4.0, 4.0))).isEqualTo(9.0);
        assertThat(noise.loudnessAt(new Position(5.0, 4.0))).isEqualTo(4.0);
        assertThat(noise.loudnessAt(new Position(2.5, 4.0))).isEqualTo(36.0);
        assertThat(noise.loudnessAt(MIDDLE)).isEqualTo(36.0);
    }

    @Test
    void aLegIsHeardFromItsNearestPoint() {
        Noise.Params leg = new Noise.Params(Noise.Kind.STEP, 4.0, new Position(0.0, 0.0), new Position(4.0, 0.0), null);
        assertThat(leg.loudnessAt(new Position(2.0, 2.0))).isEqualTo(1.0);
        assertThat(leg.loudnessAt(new Position(6.0, 0.0))).isEqualTo(1.0);
        Noise.Params nowhere = new Noise.Params(Noise.Kind.STEP, 4.0, MIDDLE, MIDDLE, null);
        assertThat(nowhere.loudnessAt(new Position(4.0, 4.0))).isEqualTo(1.0);
    }

    @Test
    void listeningAndIntelligenceLowerTheThreshold() {
        Entity plain = listener(MIDDLE).withAttributes(null);
        assertThat(new Hearing(plain, 0.0).hears(1.0)).isTrue();
        assertThat(new Hearing(plain, 0.0).hears(0.99)).isFalse();
        Entity trained = plain.withSkills(Map.of(Hearing.LISTENING, 9.0));
        assertThat(new Hearing(trained, 0.0).keenness()).isCloseTo(1 + Math.log(2.0), within(1e-12));
        Entity clever = plain.withAttributes(new Attributes(1.0, 3.0, 3.0, 10.0));
        assertThat(new Hearing(clever, 0.0).keenness()).isCloseTo(1 + Math.log(2.0), within(1e-12));
        assertThat(new Hearing(clever.withSkills(Map.of(Hearing.LISTENING, 9.0)), 0.0).keenness())
                .isGreaterThan(new Hearing(clever, 0.0).keenness());
    }

    @Test
    void aStealthyStepIsHeardFromAThirdAsFarAndKeenEarsHearFromThreeTimesAsFar() {
        Entity walker = new Npc("walker", "walker").withPosition(MIDDLE).withMass(70_000.0).withRadius(0.3);
        double loudness = stepLoudness(walker);
        double quiet = stepLoudness(((Creature) walker).withEffect(
                new TimedEffect("stealth", null, Map.of(Capacity.STEP_NOISE, 1.0 / 9), null,
                        Span.of(TestArea.ROOM.time() + 1)), TestArea.ROOM.time()));
        assertThat(quiet).isCloseTo(loudness / 9, within(1e-12));

        Creature far = (Creature) listener(new Position(6.0, 4.0));
        double faintest = 16.0 / new Hearing(far, 0.0).keenness();
        assertThat(heard(ctx(Map.of(LISTENER, far)), at(MIDDLE, 0.9 * faintest))).isEmpty();
        TimedEffect keen = new TimedEffect("keen-ears", null, Map.of(Capacity.HEARING, 9.0), null,
                Span.of(TestArea.ROOM.time() + 1));
        assertThat(heard(ctx(Map.of(LISTENER, far.withEffect(keen, 0.0))), at(MIDDLE, 1.01 * faintest / 9))).hasSize(1);
        TimedEffect over = new TimedEffect("keen-ears", null, Map.of(Capacity.HEARING, 9.0), null,
                Span.of(TestArea.ROOM.time()));
        assertThat(heard(ctx(Map.of(LISTENER, far.withEffect(over, 0.0))), at(MIDDLE, 0.9 * faintest))).isEmpty();
    }

    private static double stepLoudness(Entity walker) {
        return ((Noise.Params) Step.INSTANCE.onStart(new Step.Params(new Position(3.0, 4.0)),
                TestArea.actor(LISTENER, walker, Map.of())).getFirst().params()).loudness();
    }

    @ParameterizedTest
    @CsvSource({"0,1,NORTH", "1,1,NORTH_EAST", "1,0,EAST", "1,-1,SOUTH_EAST", "0,-1,SOUTH", "-1,-1,SOUTH_WEST",
        "-1,0,WEST", "-1,1,NORTH_WEST", "0.41,1,NORTH", "0.42,1,NORTH_EAST", "-0.41,1,NORTH", "-0.42,1,NORTH_WEST",
        "-0.41,-1,SOUTH", "-0.42,-1,SOUTH_WEST"})
    void aDirectionIsTheNearestOfEight(double dx, double dy, Compass compass) {
        assertThat(MIDDLE.compassTo(new Position(MIDDLE.x() + dx, MIDDLE.y() + dy))).isEqualTo(compass);
    }

    @Test
    void aNoiseRightHereHasNoDirection() {
        assertThat(heard(ctx(Map.of(LISTENER, listener(MIDDLE))), at(MIDDLE, 4.0)))
                .containsExactly(new Hear.Params(LISTENER, Noise.Kind.FIGHT, 4.0, null, true));
    }

    @Test
    void onlyUsersCreaturesWithinEarshotButTheMakerGetAHear() {
        Entity user = listener(new Position(6.0, 4.0));
        Map<String, Entity> two = Map.of(LISTENER, user, MAKER, listener(MIDDLE));
        Noise.Params own = new Noise.Params(Noise.Kind.YELL, 100.0, MIDDLE, null, MAKER);
        assertThat(heard(ctx(two), own)).extracting(Hear.Params::listener).containsExactly(LISTENER);
        assertThat(heard(ctx(two), new Noise.Params(Noise.Kind.STEP, 4.0, MIDDLE, null, MAKER))).isEmpty();
        Entity mob = user.withController(new Controller.Service("brawler"));
        assertThat(heard(ctx(Map.of(LISTENER, mob)), at(MIDDLE, 100.0))).isEmpty();
    }

    @Test
    void aMobAServicePlaysIsToldWhatAPlayerWouldLearnAndNothingIsTriggered() {
        Entity mob = listener(new Position(6.0, 4.0)).withController(new Controller.Service("brawler"));
        FakeContext ctx = ctx(Map.of(
                LISTENER, mob, MAKER, mob.withPosition(MIDDLE), TestArea.ORBITER, TestArea.orbiter()));
        assertThat(heard(ctx, new Noise.Params(Noise.Kind.YELL, 100.0, MIDDLE, null, MAKER))).isEmpty();
        assertThat(ctx.heard).as("not the maker, nor an npc")
                .isEqualTo(Map.of(LISTENER, new Heard(Noise.Kind.YELL, 6.25, Compass.WEST, ctx.time())));

        FakeContext faint = ctx(Map.of(LISTENER, mob));
        heard(faint, at(MIDDLE, 4.0));
        assertThat(faint.heard).as("out of earshot").isEmpty();
    }

    @Test
    void whatIsHeardBehindAWallIsNotSeenAndTheEntryDoesNotGiveItAway() {
        Map<String, Entity> entities = new HashMap<>(Map.of(LISTENER, listener(new Position(6.0, 4.0)), MAKER,
                listener(MIDDLE)));
        Noise.Params noise = new Noise.Params(Noise.Kind.FIGHT, 64.0, MIDDLE, null, MAKER);
        assertThat(heard(ctx(entities), noise).getFirst().seen()).isTrue();
        entities.put(INNER_WALL, TestArea.wall(4.0, 0.0, 4.5, 8.0));
        FakeContext walled = ctx(entities);
        Hear.Params heard = heard(walled, noise).getFirst();
        assertThat(heard).isEqualTo(new Hear.Params(LISTENER, Noise.Kind.FIGHT, 4.0, Compass.WEST, false));
        assertThat(WorldJson.MODEL.toObject(heard)).hasToString(
                "{\"listener\":\"" + LISTENER + "\",\"kind\":\"fight\",\"loudness\":4.0,\"direction\":\"west\","
                        + "\"seen\":false}");
    }

    @Test
    void whatIsNotSeenHasTheHigherLevel() {
        FakeContext ctx = ctx(Map.of(LISTENER, listener(MIDDLE)));
        assertThat(HEAR.logTag(new Hear.Params(LISTENER, Noise.Kind.YELL, 2.0, Compass.WEST, false), ctx, null))
                .isEqualTo(new LogTag(MessageType.NOISE, 7));
        assertThat(HEAR.logTag(new Hear.Params(LISTENER, Noise.Kind.YELL, 2.0, Compass.WEST, true), ctx, null))
                .isEqualTo(new LogTag(MessageType.NOISE, 2));
    }

    @Test
    void theFirstNoiseFromOutOfSightDiscoversListening() {
        FakeContext ctx = ctx(Map.of(LISTENER, listener(MIDDLE)));
        HEAR.run(new Hear.Params(LISTENER, Noise.Kind.YELL, 2.0, Compass.WEST, true), ctx);
        assertThat(ctx.triggered).isEmpty();
        Hear.Params unseen = new Hear.Params(LISTENER, Noise.Kind.YELL, 2.0, Compass.WEST, false);
        HEAR.run(unseen, ctx);
        assertThat(ctx.triggered).extracting(call -> (Record) call.params())
                .containsExactly(new DiscoverSkill.Params(LISTENER, Hearing.LISTENING));
        ctx.update(LISTENER, entity -> entity.withSkills(Map.of(Hearing.LISTENING, 0.0)));
        ctx.triggered.clear();
        HEAR.run(unseen, ctx);
        assertThat(ctx.triggered).isEmpty();
    }

    @Test
    void theCatalogueHasBoth() {
        assertThat(CATALOGUE.effectNames()).contains("noise", "hear");
    }
}
