package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.EffectTemplate;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** What {@code owner} carries in {@code areaView}, and what it could make of itself with it before it fights on. */
record Pack(AreaView areaView, Creature owner) {

    /** The share of its max hp that is always enough to be missing for a potion that heals, however much it heals. */
    private static final double HURT = 0.5;

    /**
     * Something it could do to be readier.
     *
     * @param seconds how long it takes one that is no quicker than usual
     * @param after the area with it done
     */
    record Readying(ActionSpec actionSpec, double seconds, AreaView after) {
    }

    List<Item> items() {
        return areaView.itemsIn(owner.id()).stream().map(areaView::peekItem).toList();
    }

    /** Equipping each thing it hasn't, and drinking each potion that is of use in a fight now. */
    Stream<Readying> readyings() {
        List<Item> items = items();
        Stream<Readying> equipping = items.stream().filter(item -> !item.slots().isEmpty() && !item.equipped())
                .map(item -> new Readying(EquipAction.specFor(item.id()), EquipAction.DURATION, wearing(item, items)));
        Stream<Readying> drinking = items.stream().filter(Potion.class::isInstance).map(Potion.class::cast)
                .flatMap(potion -> drunk(potion.draught()).stream()
                        .map(after -> new Readying(DrinkAction.specFor(potion.id()), DrinkAction.DURATION,
                                areaView.holding(after, items))));
        return Stream.concat(equipping, drinking);
    }

    private AreaView wearing(Item piece, List<Item> items) {
        List<Item> after = items.stream().map(item -> item.id().equals(piece.id()) ? item.withEquipped(true)
                : item.withEquipped(item.equipped() && !item.sharesSlot(piece))).toList();
        return areaView.holding(new Equipment(owner, after).refreshed(areaView.time()), after);
    }

    /** What {@code draught} makes of it; empty for one that would be wasted, or is no help in a fight. */
    private Optional<Creature> drunk(Draught draught) {
        return switch (draught) {
            case Draught.Heals heals -> healed(heals.amount()).map(healed -> affected(healed, heals.effectTemplate()));
            case Draught.Lasts lasts -> Optional.of(lasts.effectTemplate()).filter(template -> !works(template))
                    .map(template -> affected(owner, template));
            case Draught.GivesMaxHp _, Draught.GivesStrength _, Draught.GivesExperience _ -> Optional.empty();
        };
    }

    private Optional<Creature> healed(Amount amount) {
        double hp = owner.asOf(areaView.time()).hp();
        double maxHp = owner.maxHp();
        double given = amount.of(maxHp);
        return maxHp - hp < Math.min(given, HURT * maxHp) ? Optional.empty()
                : Optional.of(owner.struck(Math.min(maxHp, hp + given), areaView.time()));
    }

    private boolean works(EffectTemplate template) {
        return owner.timedEffects(areaView.time()).stream().anyMatch(effect -> effect.name().equals(template.name()));
    }

    private Creature affected(Creature drinker, EffectTemplate template) {
        double time = areaView.time();
        return drinker.withEffect(template.on(owner.maxHp(), time), time);
    }
}
