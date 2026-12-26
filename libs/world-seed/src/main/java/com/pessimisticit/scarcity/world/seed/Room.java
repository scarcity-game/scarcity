package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/**
 * Walls around a room (#296): four {@link #MATERIAL granite} {@code wall} rectangles just
 * outside the open room [0, W) x [0, H), so its open space is unchanged. The room is built by hand, so its
 * material is fixed, not drawn; each wall weighs its area of granite, 3 m tall.
 *
 * @param width  the room's width, W
 * @param height the room's height, H
 */
public record Room(double width, double height) {

    /** Wall thickness in metres. */
    public static final double THICKNESS = 0.5;

    /** What the room's walls are made of. */
    public static final String MATERIAL = "granite";

    /** The four walls of the room with the default thickness. */
    public List<Entity> walls() {
        return walls(THICKNESS);
    }

    /**
     * The four walls of the room, in the order south, north, west, east. South and north span the full width plus
     * both corners and west and east the full height plus both corners, so they overlap at the corners.
     * Together they cover [-t, W+t] x [-t, H+t] minus the room.
     */
    public List<Entity> walls(double thickness) {
        Material granite = Materials.standard().get(MATERIAL);
        return List.of(
                wall(granite, -thickness, -thickness, width + thickness, 0.0),
                wall(granite, -thickness, height, width + thickness, height + thickness),
                wall(granite, -thickness, -thickness, 0.0, height + thickness),
                wall(granite, width, -thickness, width + thickness, height + thickness));
    }

    private static Entity wall(Material material, double x0, double y0, double x1, double y1) {
        return material.wall(List.of(
                new Position(x0, y0), new Position(x1, y0), new Position(x1, y1), new Position(x0, y1)));
    }
}
