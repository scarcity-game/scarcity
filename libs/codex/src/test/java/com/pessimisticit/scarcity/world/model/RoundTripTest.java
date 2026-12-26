package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** JSON -> record -> JSON gives the input back, compared as JSON trees. */
class RoundTripTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "pillar.json",                  // seed today
        "orbiter.json",                 // seed today: random behaviour, throw at a target id
        "orbiter-mid-orbit-step.json",  // action in progress with seq and a categorical draw
        "orbiter-controlled.json",      // the new shape: service controller, step in progress
        "player.json",                  // user controller, radius, hp
        "pebble-flying.json",           // fly with nested params
        "rat-repeat.json"               // repeat behaviour, effect none
    })
    void entityStateRoundTrips(String file) {
        JsonNode input = Fixtures.state(file);

        Entity state = WorldJson.MODEL.fromJson(input, Entity.class);

        assertThat(WorldJson.MODEL.toTree(state)).isEqualTo(input);
        assertThat(Fixtures.tree(WorldJson.MODEL.toJson(state))).isEqualTo(input);
    }

    @Test
    void typedAccessToTheOrbiterMidAction() {
        Entity entity = WorldJson.MODEL.fromJson(Fixtures.state("orbiter-mid-orbit-step.json"), Entity.class);

        assertThat(entity.entityKind()).isEqualTo(EntityKind.NPC);
        assertThat(entity.position()).isEqualTo(new Position(7.6, 5.5));
        assertThat(entity.speed()).isEqualTo(0.5);
        assertThat(entity.radius()).isNull();
        assertThat(entity.actions()).containsExactly("orbit-step", "wait", "throw");
        assertThat(entity.actionInProgress().timing()).isEqualTo(Timing.END);
        assertThat(entity.actionInProgress().seq()).isEqualTo(8812L);
        assertThat(entity.actionInProgress().duration()).isEqualTo(1.0);
        assertThat(entity.behaviour()).isInstanceOfSatisfying(Behaviour.Random.class,
                random -> assertThat(random.choices()).extracting(Behaviour.Choice::weight).containsExactly(2.0, 1.0));
        assertThat(entity.controller()).isNull();
    }

    @Test
    void controllersAreTyped() {
        Entity orbiter = WorldJson.MODEL.fromJson(Fixtures.state("orbiter-controlled.json"), Entity.class);
        Entity player = WorldJson.MODEL.fromJson(Fixtures.state("player.json"), Entity.class);

        assertThat(orbiter.controller()).isEqualTo(new Controller.Service("orbital"));
        assertThat(orbiter.behaviour()).isNull();
        assertThat(player.controller()).isEqualTo(new Controller.User("5d2a7e1c-0b7e-4c47-9f0e-2b3a8c1d4e5f"));
    }

    @Test
    void areaAndGameRoundTrip() {
        JsonNode areaJson = Fixtures.tree("""
                {"resourceKind":"area","name":"Test room","time":1042.5,"depth":0,
                 "activeEntity":{"entity":"entity:00000000-0000-4000-8000-000000000004",
                       "controller":{"kind":"service","principal":"orbital"},"since":1040.0},
                 "pending":[{"entity":"entity:00000000-0000-4000-8000-00000000000a",
                             "controller":{"kind":"user","sub":"5d2a7e1c-0b7e-4c47-9f0e-2b3a8c1d4e5f"},
                             "since":1041.0}]}""");
        JsonNode game = Fixtures.tree("{\"resourceKind\":\"game\",\"name\":\"Test area\"}");

        Area area = WorldJson.MODEL.fromJson(areaJson, Area.class);

        assertThat(WorldJson.MODEL.toTree(area)).isEqualTo(areaJson);
        assertThat(area.time()).isEqualTo(1042.5);
        assertThat(area.activeEntity()).isEqualTo(new Turn("entity:00000000-0000-4000-8000-000000000004",
                new Controller.Service("orbital"), 1040.0));
        assertThat(area.queue()).hasSize(2).startsWith(area.activeEntity());
        assertThat(area.withTime(1050.0))
                .isEqualTo(new Area("Test room", 1050.0, 0, area.activeEntity(), area.pending()));
        assertThat(area.withQueue(area.queue())).isEqualTo(area);
        // Nobody up: no up key, an empty pending list (written, not dropped).
        Area none = WorldJson.MODEL.fromJson(Fixtures.tree("""
                {"name":"Test room","time":0.0}"""), Area.class);
        assertThat(none.activeEntity()).isNull();
        assertThat(none.queue()).isEmpty();
        assertThat(WorldJson.MODEL.toTree(none).has("activeEntity")).isFalse();
        assertThat(WorldJson.MODEL.toTree(none).path("pending").isArray()).isTrue();
        assertThat(area.withQueue(List.of())).isEqualTo(new Area("Test room", 1042.5));
        // A game with no status is open, and says so when written (#503).
        assertThat(WorldJson.MODEL.toTree(WorldJson.MODEL.fromJson(game, Game.class)))
                .isEqualTo(((ObjectNode) game.deepCopy()).put("status", "open"));
    }

    @Test
    void anAreaStoredWithASizeIsReadWithoutOne() {
        // Areas written before #298 had a width and a height; they're ignored, and not written again.
        Area old = WorldJson.MODEL.fromJson(Fixtures.tree("""
                {"resourceKind":"area","name":"r","width":10.0,"height":8.0,"time":0.0}"""), Area.class);

        assertThat(WorldJson.MODEL.toTree(old).has("width")).isFalse();
        assertThat(WorldJson.MODEL.toTree(old).has("height")).isFalse();
        assertThat(WorldJson.MODEL.toTree(old).path("resourceKind").asString()).isEqualTo("area");
    }

    @Test
    void drawsRoundTrip() {
        for (String json : List.of(
                "{\"dist\":\"gaussian\",\"mean\":0.0,\"sd\":0.2,\"value\":0.031}",
                "{\"dist\":\"gaussian\",\"mean\":2.0,\"sd\":0.5,\"truncate\":{\"min\":0.5,\"max\":4.0},\"value\":2.37}",
                "{\"dist\":\"bernoulli\",\"p\":0.5,\"u\":0.12,\"value\":true}",
                "{\"dist\":\"categorical\",\"weights\":[1.0,1.0],\"u\":0.6180339887,\"value\":1}")) {
            JsonNode tree = Fixtures.tree(json);
            assertThat(WorldJson.MODEL.toTree(WorldJson.MODEL.fromJson(tree, Draw.class))).as(json).isEqualTo(tree);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"fixed", "player", "npc", "mob"})
    void everyEntityKindRoundTrips(String kind) {
        String json = "{\"resourceKind\":\"entity\",\"entityKind\":\"" + kind + "\",\"prototype\":\"x\","
                + "\"name\":\"x\",\"position\":{\"x\":1.0,\"y\":1.0},\"overlap\":false,\"damageable\":false}";

        assertThat(Fixtures.tree(WorldJson.MODEL.toJson(WorldJson.MODEL.fromJson(json, Entity.class))))
                .isEqualTo(Fixtures.tree(json));
    }

    @Test
    void depthDefaultsToZeroAndIsWritten() {
        String flat = "{\"resourceKind\":\"area\",\"name\":\"r\",\"time\":0.0,\"pending\":[]}";
        String deep = "{\"resourceKind\":\"area\",\"name\":\"r\",\"time\":0.0,\"depth\":2,\"pending\":[]}";

        assertThat(WorldJson.MODEL.fromJson(flat, Area.class).depth()).isZero();
        assertThat(Fixtures.tree(WorldJson.MODEL.toJson(WorldJson.MODEL.fromJson(flat, Area.class))))
                .isEqualTo(Fixtures.tree(flat.replace("\"time\":0.0,", "\"time\":0.0,\"depth\":0,")));
        assertThat(Fixtures.tree(WorldJson.MODEL.toJson(WorldJson.MODEL.fromJson(deep, Area.class))))
                .isEqualTo(Fixtures.tree(deep));
    }

    @Test
    void optionalValuesAreAbsentNotNull() {
        Entity entity = new Fixed("rock", "rock").withPosition(new Position(1.0, 1.0));

        assertThat(Fixtures.tree(WorldJson.MODEL.toJson(entity)))
                .isEqualTo(Fixtures.tree("{\"resourceKind\":\"entity\",\"entityKind\":\"fixed\","
                + "\"prototype\":\"rock\",\"name\":\"rock\",\"position\":{\"x\":1.0,\"y\":1.0},"
                + "\"overlap\":false,\"damageable\":false}"));
    }
}
