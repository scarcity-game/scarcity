package com.pessimisticit.scarcity.world.seed;

/** Fixed ids of the seeded dive game (#172); part of the contract with clients. */
public final class WorldIds {

    // A depth 0 area with stairs, its mobs ({@code DIVE_MOBS}) and the diver. The diver's id
    // sorts before the mobs': all are idle from time 0 and the queue breaks that tie by id,
    // so the diver is up first.
    public static final String DIVE_GAME = "game:00000000-0000-4000-8000-000000000011";
    public static final String DIVE_AREA = "area:00000000-0000-4000-8000-000000000012";
    public static final String DIVE_STAIRS_UP = "entity:00000000-0000-4000-8000-000000000013";
    public static final String DIVE_STAIRS_DOWN = "entity:00000000-0000-4000-8000-000000000014";
    public static final String DIVER = "entity:00000000-0000-4000-8000-000000000015";

    /** The ids of the dive game's depth 0 walls, in the generator's order (#311); there are a few dozen. */
    public static final IdBlock DIVE_WALLS = new IdBlock(0x100);

    /** The ids of the dive game's depth 0 mobs, in the order they were made (#1507). */
    public static final IdBlock DIVE_MOBS = new IdBlock(0x40);

    private WorldIds() {
    }
}
