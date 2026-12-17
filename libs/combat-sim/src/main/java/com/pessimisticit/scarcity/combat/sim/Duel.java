package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Damage;
import com.pessimisticit.scarcity.combat.MeleeAttack;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.EffectEntry;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * One fight to the death, in one advance of the real engine and catalogue: two entities start in reach of each
 * other, and each strikes the other on its every turn until one dies or {@link #TIME_LIMIT} of game time passes.
 * Nobody moves: this measures the combat math alone.
 */
record Duel(Matchup matchup) {

    /** Game seconds after which a fight is a draw. */
    static final double TIME_LIMIT = 600.0;
    /** The engine's first active entity of two idle ones: the first striker takes this id. */
    private static final String FIRST = "entity:00000000-0000-4000-8000-000000000002";
    private static final String SECOND = "entity:00000000-0000-4000-8000-000000000003";

    private static final Controller CONTROLLER = new Controller.Service("combat-sim");
    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String ONLOOKER = "entity:00000000-0000-4000-8000-000000000004";
    private static final Catalogue CATALOGUE = Combat.standard();
    private static final Decider STRIKING = new Striking();
    private static final String DAMAGE = Damage.INSTANCE.name();

    /** Fights once; the first striker, the entities and every draw come from {@code rng}. */
    Outcome fight(RandomGenerator rng) {
        boolean leftFirst = rng.nextBoolean();
        String leftId = leftFirst ? FIRST : SECOND;
        String rightId = foe(leftId);
        Entity left = matchup.left().entity(leftId, CONTROLLER, rng);
        Entity right = matchup.right().entity(rightId, CONTROLLER, rng);
        double reach = Math.min(Strike.reach(left), Strike.reach(right));
        double apart = left.radius() + right.radius() + reach / 2;
        left = left.withPosition(new Position(0.0, 0.0));
        right = right.withPosition(new Position(apart, 0.0));
        Area area = new Area("arena", 0.0, 0, new Turn(FIRST, CONTROLLER, 0.0), List.of()).withId(AREA);
        AreaSnapshot snapshot = new AreaSnapshot(area.withVersion(1), List.of(left, right, onlooker()),
                kit(leftId, matchup.items()), Map.of());
        AdvanceResult result = Engine.advance(snapshot, Intent.of(FIRST, Strike.specFor(SECOND), CONTROLLER),
                rng, 1, CATALOGUE, STRIKING);
        return outcome(result, leftId);
    }

    private static String foe(String entity) {
        return FIRST.equals(entity) ? SECOND : FIRST;
    }

    /** An idle npc far off: an area with no npc or player in it stands still (docs/actions.md, "Turns"). */
    private static Entity onlooker() {
        return new Npc("onlooker", "onlooker").withPosition(new Position(50.0, 50.0)).withMass(70_000.0)
                .withRadius(0.3).<Entity>withId(ONLOOKER).withVersion(1);
    }

    /** The left fighter's items, every one equipped. */
    private static SortedMap<String, List<Item>> kit(String leftId, List<String> prototypes) {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        if (prototypes.isEmpty()) {
            return held;
        }
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < prototypes.size(); i++) {
            String id = "item:00000000-0000-4000-8000-%012d".formatted(100 + i);
            items.add(ItemPrototypes.get(prototypes.get(i)).withEquipped(true).<Item>withId(id).withVersion(1));
        }
        held.put(leftId, items);
        return held;
    }

    private static Outcome outcome(AdvanceResult result, String leftId) {
        Outcome.Side left = new Outcome.Side();
        Outcome.Side right = new Outcome.Side();
        for (var entry : result.log()) {
            if (entry instanceof EffectEntry effect) {
                count(effect, leftId, left, right);
            }
        }
        return new Outcome(winner(result, leftId), result.area().time(), left, right);
    }

    private static Outcome.Winner winner(AdvanceResult result, String leftId) {
        if (result.destroyed().contains(foe(leftId))) {
            return Outcome.Winner.LEFT;
        }
        return result.destroyed().contains(leftId) ? Outcome.Winner.RIGHT : Outcome.Winner.NONE;
    }

    /**
     * A blow counts for its source; a damage draw for the one who struck, the target's foe. Bleeds, deaths and the
     * corpse's ageing are not combat math.
     */
    private static void count(EffectEntry effect, String leftId, Outcome.Side left, Outcome.Side right) {
        String type = effect.loggedEffect().type();
        if (MeleeAttack.NAME.equals(type) && effect.result().has("hit")) {
            String source = effect.loggedEffect().params().get("source").asString();
            (leftId.equals(source) ? left : right).blow(effect.result().get("hit").asBoolean());
        } else if (DAMAGE.equals(type) && !effect.draws().isEmpty()
                && effect.draws().getFirst().draw() instanceof Draw.Gaussian drawn) {
            String target = effect.loggedEffect().params().get("target").asString();
            (leftId.equals(target) ? right : left).damage(drawn.value());
        }
    }

    /** Both fighters strike each other on every turn, until the foe is gone or time is up. */
    private static final class Striking implements Decider {

        @Override
        public boolean decides(Controller controller) {
            return CONTROLLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            String foe = foe(turn.entity());
            if (!areaView.exists(foe) || areaView.area().time() >= TIME_LIMIT) {
                return Optional.empty();
            }
            return Optional.of(new Decision(Strike.specFor(foe), null));
        }
    }
}
