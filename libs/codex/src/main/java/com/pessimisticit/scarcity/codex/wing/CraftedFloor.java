package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A crafted floor (docs/areas.md, "Crafted floors"; #1642): one small area beside the main dungeon with a certain
 * reward, in every game. Its {@link FloorPlan} says all there is to it, so nothing here is drawn from a table.
 */
abstract class CraftedFloor implements DungeonBranch {

    private final String name;
    private final FloorPlan plan;

    CraftedFloor(String name, FloorPlan plan) {
        this.name = name;
        this.plan = plan;
    }

    @Override
    public final String name() {
        return name;
    }

    /** {@code Trash pit}: it has one area. */
    @Override
    public final String areaName(int depth) {
        return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    }

    @Override
    public final FloorPlan plan() {
        return plan;
    }

    @Override
    public final boolean isBottom(int depth) {
        return true;
    }

    /** Its mobs' mean level, wherever it is entered from. */
    @Override
    public final double mobLevel(int depth) {
        return plan.all(FloorPlan.Mob.class).stream().mapToDouble(mob -> mob.variant().level()).average().orElseThrow();
    }

    /** Those on its plan. */
    @Override
    public final Map<Rarity, List<String>> mobs() {
        return Map.of(Rarity.COMMON,
                plan.all(FloorPlan.Mob.class).stream().map(FloorPlan.Mob::species).distinct().toList());
    }

    @Override
    public final double squareMetresPerMob() {
        return area() / plan.all(FloorPlan.Mob.class).size();
    }

    @Override
    public final double squareMetresPerFind() {
        return area() / plan.all(FloorPlan.Lying.class).size();
    }

    private double area() {
        return plan.drawing().chars().filter(each -> each != FloorPlan.ROCK && each != '\n').count()
                * plan.side() * plan.side();
    }

    @Override
    public final Map<Rarity, List<Find>> finds() {
        return Map.of();
    }
}
