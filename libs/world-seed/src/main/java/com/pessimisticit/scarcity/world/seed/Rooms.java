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
 */
public final class Rooms {

    /** Wall thickness in metres. */
    public static final double THICKNESS = 0.5;

    /** What the room's walls are made of. */
    public static final String MATERIAL = "granite";

    private Rooms() {
    }

    /** The four walls of a room with the default thickness. */
    public static List<Entity> enclose(double width, double height) {
        return enclose(width, height, THICKNESS);
    }

    /**
     * The four walls of a {@code width} by {@code height} room, in the order south,
     * north, west, east. South and north span the full width plus both corners and
     * west and east the full height plus both corners, so they overlap at the corners.
     * Together they cover [-t, W+t] x [-t, H+t] minus the room.
     */
    public static List<Entity> enclose(double width, double height, double thickness) {
        double thicknessValue = thickness;
        Material granite = Materials.get(MATERIAL);
        return List.of(
                wall(granite, -thicknessValue, -thicknessValue, width + thicknessValue, 0.0),
                wall(granite, -thicknessValue, height, width + thicknessValue, height + thicknessValue),
                wall(granite, -thicknessValue, -thicknessValue, 0.0, height + thicknessValue),
                wall(granite, width, -thicknessValue, width + thicknessValue, height + thicknessValue));
    }

    private static Entity wall(Material material, double x0, double y0, double x1, double y1) {
        return material.wall(List.of(
                new Position(x0, y0), new Position(x1, y0), new Position(x1, y1), new Position(x0, y1)));
    }
}
