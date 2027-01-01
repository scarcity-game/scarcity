package com.pessimisticit.scarcity.world.gen;

/**
 * No cave drawn in the area had the room asked of it: with a {@link Site}, whose shape may cut the cave in two where
 * the cells are too thin to pass, another area may have it.
 */
public class NoCave extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    NoCave(String message) {
        super(message);
    }
}
