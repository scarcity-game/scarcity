package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.random.RandomGenerator;

/** One side of a {@link Duel}: something that is made afresh for every fight, as the game makes it. */
interface Combatant {

    /** What the report calls it. */
    String name();

    /** Its level, as the report shows it beside the name. */
    double level();

    /**
     * One of it, drawn from {@code rng}: its entity with its gear equipped, and that gear with ids from {@code
     * firstItem} on.
     */
    Made make(String id, int firstItem, Controller controller, RandomGenerator rng);

    /** A made combatant: the entity (wielding and wearing what its {@code gear} gives) and its gear. */
    record Made(Entity entity, Gear gear) {

        /** The least reach it may have in a fight ({@link Gear#leastReach}). */
        double leastReach() {
            return gear.leastReach((Creature) entity);
        }

        /** Whether it is a mob with something to throw. */
        boolean throwsThings() {
            return entity instanceof Species && gear.throwable();
        }
    }
}
