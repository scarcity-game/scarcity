package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * A character that meets one group of mobs after another, each through the real engine, and goes on with the hp, level
 * and potions the last one left it. As in a {@link Duel} nobody moves: a whole group stands round it from the start,
 * and each fights by {@link Brawling} on every turn. The character strikes the first that is left. It drinks
 * a potion that heals once it is down to {@link #DESPERATE} of its hp, and any other before it meets the first group.
 */
final class Siege {

    /** The share of its max hp at which the character drinks, if it can. */
    static final double DESPERATE = 1.0 / 3;

    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    private static final Controller CONTROLLER = new Controller.Service("combat-sim");
    private static final Catalogue CATALOGUE = Combat.standard();
    private static final int HERO_ITEMS = 100;
    private static final int ITEMS_EACH = 100;

    private final RandomGenerator rng;
    private Creature hero;
    private List<Item> carried;
    private double time;

    /** @param potions the prototypes of the potions it carries, in place of any it is made with */
    Siege(Combatant character, List<String> potions, RandomGenerator rng) {
        this.rng = rng;
        Combatant.Made made = character.make(HERO, HERO_ITEMS, CONTROLLER, rng);
        this.hero = (Creature) made.entity().withPosition(new Position(0.0, 0.0));
        List<Item> items = new ArrayList<>(made.gear().items().stream()
                .filter(item -> !(item instanceof Potion)).toList());
        for (String potion : potions) {
            Item flask = ItemPrototypes.standard().get(potion)
                    .withId("item:00000000-0000-4000-8000-%012d".formatted(items.size()));
            items.add(flask.withVersion(1));
        }
        this.carried = List.copyOf(items);
        items.stream().filter(item -> item instanceof Potion && !heals(item)).forEach(item -> drink(item.id()));
    }

    private static boolean heals(Item item) {
        return item instanceof Potion potion && potion.draught() instanceof Draught.Heals;
    }

    /** Drinks the potion {@code item}, alone. */
    private void drink(String item) {
        after(advance(snapshot(List.of(hero), new TreeMap<>(Map.of(HERO, carried)), HERO), HERO,
                DrinkAction.specFor(item)));
    }

    private AreaSnapshot snapshot(List<Entity> entities, TreeMap<String, List<Item>> held, String first) {
        Area area = new Area("siege", time, 0, new Turn(first, CONTROLLER, time), List.of()).withId(AREA);
        return new AreaSnapshot(area.withVersion(1), entities, held, Map.of());
    }

    private AdvanceResult advance(AreaSnapshot snapshot, String first, ActionSpec action) {
        return new Engine(CATALOGUE, new Choosing(new Brawling(rng)))
                .advance(snapshot, Intent.of(first, action, CONTROLLER), rng, 1);
    }

    /** Rests until it is whole, if it is not. */
    void rest() {
        hero = (Creature) hero.asOf(time);
        time += hero.secondsUntilWhole().orElse(0.0);
        hero = (Creature) hero.asOf(time);
    }

    /**
     * Fights {@code group} until one side is dead; how many of the group it killed. It is {@link #alive} if that is
     * all.
     */
    int fight(List<Foe> group) {
        List<Entity> entities = new ArrayList<>(List.of(hero));
        TreeMap<String, List<Item>> held = new TreeMap<>();
        held.put(HERO, carried);
        // Of several idle ones the engine takes the lowest id first: the first striker has it, the hero if no mob is.
        int firstMob = rng.nextInt(group.size() + 1);
        for (int place = 0; place < group.size(); place++) {
            String id = "entity:00000000-0000-4000-8000-%012d".formatted(place == firstMob ? 0 : place + 2);
            Combatant.Made made = group.get(place).make(id, HERO_ITEMS + ITEMS_EACH * (place + 1), CONTROLLER, rng);
            entities.add(((Creature) made.entity()).withBody(null)
                    .withPosition(besideHero(made, place, group.size())));
            if (!made.gear().items().isEmpty()) {
                held.put(id, made.gear().items());
            }
        }
        String first = entities.stream().map(Entity::id).sorted().findFirst().orElseThrow();
        AreaSnapshot snapshot = snapshot(entities, held, first);
        AdvanceResult result = advance(snapshot, first, HERO.equals(first) ? Strike.specFor(entities.get(1).id())
                : new Brawling(rng).act(snapshot.view(), first, HERO));
        after(result);
        return (int) result.destroyed().stream().filter(id -> !HERO.equals(id)).count();
    }

    boolean alive() {
        return hero != null;
    }

    /** Round the hero, near enough for either to strike the other. */
    private Position besideHero(Combatant.Made mob, int place, int places) {
        double apart = hero.radius() + mob.entity().radius()
                + Math.min(new Arms(hero).reach(), mob.leastReach()) / 2;
        double angle = 2 * Math.PI * place / places;
        return new Position(apart * Math.cos(angle), apart * Math.sin(angle));
    }

    /** Takes over what the fight left of the hero and its items. */
    private void after(AdvanceResult result) {
        time = result.area().time();
        List<Item> left = new ArrayList<>(carried);
        for (Write write : result.writes()) {
            if (HERO.equals(write.id())) {
                hero = write.op() == Write.Op.DESTROYED ? null : (Creature) write.entity().withAction(null);
            }
            left.replaceAll(item -> item.id().equals(write.id()) && write.resource() != null
                    ? (Item) write.resource() : item);
            left.removeIf(item -> item.id().equals(write.id()) && write.op() == Write.Op.DESTROYED);
        }
        carried = List.copyOf(left);
    }

    /** What each does on its turn; nothing once one side is gone, which ends the fight. */
    private record Choosing(Brawling brawling) implements Decider {

        @Override
        public boolean decides(Controller controller) {
            return CONTROLLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            if (!HERO.equals(turn.entity())) {
                return areaView.exists(HERO)
                        ? Optional.of(new Decision(brawling.act(areaView, turn.entity(), HERO), null))
                        : Optional.empty();
            }
            return areaView.entities().values().stream()
                    .filter(entity -> !HERO.equals(entity.id()) && entity.damageable())
                    .findFirst().map(foe -> new Decision(ownChoice(areaView, foe), null));
        }

        private static ActionSpec ownChoice(AreaView areaView, Entity foe) {
            Entity hero = areaView.peek(HERO).asOf(areaView.time());
            return hero.hp() > DESPERATE * hero.maxHp() ? Strike.specFor(foe.id())
                    : areaView.itemsIn(HERO).stream().filter(item -> heals(areaView.peekItem(item)))
                            .findFirst().map(DrinkAction::specFor).orElseGet(() -> Strike.specFor(foe.id()));
        }
    }
}
