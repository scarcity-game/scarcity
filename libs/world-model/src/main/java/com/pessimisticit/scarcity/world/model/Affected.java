package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * An entity that things work on (docs/creatures.md, "Timed effects"): every {@link Creature}. {@code timedEffects} is
 * what works on it for a while, and {@code enchantments} what those of its equipped items do, which the engine keeps in
 * step with what it wears (docs/items.md, "Enchantments"); each absent for nothing. Rules read both alike.
 */
public abstract class Affected extends Entity {

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<TimedEffect> timedEffects;

    private List<WornEnchantment> enchantments;

    /** For Jackson. */
    protected Affected() {
    }

    protected Affected(String prototype, String name) {
        super(prototype, name);
    }

    /**
     * What its enchantments do for it: a mob's own first, then those of what it wears, in slot order (docs/items.md,
     * "Enchantments").
     */
    public final List<WornEnchantment> enchantments() {
        return enchantments == null ? List.of() : enchantments;
    }

    /** What its own enchantment multiplies the experience of killing it by; 1 without one. */
    public final double worth() {
        return enchantments().stream().filter(each -> each.worth() != null)
                .mapToDouble(WornEnchantment::worth).reduce(1.0, (one, other) -> one * other);
    }

    final Works works() {
        return new Works(timedEffects == null ? EffectList.NONE : new EffectList(timedEffects), enchantments(),
                maxHp() == null ? 0.0 : maxHp());
    }

    @Override
    public final List<TimedEffect> timedEffects(double time) {
        return works().effects().at(time);
    }

    @Override
    public final List<Working> working(double time) {
        return works().at(time);
    }

    @Override
    public final List<Working> working(Capacity capacity, double time) {
        return works().counting(capacity, time);
    }

    @Override
    public final double left(Uses.Use use, double time) {
        return works().left(use, time);
    }

    @Override
    public final double skillAdded(String skill) {
        return works().added(skill);
    }

    @Override
    public final Creature withEffect(TimedEffect effect, double time) {
        return withWorks(works().with(works().effects().with(effect, time)));
    }

    @Override
    public final Creature spent(Uses.Use use, double amount, double time) {
        return withWorks(works().spent(use, amount, time));
    }

    @Override
    public final Creature fought(double time) {
        return withWorks(works().with(works().effects().fought(time)));
    }

    /** The same creature with these enchantments at work on it, which the engine keeps in step with what it wears. */
    public final Creature withEnchantments(List<WornEnchantment> worn) {
        return withWorks(new Works(works().effects(), worn, 0.0));
    }

    /** The same with only {@code works} at work on it. */
    final Creature withWorks(Works works) {
        if (works.effects().equals(works().effects()) && works.enchantments().equals(enchantments())) {
            return (Creature) this;
        }
        Affected copy = copy();
        copy.timedEffects = works.effects().stored();
        copy.enchantments = works.storedEnchantments();
        return (Creature) copy;
    }

    /** Whether it keeps anything that works on it. */
    final boolean worked() {
        return timedEffects != null || enchantments != null;
    }

    @Override
    protected void validate() {
        super.validate();
        timedEffects = timedEffects == null ? null : List.copyOf(timedEffects);
        enchantments = enchantments == null ? null : List.copyOf(enchantments);
    }
}
