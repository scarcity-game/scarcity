package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a brawler could do about its quarry ({@link Quarry#target}) and how much each is worth, worked out once per turn
 * and shared by the choices ({@link FightChoice}). An attack, or a step toward one, is worth the share of the foe's hp
 * it should take for each second; making ready (equipping, drinking) is worth the best attack times how much better
 * the fight would go ({@link Bout#gain}), and only a gain counts. What is worth far less than the best is left out, so
 * the draw is only between good plans. What is possible is what the rules let it start ({@link Catalogue#options}).
 */
final class Fight {

    /** The share of the best plan's worth that another has to have to be considered. */
    private static final double CLOSE = 0.5;

    private final Quarry quarry;
    private final double maxDistance;
    private final CommonProperties commonProperties;
    private final Catalogue catalogue;
    private Situation situation;
    private Map<String, Plan> lastPlans;

    /**
     * @param maxDistance the longest step, in metres
     * @param commonProperties which choices are switched off: nothing is weighed against what it may not do
     */
    Fight(Quarry quarry, double maxDistance, CommonProperties commonProperties) {
        this.quarry = quarry;
        this.maxDistance = maxDistance;
        this.commonProperties = commonProperties;
        this.catalogue = Combat.standard();
        this.lastPlans = Map.of();
    }

    /** Whether there is somebody to fight. */
    boolean on(Situation turn) {
        return quarry.target(turn).isPresent();
    }

    /** Whether there is somebody to fight that it can neither strike nor step nearer to. */
    boolean cutOff(Situation turn) {
        return quarry.target(turn).filter(foe -> !new Reach(turn.entity(), foe).inReach(turn.areaView())
                && quarry.step(turn, maxDistance).isEmpty()).isPresent();
    }

    /** The plans worth considering, by action name; none with nobody to fight, or nothing to do about them. */
    synchronized Map<String, Plan> plans(Situation turn) {
        if (turn != situation) {
            lastPlans = quarry.target(turn).map(foe -> close(weighed(turn, foe))).orElse(Map.of());
            situation = turn;
        }
        return lastPlans;
    }

    private static Map<String, Plan> close(Map<String, Plan> plans) {
        double least = CLOSE * best(plans.values()).orElse(0.0);
        return plans.entrySet().stream().filter(entry -> entry.getValue().worth() >= least)
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static Optional<Double> best(Collection<Plan> plans) {
        return plans.stream().map(Plan::worth).max(Double::compare);
    }

    /** The best plan of each action it could take. */
    private Map<String, Plan> weighed(Situation turn, Entity foe) {
        Creature self = (Creature) turn.entity();
        AreaView view = turn.areaView();
        Actor actor = new Actor(self.id(), self, view);
        Set<ActionSpec> possible = catalogue.options(actor).stream()
                .filter(option -> option.refusal() == null && commonProperties.allows(option.actionSpec().type()))
                .map(Option::actionSpec).collect(Collectors.toSet());
        Optional<Position> step = new Reach(self, foe).inReach(view) || !steps(actor) ? Optional.empty()
                : quarry.step(turn, maxDistance);
        Bout now = new Bout(view, self.id(), foe.id(), step.isEmpty() ? 0.0 : metres(turn));
        Pack pack = new Pack(view, self);
        Map<ActionSpec, Double> gains = gains(pack, now, actor);
        gains.keySet().retainAll(possible);

        Map<String, Plan> plans = new HashMap<>();
        step.ifPresent(to -> offer(plans, Step.INSTANCE.spec(new Step.Params(to)), now.strikeWorth()));
        if (possible.contains(Strike.specFor(foe.id()))) {
            offer(plans, Strike.specFor(foe.id()), now.strikeWorth());
        }
        // What it would do better to wield isn't thrown.
        if (clear(turn, foe)) {
            pack.items().stream().filter(item -> item.throwable() && !item.equipped()).map(Item::id)
                    .filter(item -> !gains.containsKey(EquipAction.specFor(item)))
                    .filter(item -> possible.contains(Throw.specFor(item, foe.id())))
                    .forEach(item -> offer(plans, Throw.specFor(item, foe.id()), now.throwWorth(item)));
        }
        double attack = best(plans.values()).orElseGet(now::strikeWorth);
        gains.forEach((readying, gain) -> offer(plans, readying, attack * gain));
        return plans;
    }

    /** How many times better each way of making ready makes the fight, of those that do and that the foe lets end. */
    private Map<ActionSpec, Double> gains(Pack pack, Bout now, Actor actor) {
        Map<ActionSpec, Double> gains = new HashMap<>();
        pack.readyings().forEach(readying -> {
            double seconds = readying.seconds() / actor.quickness();
            double gain = new Bout(readying.after(), now.self(), now.foe(), now.metres()).gain(now, seconds);
            boolean interruptible = catalogue.action(readying.actionSpec().type()).orElseThrow().interruptible();
            if (gain > 1.0 && (!interruptible || now.leaves(seconds))) {
                gains.put(readying.actionSpec(), gain);
            }
        });
        return gains;
    }

    private static void offer(Map<String, Plan> plans, ActionSpec actionSpec, double worth) {
        plans.merge(actionSpec.type(), Plan.of(actionSpec).withWorth(worth),
                (one, other) -> other.worth() > one.worth() ? other : one);
    }

    private boolean steps(Actor actor) {
        String step = Step.INSTANCE.name();
        return commonProperties.allows(step) && actor.availableActions().contains(step);
    }

    /** How far it is along the way to the quarry, which there is. */
    private double metres(Situation turn) {
        Position from = turn.entity().position();
        double metres = 0.0;
        for (Position corner : quarry.route(turn).orElse(List.of())) {
            metres += from.distanceTo(corner);
            from = corner;
        }
        return metres;
    }

    /** Whether the first body on the line to {@code foe} is its, or that of another it is hostile to. */
    private static boolean clear(Situation turn, Entity foe) {
        Entity self = turn.entity();
        AreaView view = turn.areaView();
        String first = new RayCast(view).first(self.position(), self.position().vectorTo(foe.position()), 0.0,
                self.id()).entity();
        return first.equals(foe.id()) || turn.factions().hostile(self, view.peek(first));
    }
}
