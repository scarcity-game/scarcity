package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.Option;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * What a creature that fights with what it carries could do about its foe, and how much each is worth: what the brawler
 * service draws from, and the mobs of a simulated fight. It decides nothing that happens: no rule reads it. An attack,
 * or a step toward one, is worth the share of the foe's hp it should take for each second; making ready (equipping,
 * drinking) is worth the best attack times how much better the fight would go ({@link Bout#gain}), and only a gain
 * counts. What is worth far less than the best is left out, so whoever draws does so between good moves. What is
 * possible is what the rules let it start ({@link Catalogue#options}). No draws.
 */
public final class Tactics {

    /** The share of the best move's worth that another has to have to be considered. */
    private static final double CLOSE = 0.5;

    private final Catalogue catalogue;
    private final Set<String> allowed;

    /** @param allowed the names of the actions it may take: nothing is weighed against another */
    public Tactics(Set<String> allowed) {
        this.catalogue = Combat.standard();
        this.allowed = Set.copyOf(allowed);
    }

    /** An action and what it is worth, above 0. */
    public record Move(ActionSpec actionSpec, double worth) {
    }

    /**
     * The way to where it can strike its foe.
     *
     * @param step where its next step along it ends
     * @param metres how long all of it is
     */
    public record Approach(Position step, double metres) {
    }

    /**
     * The best move of each action worth considering against {@code foe}, by the action's name.
     *
     * @param factions the relations that say who is a friend, whom it doesn't throw past
     * @param approach null when it is in reach, or there is no way
     */
    public SortedMap<String, Move> moves(Actor self, Entity foe, Factions factions, Approach approach) {
        SortedMap<String, Move> moves = weighed(self, foe, factions, steps(self) ? approach : null);
        double least = CLOSE * best(moves.values()).orElse(0.0);
        moves.values().removeIf(move -> move.worth() < least);
        return moves;
    }

    private static Optional<Double> best(Collection<Move> moves) {
        return moves.stream().map(Move::worth).max(Double::compare);
    }

    private SortedMap<String, Move> weighed(Actor self, Entity foe, Factions factions, Approach approach) {
        AreaView view = self.areaView();
        Set<ActionSpec> possible = catalogue.options(self).stream()
                .filter(option -> option.refusal() == null && allowed.contains(option.actionSpec().type()))
                .map(Option::actionSpec).collect(Collectors.toSet());
        Bout now = new Bout(view, self.id(), foe.id(), approach == null ? 0.0 : approach.metres());
        Pack pack = new Pack(view, (Creature) self.entity());
        Map<ActionSpec, Double> gains = gains(pack, now, self);
        gains.keySet().retainAll(possible);

        SortedMap<String, Move> moves = new TreeMap<>();
        if (approach != null) {
            offer(moves, Step.INSTANCE.spec(new Step.Params(approach.step())), now.strikeWorth());
        }
        if (possible.contains(Strike.specFor(foe.id()))) {
            offer(moves, Strike.specFor(foe.id()), now.strikeWorth());
        }
        // What it would do better to wield isn't thrown.
        if (clear(self, foe, factions)) {
            pack.items().stream().filter(item -> item.throwable() && !item.equipped()).map(Item::id)
                    .filter(item -> !gains.containsKey(EquipAction.specFor(item)))
                    .filter(item -> possible.contains(Throw.specFor(item, foe.id())))
                    .forEach(item -> offer(moves, Throw.specFor(item, foe.id()), now.throwWorth(item)));
        }
        double attack = best(moves.values()).orElseGet(now::strikeWorth);
        gains.forEach((readying, gain) -> offer(moves, readying, attack * gain));
        return moves;
    }

    /** How many times better each way of making ready makes the fight, of those that do and that the foe lets end. */
    private Map<ActionSpec, Double> gains(Pack pack, Bout now, Actor self) {
        Map<ActionSpec, Double> gains = new LinkedHashMap<>();
        pack.readyings().forEach(readying -> {
            double seconds = readying.seconds() / self.quickness();
            double gain = new Bout(readying.after(), now.self(), now.foe(), now.metres()).gain(now, seconds);
            boolean interruptible = catalogue.action(readying.actionSpec().type()).orElseThrow().interruptible();
            if (gain > 1.0 && (!interruptible || now.leaves(seconds))) {
                gains.put(readying.actionSpec(), gain);
            }
        });
        return gains;
    }

    private static void offer(Map<String, Move> moves, ActionSpec actionSpec, double worth) {
        moves.merge(actionSpec.type(), new Move(actionSpec, worth),
                (one, other) -> other.worth() > one.worth() ? other : one);
    }

    private boolean steps(Actor self) {
        String step = Step.INSTANCE.name();
        return allowed.contains(step) && self.availableActions().contains(step);
    }

    /** Whether the first body on the line to {@code foe} is its, or that of another it is hostile to. */
    private static boolean clear(Actor self, Entity foe, Factions factions) {
        Position from = self.entity().position();
        String first = new RayCast(self.areaView()).first(from, from.vectorTo(foe.position()), 0.0, self.id()).entity();
        return first.equals(foe.id()) || factions.hostile(self.entity(), self.areaView().peek(first));
    }
}
