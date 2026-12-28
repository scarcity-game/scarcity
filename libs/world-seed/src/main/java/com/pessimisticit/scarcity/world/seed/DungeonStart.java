package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stairs;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * How a game that goes down generated levels starts: its {@code game}, and depth 0 made from {@code level} with the
 * {@code traveller} up on its stairs up and the mobs pending, each with its id, and the {@code finds}
 * on its floor and its {@code scenery}. The dive ({@link DiveGame}) and the descent ({@link DescentGame}) both start
 * with one.
 */
public record DungeonStart(Game game, Area area, List<Stairs> stairs, Inhabitant traveller,
        List<Inhabitant> mobs, List<Entity> walls, Levels.Level level, List<FilledStash> finds,
        List<Entity> scenery) {

    public DungeonStart {
        stairs = List.copyOf(stairs);
        mobs = List.copyOf(mobs);
        walls = List.copyOf(walls);
        finds = List.copyOf(finds);
        scenery = List.copyOf(scenery);
    }

    /**
     * {@code game} begun on {@code level}: {@code traveller}, at its stairs up, and every other id drawn from
     * {@code rng}.
     */
    static DungeonStart begin(Game game, Inhabitant traveller, Levels.Level level, RandomGenerator rng) {
        List<Inhabitant> mobs = level.mobs().stream().map(mob -> mob.withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        Area area = traveller.beginsWith(level.area(), mobs).withId(ResourceKind.AREA.newId(rng));
        List<Entity> walls = level.walls().stream().map(wall -> wall.<Entity>withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        List<Stairs> stairs = Stream.concat(level.stairsUp().stream(), level.stairsDown().stream())
                .map(each -> each.<Stairs>withId(ResourceKind.ENTITY.newId(rng))).toList();
        List<FilledStash> finds = level.finds().stream().map(find -> find.withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        List<Entity> scenery = level.scenery().stream()
                .map(piece -> piece.<Entity>withId(ResourceKind.ENTITY.newId(rng))).toList();
        return new DungeonStart(game, area, stairs, traveller, mobs, walls, level, finds, scenery);
    }
}
