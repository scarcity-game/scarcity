package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Stream;
import tools.jackson.databind.node.ObjectNode;

/**
 * The action and effect types a world runs with, by name. Immutable. It is
 * the one place a type name is looked up, and {@link #start} is the one
 * place the start rules live (docs/actions.md, "Actions" and "Intents").
 */
public final class Catalogue {

    private final SortedMap<String, Action<?>> actions;
    private final SortedMap<String, Effect<?>> effects;

    private Catalogue(SortedMap<String, Action<?>> actions, SortedMap<String, Effect<?>> effects) {
        this.actions = Collections.unmodifiableSortedMap(actions);
        this.effects = Collections.unmodifiableSortedMap(effects);
    }

    /** Everything in docs/action-types.md. This is the one place the rules are wired to each other. */
    public static Catalogue standard() {
        Create create = Create.INSTANCE;
        Destroy destroy = Destroy.INSTANCE;
        CreateItem createItem = CreateItem.INSTANCE;
        Stack stack = Stack.INSTANCE;
        Settle settle = new Settle(createItem, stack);
        LevelUp levelUp = LevelUp.INSTANCE;
        Experience experience = new Experience(levelUp);
        DiscoverSkill discoverSkill = DiscoverSkill.INSTANCE;
        RaiseSkill raiseSkill = RaiseSkill.INSTANCE;
        Hear hear = new Hear(discoverSkill);
        Die die = new Die(settle, experience);
        Bleed bleed = Bleed.INSTANCE;
        NextStage nextStage = NextStage.INSTANCE;
        Depart depart = Depart.INSTANCE;
        Appear appear = Appear.INSTANCE;
        Decay decay = new Decay(destroy);
        Break breakEffect = new Break(settle);
        SpawnWait spawnWait = SpawnWait.INSTANCE;
        SpawnMake spawnMake = new SpawnMake(create);
        Take take = new Take(createItem, stack);
        Drop drop = new Drop(settle);
        Equip equip = Equip.INSTANCE;
        Drink drink = Drink.INSTANCE;
        Unequip unequip = Unequip.INSTANCE;
        return of(
                List.of(new Spawn(spawnWait, spawnMake), Step.INSTANCE, Wait.INSTANCE, Rest.INSTANCE, decay,
                        new Traverse(depart), new Arrive(appear), new Age(nextStage), DigAction.INSTANCE,
                        FillAction.INSTANCE, new PickUp(take), new DropAction(drop), new EquipAction(equip),
                        new UnequipAction(unequip), new DrinkAction(drink), new Train(raiseSkill),
                        new Yell(Noise.INSTANCE), Sleep.INSTANCE),
                List.of(spawnWait, spawnMake, create, destroy, die, nextStage, bleed, breakEffect, settle, createItem,
                        stack, depart, appear, Fill.INSTANCE, Dig.INSTANCE, take, drop, equip, unequip, drink,
                        Heal.INSTANCE, Affect.INSTANCE, GainMaxHp.INSTANCE, GainStrength.INSTANCE,
                        GainExperience.INSTANCE, experience, levelUp, discoverSkill, raiseSkill, Noise.INSTANCE, hear));
    }

    /** Whether news ends {@code actionInProgress} too ({@link Action#watchful}). */
    public boolean watchful(ActionInProgress actionInProgress) {
        Action<?> action = actions.get(actionInProgress.type());
        return action != null && action.watchful();
    }

    /** A catalogue of these types; two with one name are an error. */
    public static Catalogue of(Collection<? extends Action<?>> actions, Collection<? extends Effect<?>> effects) {
        return new Catalogue(byName(actions, Action::name), byName(effects, Effect::name));
    }

    /**
     * This catalogue with more types (a rules lib's, such as libs/combat's); a name already here is an
     * error, so a lib adds rules and never replaces one.
     */
    public Catalogue with(Collection<? extends Action<?>> moreActions, Collection<? extends Effect<?>> moreEffects) {
        List<Action<?>> allActions = new ArrayList<>(actions.values());
        allActions.addAll(moreActions);
        List<Effect<?>> allEffects = new ArrayList<>(effects.values());
        allEffects.addAll(moreEffects);
        return of(allActions, allEffects);
    }

