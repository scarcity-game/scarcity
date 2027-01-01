package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Fortress;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Patch;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * An area's fortress (docs/areas.md, "Fortresses"): the altar is in the middle of its hall, one guard stands inside
 * each
 * gate and the others round the altar.
 */
record FortressSite(Fortress fortress) implements InlaidSite {

    /** How many guard a fortress: 5 to 8, any alike. */
    static final int LEAST_GUARDS = 5;
    static final int GUARD_COUNTS = 4;

    /** How far from the altar the guards in the hall stand, in hexagons apart. */
    private static final double RING = 0.8;

    @Override
    public Patch patch() {
        return fortress.patch();
    }

    @Override
    public Position middle() {
        return fortress.hexes().anchor();
    }

    private double guardRing() {
        return RING * fortress.hexes().apart();
    }

    @Override
    public boolean apart(List<Position> arrivals, double clear) {
        return arrivals.stream().allMatch(arrival -> arrival.distanceTo(middle()) >= guardRing() + clear
                && fortress.gates().stream().allMatch(gate -> arrival.distanceTo(gate.within()) >= clear));
    }

    @Override
    public List<Inhabitant> post(Population population, RandomGenerator rng) {
        List<Variant> guards = population.guards();
        List<Position> places = new ArrayList<>(fortress.gates().stream().map(Fortress.Gate::within).toList());
        int inHall = guards.size() - places.size();
        double angle = new Chance(rng).uniform(0.0, 2 * Math.PI);
        for (int each = 0; each < inHall; each++) {
            places.add(middle().toward(angle + 2 * Math.PI * each / inHall, guardRing()));
        }
        List<Inhabitant> posted = new ArrayList<>(guards.size());
        for (int each = 0; each < guards.size(); each++) {
            posted.add(population.at(guards.get(each), places.get(each), rng));
        }
        return posted;
    }

    /** Finds lie in a fortress as anywhere. */
    @Override
    public boolean findsKeptOut(Position position) {
        return false;
    }

    /**
     * A fortress's wall is whole: a solid cell of it that touches no floor, as in a corner, is a wall like the others
     * and not rock.
     */
    @Override
    public Cell built(Cell cell) {
        return cell.kind() == Cell.Kind.ROCK && patch().covers(cell.position())
                ? cell.with(Cell.Kind.WALL, cell.polygon(), cell.neighbours(), null) : cell;
    }

    /** Its walls are brick, or granite in a cave whose rock is brick. */
    @Override
    public List<Entity> walls(Layout layout, Material material, Material edge) {
        Material stone = Materials.standard().get("brick".equals(material.name()) ? "granite" : "brick");
        Set<String> rim = new HashSet<>(layout.outer());
        return layout.cells().stream().filter(cell -> cell.kind() == Cell.Kind.WALL)
                .map(cell -> of(cell, rim.contains(cell.id()) ? edge : material, stone)).toList();
    }

    private Entity of(Cell cell, Material cave, Material stone) {
        return (patch().covers(cell.position()) ? stone : cave).wall(cell);
    }
}
