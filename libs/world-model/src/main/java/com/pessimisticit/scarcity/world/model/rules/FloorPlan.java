package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.mob.Build;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A crafted floor as drawn (docs/areas.md, "Crafted floors"): the same walls, tiles, creatures and places of things in
 * every game.
 *
 * @param drawing its map, one character to a square of {@code side}, north up: {@code #} rock, which is all round
 *        it, {@code .} floor, {@code <} the stairs up, and one of {@code marks} on the floor
 * @param tiles the tessellation its cells are of ({@code Tessellation}, libs/world-gen): each is what the map says at
 *        its middle
 * @param side the side of a square, and of the mean cell, in metres
 * @param wall the material of its walls
 * @param marks what is at each other character: a mark drawn twice is there twice
 */
public record FloorPlan(String drawing, String tiles, double side, String wall, Floor floor,
        Map<Character, Mark> marks) {

    public static final char ROCK = '#';
    public static final char UP = '<';

    /** What a mark on the map stands for. */
    public sealed interface Mark {
    }

    /**
     * A mob, always as strong and never of a special build.
     *
     * @param mobEnchantment its own; null for none
     */
    public record Mob(String species, double level, MobEnchantment mobEnchantment) implements Mark {

        /** What it is made from. */
        public Variant variant() {
            return new Variant(Mobs.standard().prototype(species).orElseThrow(
                    () -> new IllegalArgumentException("plan: there is no " + species)), level, Build.USUAL,
                    mobEnchantment);
        }
    }

    /** An item that lies there. */
    public record Lying(Treasure treasure) implements Mark {
    }

    /** A piece of scenery, by its prototype: on the nearest wall if it belongs on one. */
    public record Furniture(String scenery) implements Mark {
    }

    /** @throws IllegalArgumentException if the map isn't one, or has other marks than {@code marks} */
    public FloorPlan {
        Check.of("side").positive(side);
        marks = Map.copyOf(marks);
        List<String> rows = drawing.lines().toList();
        int width = rows.getFirst().length();
        if (!rows.stream().allMatch(row -> row.length() == width && row.matches("#.*#"))
                || !(rows.getFirst() + rows.getLast()).matches("#+")) {
            throw new IllegalArgumentException("plan: its rows must be as long, with rock all round");
        }
        if (drawing.chars().filter(each -> each == UP).count() != 1) {
            throw new IllegalArgumentException("plan: needs one stairs up");
        }
        Set<Character> drawn = drawing.replaceAll("[#.<\\n]", "").chars().mapToObj(each -> (char) each)
                .collect(Collectors.toSet());
        if (!drawn.equals(marks.keySet())) {
            throw new IllegalArgumentException("plan: the map has " + drawn + ", the marks " + marks.keySet());
        }
    }

    /** Its rows, from the north. */
    public List<String> rows() {
        return drawing.lines().toList();
    }

    /** What is on it of one {@code kind}, as often as it is there, by rows from the north. */
    public <M extends Mark> List<M> all(Class<M> kind) {
        return drawing.chars().mapToObj(each -> marks.get((char) each)).filter(kind::isInstance).map(kind::cast)
                .toList();
    }

    /** @throws IllegalArgumentException if it names a species, an item, scenery or a material that there isn't */
    void checkNames() {
        Materials.standard().get(wall);
        marks.values().forEach(mark -> {
            switch (mark) {
                case Mob mob -> mob.variant();
                case Lying lying -> lying.treasure().oneOf().forEach(ItemPrototypes.standard()::get);
                case Furniture furniture -> Scenery.of(furniture.scenery());
            }
        });
    }
}
