package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Stairs;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/**
 * Mobs following someone by the stairs it took (docs/actions.md, "Pursuit"): the trail is the stairs'
 * {@link Stairs#taken}, fresh for {@link #WINDOW}. The engine keeps an area running while a mob has a trail, and the
 * service that plays the mob follows it.
 *
 * @param areaView the area
 * @param factions the faction relations of its game
 * @param now the game time
 */
public record Pursuit(AreaView areaView, Map<String, Faction> factions, double now) {

    /** Seconds after someone took the stairs that a mob may still set off after it. */
    public static final double WINDOW = 10.0;

    /** Metres from the stairs within which a mob keeps the area running; its service follows once it sees them. */
    public static final double RANGE = 8.0;

    /**
     * The nearest stairs that {@code mob} would follow someone by: taken less than {@link #WINDOW} ago by one it is
     * hostile to, within {@link #RANGE}. Empty for a mob that can't take stairs, or is dormant.
     */
    public Optional<Stairs> trail(Entity mob) {
        if (!(mob instanceof Mob) || mob.dormant() || !mob.actions().contains(Traverse.NAME)) {
            return Optional.empty();
        }
        return areaView.entities().values().stream()
                .filter(Stairs.class::isInstance).map(Stairs.class::cast)
                .filter(stairs -> fresh(stairs)
                        && Factions.hostile(factions, mob, stairs.taken().entity(), stairs.taken().side()))
                .filter(stairs -> stairs.position().distanceTo(mob.position()) <= RANGE)
                .min(Comparator.comparingDouble((Stairs stairs) -> stairs.position().distanceTo(mob.position()))
                        .thenComparing(Entity::id));
    }

    /** Whether any mob here has a trail, or is taking stairs already. */
    public boolean goingOn() {
        return areaView.entities().values().stream().filter(Mob.class::isInstance)
                .anyMatch(mob -> crossing(mob) || trail(mob).isPresent());
    }

    private boolean fresh(Stairs stairs) {
        return stairs.taken() != null && stairs.to() != null && now < stairs.taken().at() + WINDOW;
    }

    private static boolean crossing(Entity mob) {
        return mob.actionInProgress() != null && Traverse.NAME.equals(mob.actionInProgress().type());
    }
}
