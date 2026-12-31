package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.List;
import java.util.stream.Collectors;

/**
 * How a kind of mob is played: its {@link Behaviour}s in order. The first that takes a turn says what the mob may do
 * with it, and the {@link com.pessimisticit.scarcity.controller.Chooser} draws from that by {@code controller.weights}.
 */
public final class Intelligence {

    /** Every action a behaviour plans, in the order the draw goes through them. */
    private static final List<String> ACTIONS = List.of(PickUp.NAME, Sleep.NAME, Yell.NAME, Strike.NAME, Throw.NAME,
            EquipAction.NAME, DrinkAction.NAME, Traverse.NAME, Step.INSTANCE.name(), Wait.INSTANCE.name());

    private final Behaviour behaviour;
    /** The turn this thread is planning, and what may be done with it: the choices ask one after the other. */
    private final ThreadLocal<Planned> planned;

    /** Each of {@code behaviours} has a turn only if those before it let it pass. */
    public Intelligence(Behaviour... behaviours) {
        this.behaviour = new InOrder(List.of(behaviours));
        this.planned = new ThreadLocal<>();
    }

    private record Planned(Situation turn, List<Plan> plans) {
    }

    /** What the mob may do with {@code turn}, each with what it has in mind then; worked out once. */
    public List<Plan> options(Situation turn) {
        Planned last = planned.get();
        if (last == null || last.turn() != turn) {
            last = new Planned(turn, behaviour.options(turn).minded());
            planned.set(last);
        }
        return last.plans();
    }

    /** A choice for each action, feasible on the turns it is among the {@link #options}. */
    public List<Choice> choices() {
        return ACTIONS.stream().<Choice>map(name -> new Action(name, this)).toList();
    }

    private record Action(String name, Intelligence intelligence) implements Choice {

        @Override
        public Plan plan(Situation turn) {
            List<Plan> plans = intelligence.options(turn);
            return plans.stream().filter(plan -> plan.actionSpec().type().equals(name)).findFirst()
                    .orElseGet(() -> Plan.none(plans.stream().map(plan -> plan.actionSpec().type()).sorted()
                            .collect(Collectors.joining(" or ", "now it would ", ""))));
        }
    }
}
