package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * How a descent ({@link DescentGame}) starts: its {@code game}, and depth 0 made from {@code generated} with the
 * {@code traveller} up on its stairs up and the mobs pending, each with its id, and the {@code finds}
 * on its floor and its {@code scenery}.
 */
public record DungeonStart(Game game, Area area, List<Stairs> stairs, Inhabitant traveller,
        List<Inhabitant> mobs, List<Entity> walls, GeneratedArea generatedArea, List<FilledStash> finds,
        List<Entity> scenery) {

    public DungeonStart {
        stairs = List.copyOf(stairs);
        mobs = List.copyOf(mobs);
        walls = List.copyOf(walls);
        finds = List.copyOf(finds);
        scenery = List.copyOf(scenery);
    }

    /**
     * {@code game} begun on {@code generated}: {@code traveller}, at its stairs up, and every other id drawn from
     * {@code rng}.
     */
    static DungeonStart begin(Game game, Inhabitant traveller, GeneratedArea generated, RandomGenerator rng) {
        List<Inhabitant> mobs = generated.mobs().stream().map(mob -> mob.withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        Area area = traveller.beginsWith(generated.area(), mobs).withId(ResourceKind.AREA.newId(rng));
        List<Entity> walls = generated.walls().stream().map(wall -> wall.<Entity>withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        List<Stairs> stairs = Stream.concat(generated.stairsUp().stream(), generated.stairsDown().stream())
                .map(each -> each.<Stairs>withId(ResourceKind.ENTITY.newId(rng))).toList();
        List<FilledStash> finds = generated.finds().stream().map(find -> find.withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        List<Entity> scenery = generated.scenery().stream()
                .map(piece -> piece.<Entity>withId(ResourceKind.ENTITY.newId(rng))).toList();
        return new DungeonStart(game, area, stairs, traveller, mobs, walls, generated, finds, scenery);
    }
}
