package com.pessimisticit.scarcity.world.gen;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Caves on any {@link CellGraph} (#234, #312), by cellular automaton: every cell that isn't on
 * the border is drawn open with probability {@code fill} (a {@code bernoulli}),
 * then {@code smoothing} rounds make a cell open when more than half of itself and its
 * neighbours are. Border cells stay solid. Open regions of fewer than {@code minRegion} cells
 * are filled in, the others are joined to the biggest ({@link OpenCells#connect}), and every passage
 * narrower than the passer needs is widened ({@link Passages}).
 *
 * <p>The stairs go on cells whose centroid is more than {@link #STAIRS_CLEAR} from any wall: the
 * up stairs on one drawn from those, the down stairs on the one farthest
 * from it through open cells. Spawns are the other cells with room for a mouse (in a small cave where
 * all of those are near the stairs, the cells near them).
 *
 * <p>A {@link Site} takes a part of the area: the cells it keeps are open from the start and after every smoothing
 * round, the cave grows round each group and is joined to it, no region holding any of one is filled in, and a cave
 * where the passer can't get into every group is drawn again; the cave is made without the cells it has as rock, and
 * its floor among them is opened when the stairs are placed. No stairs and no spawns go in any of it.
 */
public final class CaveGenerator implements Generator {

    /** How far a stairs' centre is from every wall at least, in metres (the contract asks for more than 0.5). */
    public static final double STAIRS_CLEAR = 0.6;

    /** How far a spawn is from every wall at least, and from either stairs, in metres. */
    public static final double SPAWN_CLEAR = 0.4;
    public static final double SPAWN_APART = 1.0;

    /**
     * {@code fill}: the chance a cell starts open, in (0, 1). {@code smoothing}: the rounds of the
     * automaton. {@code minRegion}: the fewest cells a region keeps. {@code minRoomy}: the fewest
     * cells a disc of the passer's size can reach in the cave, or it is drawn again, up to
     * {@code attempts} times.
     */
    public record Settings(double fill, int smoothing, int minRegion, int minRoomy, int attempts) {
        public static final Settings DEFAULT = new Settings(0.5, 4, 12, 40, 10);

        public Settings {
            if (!(fill > 0.0 && fill < 1.0) || smoothing < 0) {
                throw new IllegalArgumentException("caves: need 0 < fill < 1 and smoothing >= 0");
            }
            if (Math.min(Math.min(minRegion, minRoomy), attempts) < 1) {
                throw new IllegalArgumentException("caves: need minRegion, minRoomy and attempts >= 1");
            }
        }

        /** The settings, as the log has them. */
        Params logged() {
            return Params.start()
                    .put("fill", fill)
                    .put("smoothing", smoothing)
                    .put("minRegion", minRegion)
                    .put("minRoomy", minRoomy)
                    .put("attempts", attempts);
        }
    }

    private final Settings settings;
    /** Null for a cave all over. */
    private final Site site;

    public CaveGenerator(Settings settings) {
        this(settings, null);
    }

    /** Caves round {@code site}; it may not reach the area's outline. */
    public CaveGenerator(Settings settings, Site site) {
        this.settings = settings;
        this.site = site;
    }

    @Override
    public String type() {
        return "cave";
    }

    /** The settings, then {@code clearance}: the room a disc needs between the stairs, and the site's if any. */
    @Override
    public Map<String, Object> params(double need) {
        Params params = settings.logged().put("clearance", need);
        if (site != null) {
            site.params().forEach(params::put);
        }
        return params.toMap();
    }

    /**
     * A cave in {@code graph} that a disc of radius {@code need} can cross: the stairs are on cells
     * it can reach from each other ({@link Navigation}), and a passage too narrow for it is widened.
     * A cave with too little room for it is drawn again.
     *
     * @throws IllegalArgumentException if the site reaches the graph's edge, or holds no cell
     * @throws NoCave if none of the caves drawn has the room
     */
    @Override
    public Plan generate(CellGraph graph, Chance chance, double need) {
        Site.Parts parts = site == null ? Site.Parts.none() : site.parts(graph);
        CellGraph cave = parts.rock().isEmpty() ? graph : new Walled(graph, parts.rock());
        BitSet kept = parts.kept();
        for (int attempt = 0; attempt < settings.attempts(); attempt++) {
            BitSet open = attempt(cave, chance, kept);
            BitSet region = open.isEmpty() ? open : roomy(cave, open, need);
            if (region.cardinality() >= settings.minRoomy() && reaches(open, region, parts)) {
                BitSet outside = (BitSet) region.clone();
                outside.andNot(kept);
                Placement placement = new Placement(cave, open, outside);
                // A small cave (as in a small outline) may have no room for two stairs: draw again.
                if (placement.fits()) {
                    return built(placement.place(chance), parts);
                }
            }
        }
        throw new NoCave("caves: no cave with room for " + settings.minRoomy() + " cells in "
                + settings.attempts() + " attempts");
    }

    /** The cave's plan with the site's floor opened and all of the site reserved. */
    private static Plan built(Plan plan, Site.Parts parts) {
        BitSet open = plan.open();
        open.or(parts.kept());
        open.or(parts.floor());
        BitSet reserved = parts.kept();
        reserved.or(parts.rock());
        return new Plan(open, plan.ups(), plan.downs(), plan.spawns(), reserved);
    }

    /** The cells a disc can reach, once the passages are widened; none if there is no room for it anywhere. */
    private static BitSet roomy(CellGraph graph, BitSet open, double need) {
        try {
            return new OpenCells(graph, open).widen(need);
        } catch (IllegalStateException noRoom) {
            return new BitSet();
        }
    }

    /** Whether the passer's {@code region} goes into every group it must, and the kept cells stay open if they must. */
    private static boolean reaches(BitSet open, BitSet region, Site.Parts parts) {
        BitSet closed = (BitSet) parts.kept().clone();
        closed.andNot(open);
        return (!parts.whole() || closed.isEmpty()) && parts.reached().stream().allMatch(region::intersects);
    }

    private BitSet attempt(CellGraph graph, Chance chance, BitSet kept) {
        BitSet open = fill(graph, chance);
        open.or(kept);
        for (int round = 0; round < settings.smoothing(); round++) {
            open = new OpenCells(graph, open).smoothed();
            open.or(kept);
        }
        if (open.isEmpty()) {
            return open;
        }
        new OpenCells(graph, open).connect(keepRegions(graph, open, kept));
        return open;
    }

    private BitSet fill(CellGraph graph, Chance chance) {
        BitSet open = new BitSet(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            if (!graph.onBorder(c) && chance.bernoulli(settings.fill())) {
                open.set(c);
            }
        }
        return open;
    }

    /**
     * Fills every region of fewer than {@code minRegion} cells, except the biggest and those with a {@code kept} cell;
     * returns a cell of the biggest.
     */
    private int keepRegions(CellGraph graph, BitSet open, BitSet kept) {
        List<BitSet> regions = new ArrayList<>();
        BitSet seen = new BitSet(graph.size());
        OpenCells openCells = new OpenCells(graph, open);
        for (int c = open.nextSetBit(0); c >= 0; c = open.nextSetBit(c + 1)) {
            if (!seen.get(c)) {
                BitSet region = openCells.reachable(c);
                seen.or(region);
                regions.add(region);
            }
        }
        BitSet biggest = regions.stream().max(Comparator.comparingInt(BitSet::cardinality)).orElseThrow();
        for (BitSet region : regions) {
            if (region != biggest && region.cardinality() < settings.minRegion() && !region.intersects(kept)) {
                open.andNot(region);
            }
        }
        return biggest.nextSetBit(0);
    }
}
