package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * What a wall or a statue is made of (docs/areas.md, "Materials"): its {@code name} (an
 * entity's {@code material}), its {@code density} in grams per cubic metre, the {@code weight}
 * level generation gives it when it draws a level's walls, and the wall {@code patterns}
 * ({@code content/sprites}, {@code patterns}) a game may draw it with, the first the fallback. The
 * catalogue is {@link Materials}; no code compares a material's name. A {@code weight} of 0 marks a
 * material no level draws and no game draws patterns for (bedrock, {@link Materials#BEDROCK}); it
 * keeps its one pattern.
 */
public record Material(
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) double density,
        @JsonProperty(required = true) double weight,
        @JsonProperty(required = true) List<String> patterns) {

    /** The prototype of every wall entity (docs/areas.md, "Walls"). */
    public static final String WALL = "wall";


    /** How tall a wall or a statue stands, floor to ceiling, in metres. */
    public static final double HEIGHT = 3.0;

    public Material {
        if (!Check.of("name").text(name).matches("[a-z][a-z-]*")) {
            throw new IllegalArgumentException("name: not a material name: " + name);
        }
        Check.of("density").positive(density);
        Check.of("weight").nonNegative(weight);
        patterns = List.copyOf(Check.of("patterns").required(patterns));
        if (patterns.isEmpty()) {
            throw new IllegalArgumentException("patterns: a material needs at least one");
        }
        patterns.forEach(pattern -> Check.of("patterns").text(pattern));
    }

    /** Whether level generation may draw this material as a wall: its {@code weight} is above 0. */
    public boolean drawable() {
        return weight > 0;
    }

    /** The mass, in grams, of a column of this material {@link #HEIGHT} tall on {@code footprint} square metres. */
    public double mass(double footprint) {
        return density * Check.of("footprint").positive(footprint) * HEIGHT;
    }

    /**
     * {@code entity} made of this material: its {@code material} is this one's name and its
     * {@code mass} that of a column {@link #HEIGHT} tall on its footprint (its polygon's area, or
     * πr² for its radius).
     */
    public Entity make(Entity entity) {
        double footprint = entity.radius() == null && entity.shape() instanceof Shape.Polygon polygon
                ? polygon.area()
                : Math.PI * Check.of("radius").required(entity.radius()) * entity.radius();
        return entity.withMaterial(name).withMass(mass(footprint));
    }

    private String wallName() {
        return name.replace('-', ' ') + " wall";
    }

    /** A wall of this material with this outline: the {@code wall} prototype, named after it: "rough granite wall". */
    public Entity wall(List<Position> polygon) {
        return make(Prototypes.standard().get(WALL).withPolygon(polygon).withName(wallName()));
    }

    /**
     * The wall of {@code wallCell} in this material: the {@code wall} prototype naming the cell, its
     * shape the cell's polygon, its mass from the cell's area (docs/areas.md, "Walls").
     */
    public Entity wall(Cell wallCell) {
        Entity wall = Prototypes.standard().get(WALL).withName(wallName()).withCell(wallCell);
        return wall.withMaterial(name).withMass(mass(wallCell.area()));
    }
}
