package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Tactics;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * What a fighter does on its turn. A mob that carries something it hasn't equipped weighs what to do as the brawler
 * service does ({@link Tactics}) and draws from {@code rng} between what is worth about as much. Any other, and the
 * character, strikes, or walks straight up to its foe: no draw.
 */
record Brawling(RandomGenerator rng) {

    /** The longest step, in metres: the brawler service's. */
    private static final double MOST = 2.0;

    private static final Tactics TACTICS = new Tactics(Set.of(Strike.NAME, Step.INSTANCE.name(), Throw.NAME,
            EquipAction.NAME, DrinkAction.NAME));

    /** The action of {@code id}, whose turn it is in {@code areaView}, against {@code foe}. */
    ActionSpec act(AreaView areaView, String id, String foe) {
        Entity self = areaView.peek(id);
        Entity target = areaView.peek(foe);
        Tactics.Approach approach = new Reach(self, target).inReach(areaView) ? null : approach(self, target);
        boolean spare = areaView.itemsIn(id).stream().anyMatch(item -> !areaView.peekItem(item).equipped());
        if (!spare || !(self instanceof Species)) {
            return approach == null ? Strike.specFor(foe) : Step.INSTANCE.spec(new Step.Params(approach.step()));
        }
        List<Tactics.Move> moves = List.copyOf(TACTICS.moves(new Actor(id, self, areaView), target,
                areaView.factions(), approach).values());
        int drawn = moves.size() == 1 ? 0
                : new Draws(rng).categorical(moves.stream().map(Tactics.Move::worth).toList()).value();
        return moves.get(drawn).actionSpec();
    }

    /** Straight to where the gap is half its reach, with nothing in the way. */
    private static Tactics.Approach approach(Entity self, Entity foe) {
        Position from = self.position();
        double metres = new Reach(self, foe).gap() - new Arms(self).reach() / 2;
        return new Tactics.Approach(from.toward(foe.position(), Math.min(metres, Math.min(MOST, self.stepLimit()))),
                metres);
    }
}
