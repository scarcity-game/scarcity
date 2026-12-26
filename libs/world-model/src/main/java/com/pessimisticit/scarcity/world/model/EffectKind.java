package com.pessimisticit.scarcity.world.model;

/** A kind of effect that comes in levels, such as dodging: what a potion, a spell or an item of each level gives. */
@FunctionalInterface
public interface EffectKind {

    /** This kind at {@code level}, the "(10)" of dodging (10): how much of it, from 1. */
    EffectTemplate at(int level);
}
