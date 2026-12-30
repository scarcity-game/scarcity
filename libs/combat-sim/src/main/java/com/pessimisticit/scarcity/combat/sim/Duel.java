package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Damage;
import com.pessimisticit.scarcity.combat.LineAttack;
import com.pessimisticit.scarcity.combat.MeleeAttack;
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
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import tools.jackson.databind.JsonNode;

/**
 * One fight to the death, in one advance of the real engine and catalogue: two entities, each with the gear it was
 * made with, fight by {@link Brawling} until one dies or {@link #TIME_LIMIT} of game time passes. They start in reach
 * of each other, and nobody moves: this measures the combat math alone. But a mob with something to throw starts
 * {@link #FAR} from its foe, and both walk up to each other: what it throws meanwhile is what its throwing is worth.
 */
record Duel(Matchup matchup) {

    /** Game seconds after which a fight is a draw. */
    static final double TIME_LIMIT = 600.0;
    /** Metres between the centres at the start for one that throws: as far as world tells a mob of its foe. */
    static final double FAR = 8.0;
    /** The engine's first active entity of two idle ones: the first striker takes this id. */
    private static final String FIRST = "entity:00000000-0000-4000-8000-000000000002";
    private static final String SECOND = "entity:00000000-0000-4000-8000-000000000003";

    private static final Controller CONTROLLER = new Controller.Service("combat-sim");
    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    /** Item ids start here for the left, and here for the right. */
    private static final int FIRST_LEFT_ITEM = 100;
    private static final int FIRST_RIGHT_ITEM = 200;
    private static final String ONLOOKER = "entity:00000000-0000-4000-8000-000000000004";
    private static final Catalogue CATALOGUE = Combat.standard();
    private static final String DAMAGE = Damage.INSTANCE.name();

    /** Fights once; the first striker, the entities and every draw come from {@code rng}. */
    Outcome fight(RandomGenerator rng) {
        boolean leftFirst = rng.nextBoolean();
        String leftId = leftFirst ? FIRST : SECOND;
        String rightId = foe(leftId);
        Combatant.Made left = matchup.left().make(leftId, FIRST_LEFT_ITEM, CONTROLLER, rng);
        Combatant.Made right = matchup.right().make(rightId, FIRST_RIGHT_ITEM, CONTROLLER, rng);
        double reach = Math.min(left.leastReach(), right.leastReach());
        double apart = left.throwsThings() || right.throwsThings() ? FAR
                : left.entity().radius() + right.entity().radius() + reach / 2;
        Entity leftEntity = left.entity().withPosition(new Position(0.0, 0.0));
        Entity rightEntity = right.entity().withPosition(new Position(apart, 0.0));
        Area area = new Area("arena", 0.0, 0, new Turn(FIRST, CONTROLLER, 0.0), List.of()).withId(AREA);
        SortedMap<String, List<Item>> held = new TreeMap<>();
        held(held, leftId, left.gear());
        held(held, rightId, right.gear());
        AreaSnapshot snapshot = new AreaSnapshot(area.withVersion(1), List.of(leftEntity, rightEntity, onlooker()),
                held, Map.of());
        Brawling brawling = new Brawling(rng);
        AdvanceResult result = new Engine(CATALOGUE, new Fighting(brawling)).advance(snapshot,
                Intent.of(FIRST, brawling.act(snapshot.view(), FIRST, SECOND), CONTROLLER), rng, 1);
        return outcome(result, leftId);
    }

    private static void held(SortedMap<String, List<Item>> held, String holder, Gear gear) {
        if (!gear.items().isEmpty()) {
            held.put(holder, gear.items());
        }
    }

    private static String foe(String entity) {
        return FIRST.equals(entity) ? SECOND : FIRST;
    }

    /** An idle npc far off: an area with no npc or player in it stands still (docs/actions.md, "Turns"). */
    private static Entity onlooker() {
        return new Npc("onlooker", "onlooker").withPosition(new Position(50.0, 50.0)).withMass(70_000.0)
                .withRadius(0.3).<Entity>withId(ONLOOKER).withVersion(1);
    }

    private static Outcome outcome(AdvanceResult result, String leftId) {
        Outcome.Side left = new Outcome.Side(lost(result, leftId));
        Outcome.Side right = new Outcome.Side(lost(result, foe(leftId)));
        for (var entry : result.log()) {
            if (entry instanceof EffectEntry effect) {
                count(effect, leftId, left, right);
            }
        }
        return new Outcome(winner(result, leftId), result.area().time(), left, right);
    }

    /** The share of its max hp {@code id} is missing at the end: 1 once dead, 0 when nothing touched it. */
    private static double lost(AdvanceResult result, String id) {
        if (result.destroyed().contains(id)) {
            return 1.0;
        }
        return result.write(id).map(write -> write.entity().asOf(result.area().time()))
                .map(entity -> 1 - entity.hp() / entity.maxHp()).orElse(0.0);
    }

    private static Outcome.Winner winner(AdvanceResult result, String leftId) {
        if (result.destroyed().contains(foe(leftId))) {
            return Outcome.Winner.LEFT;
        }
        return result.destroyed().contains(leftId) ? Outcome.Winner.RIGHT : Outcome.Winner.NONE;
    }

    /**
     * A blow or a throw counts for its source; a damage draw for the one who struck, the target's foe. Bleeds, deaths
     * and the corpse's ageing are not combat math.
     */
    private static void count(EffectEntry effect, String leftId, Outcome.Side left, Outcome.Side right) {
        String type = effect.loggedEffect().type();
        if ((MeleeAttack.NAME.equals(type) || LineAttack.NAME.equals(type)) && effect.result().has("hit")) {
            String source = effect.loggedEffect().params().get("source").asString();
            JsonNode hit = effect.result().get("hit");
            // A blow says whether it hit, a throw whom.
            (leftId.equals(source) ? left : right).blow(hit.isBoolean() ? hit.asBoolean() : !hit.isNull());
        } else if (DAMAGE.equals(type) && !effect.draws().isEmpty()
                && effect.draws().getFirst().draw() instanceof Draw.Gaussian drawn) {
            String target = effect.loggedEffect().params().get("target").asString();
            (leftId.equals(target) ? right : left).damage(drawn.value());
        }
    }

    /** Both fight on every turn, until the foe is gone or time is up. */
    private record Fighting(Brawling brawling) implements Decider {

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
            return Optional.of(new Decision(brawling.act(areaView, turn.entity(), foe), null));
        }
    }
}