    private static <T> SortedMap<String, T> byName(Collection<? extends T> types, Function<T, String> name) {
        SortedMap<String, T> named = new TreeMap<>();
        for (T type : types) {
            if (named.put(name.apply(type), type) != null) {
                throw new IllegalArgumentException("two types named '" + name.apply(type) + "'");
            }
        }
        return named;
    }

    public SortedSet<String> actionNames() {
        return Collections.unmodifiableSortedSet(new TreeSet<>(actions.keySet()));
    }

    public SortedSet<String> effectNames() {
        return Collections.unmodifiableSortedSet(new TreeSet<>(effects.keySet()));
    }

    public Optional<Action<?>> action(String name) {
        return Optional.ofNullable(actions.get(name));
    }

    public Optional<Effect<?>> effect(String name) {
        return Optional.ofNullable(effects.get(name));
    }

    /**
     * Checks every start rule for {@code spec} on {@code self} and returns
     * the action ready to start: the type is known and in the entity's
     * {@code actions}, the params decode, the type's own
     * {@link Action#validate} passes and the duration is positive and
     * finite (0 for an {@link Action#instant} one). Whether the entity is idle is the engine's check.
     *
     * @throws InvalidAction naming the key that is wrong
     */
    public BoundAction<?> start(ActionSpec spec, Actor self) {
        String type = spec.type();
        Action<?> action = listed(spec, self);
        BoundAction<?> bound = bind(action, spec.params());
        try {
            bound.validate(self);
        } catch (InvalidAction e) {
            throw new InvalidAction(type + ": " + e.getMessage(), e);
        }
        double duration = bound.duration(self);
        if (!bound.instant() && (!Double.isFinite(duration) || duration <= 0.0)) {
            throw new InvalidAction(type + ": duration: must be positive and finite, got " + duration);
        }
        return bound;
    }

    /**
     * The first two start rules: the type is known and one the entity can
     * take: its {@code actions}, for a creature those its worn items
     * offer ({@link Creature#availableActions}), and those of what it
     * carries ({@link Item#offered}). A behaviour checks every
     * choice with this before it draws (docs/action-types.md, "Behaviours").
     *
     * @throws InvalidAction if either fails
     */
    public Action<?> listed(ActionSpec spec, Actor self) {
        Action<?> action = known(spec.type());
        List<String> available = available(self);
        if (!available.contains(spec.type())) {
            throw new InvalidAction(spec.type() + ": not in the entity's actions " + available);
        }
        return action;
    }

    private static List<String> available(Actor self) {
        Set<String> available = new LinkedHashSet<>(self.entity() instanceof Creature creature
                ? creature.availableActions() : self.entity().actions());
        self.areaView().itemsIn(self.id()).forEach(item -> available.addAll(self.areaView().peekItem(item).offered()));
        return List.copyOf(available);
    }

    /** The actions {@code self} can take ({@link #listed}), in the order it lists them. */
    public List<Action<?>> actionsOf(Actor self) {
        return available(self).stream().<Action<?>>map(this::known).toList();
    }

    /**
     * Every way {@code self} could act now if it were its turn, by the rules an intent is started by ({@link #start}),
     * and those it only stands too far away for.
     */
    public List<Option> options(Actor self) {
        return actionsOf(self).stream().flatMap(action -> choices(action, self))
                .flatMap(bound -> bound.option(self).stream()).toList();
    }

    private static <P extends Record> Stream<BoundAction<P>> choices(Action<P> action, Actor self) {
        return action.choices(self).stream().map(params -> new BoundAction<>(action, params));
    }

    /**
     * The type and params of an action in progress, to end it. No start
     * rule is checked again.
     *
     * @throws InvalidAction if the type is unknown or the params don't decode
     */
    public BoundAction<?> resume(ActionInProgress action) {
        return bind(known(action.type()), action.params());
    }

    private Action<?> known(String type) {
        Action<?> action = actions.get(type);
        if (action == null) {
            throw new InvalidAction("type: unknown action '" + type + "'");
        }
        return action;
    }

    private static <P extends Record> BoundAction<P> bind(Action<P> action, ObjectNode params) {
        try {
            return new BoundAction<>(action, WorldJson.MODEL.fromJson(params, action.params(), action.name()
                    + " params"));
        } catch (WorldJsonException e) {
            throw new InvalidAction(e.getMessage(), e);
        }
    }
}
