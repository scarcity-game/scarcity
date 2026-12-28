package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** A creature's attributes and faction (#450): read, written, and varied around its prototype's. */
class AttributesTest {

    @Test
    void theMouseHasAttributesAndAFactionFromItsPrototype() {
        Entity mouse = Prototypes.standard().get("mouse");
        assertThat(mouse.attributes()).isEqualTo(new Attributes(1.0, 0.5, 4.0, 1.0));
        assertThat(mouse.faction()).isEqualTo("vermin");
        Entity made = new EntityTemplate("mouse").at(new Position(1.0, 2.0));
        assertThat(made.faction()).isEqualTo("vermin");
        assertThat(made.attributes()).isEqualTo(mouse.attributes());
    }

    @Test
    void theGoblinAndTheWildDogReadWithTheirFactionsAndAttributes() {
        Entity goblin = Prototypes.standard().get("goblin");
        Entity dog = Prototypes.standard().get("wild-dog");
        assertThat(goblin.faction()).isEqualTo("goblin");
        assertThat(dog.faction()).isEqualTo("beast");
        assertThat(goblin.attributes()).isEqualTo(new Attributes(2.4, 2.2, 5.0, 3.0));
        assertThat(dog.attributes()).isEqualTo(new Attributes(2.1, 3.0, 8.0, 1.0));
        assertThat(goblin.actions()).containsExactly("step", "wait", "strike", "traverse", "pick-up", "yell", "sleep");
        assertThat(dog.actions()).containsExactly("step", "wait", "strike", "traverse", "pick-up", "yell", "sleep");
        assertThat(dog.speed()).isGreaterThan(goblin.speed());
        assertThat(dog.mass()).isLessThan(goblin.mass());
        assertThat(dog.attributes().level()).isLessThan(goblin.attributes().level());
    }

    @Test
    void anEntityWithoutThemReadsAsBefore() {
        Entity pebble = Prototypes.standard().get("pebble");
        assertThat(pebble.attributes()).isNull();
        assertThat(pebble.faction()).isNull();
        assertThat(WorldJson.MODEL.toTree(pebble).has("level")).isFalse();
        assertThat(WorldJson.MODEL.toTree(pebble).has("faction")).isFalse();
    }

    @Test
    void eachAttributeIsDrawnAroundThePrototypesInOrder() {
        Attributes base = Prototypes.standard().get("mouse").attributes();
        Attributes varied = base.vary(new SplittableRandom(3));

        SplittableRandom rng = new SplittableRandom(3);
        List<Double> expected = List.of(new Draws(rng).vary(1.0, Draws.VARIATION).value(),
                new Draws(rng).vary(0.5, Draws.VARIATION).value(), new Draws(rng).vary(4.0, Draws.VARIATION).value(),
                new Draws(rng).vary(1.0, Draws.VARIATION).value());
        assertThat(varied).isEqualTo(new Attributes(expected.get(0), expected.get(1), expected.get(2),
                expected.get(3)));
        assertThat(varied).isNotEqualTo(base);
    }

    @Test
    void theyAreWrittenFlatAndReadBack() {
        Entity mouse = Prototypes.standard().get("mouse").withAttributes(new Attributes(1.5, 0.6, 3.9, 1.1))
                .withFaction("pets");
        String json = WorldJson.MODEL.toJson(mouse);
        assertThat(WorldJson.MODEL.toTree(mouse).get("strength").asDouble()).isEqualTo(0.6);
        assertThat(WorldJson.MODEL.toTree(mouse).get("faction").asString()).isEqualTo("pets");
        Entity read = WorldJson.MODEL.fromJson(json, Entity.class);
        assertThat(read.attributes()).isEqualTo(new Attributes(1.5, 0.6, 3.9, 1.1));
        assertThat(read.faction()).isEqualTo("pets");
        assertThat(read.withAttributes(null).withFaction(null).attributes()).isNull();
    }

    @Test
    void anEntityHasAllFourOrNoneAndEachIsPositive() {
        String mouse = WorldJson.MODEL.toJson(Prototypes.standard().get("mouse"));
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(mouse.replace("\"dexterity\":4.0,", ""), Entity.class))
                .hasMessageContaining("level, strength, dexterity and intelligence");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(mouse.replace("\"level\":1.0", "\"level\":0.0"),
                Entity.class))
                .hasMessageContaining("level");
        assertThatThrownBy(() -> new Attributes(1.0, -1.0, 1.0, 1.0)).hasMessageContaining("strength");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(mouse.replace("\"vermin\"", "\"\""), Entity.class))
                .hasMessageContaining("faction");
    }
}
