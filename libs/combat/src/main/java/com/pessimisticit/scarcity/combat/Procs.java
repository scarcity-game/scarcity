package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.Proc;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/** The procs that weapons can have, by name: the one place a weapon's {@code procs} are looked up. */
final class Procs {

    /** Everything in the "Procs" table of docs/action-types.md. */
    static final Procs STANDARD = new Procs(List.of(new Crit()));

    private final SortedMap<String, Proc> byName;

    Procs(List<Proc> procs) {
        this.byName = new TreeMap<>();
        for (Proc proc : procs) {
            if (byName.put(proc.name(), proc) != null) {
                throw new IllegalArgumentException("two procs named '" + proc.name() + "'");
            }
        }
    }

    SortedSet<String> names() {
        return new TreeSet<>(byName.keySet());
    }

    /** Draws, logged, each proc of {@code weapon} that a hit by {@code striker} can set off, by name. Those it did. */
    List<Proc> draw(Entity striker, WeaponStats weapon, EffectContext ctx) {
        List<Proc> setOff = new ArrayList<>();
        for (Map.Entry<String, Double> each : weapon.procs().entrySet()) {
            Proc proc = named(each.getKey());
            if (proc.worksFor(striker) && ctx.draw(proc.name(), ctx.draws().bernoulli(each.getValue())).value()) {
                setOff.add(proc);
            }
        }
        return setOff;
    }

    /** The odds of each proc that {@link #draw} would draw, in its order. */
    List<Proc.Odds> odds(Entity striker, WeaponStats weapon) {
        List<Proc.Odds> odds = new ArrayList<>();
        weapon.procs().forEach((name, chance) -> {
            Proc proc = named(name);
            if (proc.worksFor(striker)) {
                odds.add(new Proc.Odds(name, chance, proc.damage()));
            }
        });
        return odds;
    }

    private Proc named(String name) {
        Proc proc = byName.get(name);
        if (proc == null) {
            throw new IllegalArgumentException("procs: unknown proc '" + name + "'");
        }
        return proc;
    }

    /** What {@code setOff} multiply the damage of a hit by, together. */
    static double damage(List<Proc> setOff) {
        double factor = 1.0;
        for (Proc proc : setOff) {
            factor *= proc.damage();
        }
        return factor;
    }

    /** What procs of these {@code odds} multiply the damage of a hit by on average. */
    static double averageDamage(List<Proc.Odds> odds) {
        double factor = 1.0;
        for (Proc.Odds proc : odds) {
            factor *= 1 + proc.chance() * (proc.damage() - 1);
        }
        return factor;
    }
}
