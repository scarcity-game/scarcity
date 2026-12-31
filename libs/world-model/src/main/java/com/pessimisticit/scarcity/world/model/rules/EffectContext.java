package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import java.util.random.RandomGenerator;

/**
 * What an effect may do (docs/action-types.md, "Effects"). The view
 * ({@link AreaView}) shows every change made so far in the advance. Started
 * actions and triggered effects run right after this effect's log entry,
 * depth first, in call order.
 */
public interface EffectContext extends AreaView {

    /** The game time of the event that set this effect off. */
    @Override
    double time();

    /** The id of the entity whose own action set this effect off, however far down the chain; it may be gone. */
    String source();

    /** The area's random generator. */
    RandomGenerator random();

    /** Draws from {@link #random}. */
    default Draws draws() {
        return new Draws(random());
    }

    /** Replaces an entity's state with {@code change} of it; the entity is written once at the end of the advance. */
    void update(String id, EntityChange change);

    /**
     * Creates an entity in {@code parentId} (the area) and returns its id: the state's own when it has
     * one (an entity that arrives keeps its id), a new one otherwise.
     */
    String create(String parentId, Entity state);

    /**
     * Reports that the entity {@code departure} describes left the area; the caller carries it to
     * another one in the same transaction. The effect destroys the entity itself.
     */
    void depart(Departure departure);

    /** Reports a {@code death}, for the caller. The effect destroys the entity itself. */
    void died(Death death);

    /** Destroys an entity; an action it has in progress is cancelled and never ends. */
    void destroy(String id);

    /**
     * Makes {@code item} a child of {@code parentId}, an entity here; returns its id: its own if it has one (it
     * arrives with its holder), else a new one.
     */
    String createItem(String parentId, Item item);

    /** Replaces the item's state; it will be written. */
    void updateItem(String id, Item state);

    /**
     * Removes the item; a stash left with no items is destroyed with it (docs/items.md, "Items and
     * stashes").
     */
    void destroyItem(String id);

    /**
     * Replaces a cell's state (its kind, neighbours and clearance); it will be written and logged. The
     * cell must exist; walls are the effect's to make or remove (docs/areas.md, "Cells").
     */
    void updateCell(Cell state);

    /** Starts an action on an entity (cause: this effect), under the catalogue's start rules. */
    void startAction(String id, ActionSpec action);

    /**
     * Tells the mob {@code id} of a noise it heard, for its memory (docs/actions.md, "Memory"). That is not acting upon
     * it: nothing is interrupted, written or logged. Only a dormant mob wakes ({@link Entity#dormant}).
     */
    void heard(String id, Heard heard);

    /**
     * Tells the mob {@code id} of an attack by one it didn't perceive, for its memory, as {@link #heard} does a noise.
     */
    void attacked(String id, UnseenAttack unseenAttack);

    /** Something happened that {@code id} notices: a watchful action of its ends ({@link Action#watchful}). */
    void alert(String id);

    /** Triggers another effect (cause: this effect). */
    void trigger(EffectCall<?> call);

    /**
     * Triggers another effect (cause: this effect) as {@code entity}'s own: from it on the chain's {@link #source} is
     * {@code entity}, so nothing in it interrupts its action, and it is the one that kills.
     */
    void triggerAs(String entity, EffectCall<?> call);

    /** Sets the log entry's {@code result}. */
    void result(Record result);

    /**
     * Adds {@code draw} to the log entry's {@code draws} with {@code "for": forWhat}, and returns it. Only
     * a strike's {@code hit}, procs and {@code damage} are logged (AGENTS.md, "Randomness"); other draws use
     * {@link #random()} directly.
     */
    <D extends Draw> D draw(String forWhat, D draw);
}
