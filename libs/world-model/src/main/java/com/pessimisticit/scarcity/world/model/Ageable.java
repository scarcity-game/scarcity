package com.pessimisticit.scarcity.world.model;

/**
 * Something that changes as game time passes, a stage at a time (docs/action-types.md, "Ageing"):
 * a stain or a corpse. Each stage is a prototype of the same class; the stages and how long each
 * lasts are the rules' ({@code ageing.json}), and the {@code age} action and {@code next-stage}
 * effect move it on.
 */
public interface Ageable {

    /** The stage it is at: its prototype. */
    String prototype();

    /**
     * The stage it moves on to when the rules say {@code into} comes next: {@code into} itself, or
     * null when it is gone instead (a rotten corpse with no bones).
     */
    default String nextStage(String into) {
        return into;
    }

    /** The same thing at {@code stage}, a prototype of its class: the same id, position and keys. */
    Entity atStage(String stage);
}
