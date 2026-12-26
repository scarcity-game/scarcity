package com.pessimisticit.scarcity.world.seed;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Behaviour;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameSeed;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.Spawn;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * The arena (#449, #455): a game made from the {@code arena} profile. One room of hexagonal cells, a
 * regular polygon of {@link #SIDES} sides all floor but the ring of cells on its edge, which are its
 * bedrock walls ({@link ArenaRoom}), a den per
 * {@link DenCount} placed apart at drawn spots, each spawning its prototype's mobs for
 * {@code brawler}, and the user who made it as a character of their choice ({@link Characters}), a {@code player}
 * in the middle with its starting gear, with a rack of more gear to try beside them ({@link ArenaRack}). The game's
 * own faction relations make each chosen faction hostile to the others and not
 * to {@code player}, so the mobs fight each other and leave the player alone unless it strikes them. Every resource
 * has a new id, drawn from the same source.
 */
public final class ArenaGame {

    /** The profile's name. */
    public static final String PROFILE = "arena";

    /** The mob prototypes an arena may use: those that fight ({@code strike}). */
    public static final List<String> MOBS = List.of("goblin", "wild-dog", "cave-spider", "giant-wasp", "adder",
            "giant-newt", "wyrmling", "crow", "cave-bat", "wildcat", "wild-boar", "kobold", "young-ogre", "skeleton",
            "ghost", "imp", "green-slime", "floating-eye", "toadstool",
            "giant-rat", "fire-ant", "giant-centipede", "giant-beetle", "giant-spider", "giant-scorpion",
            "python", "giant-lizard", "crocodile", "basilisk", "cave-drake", "fire-drake", "ancient-dragon",
            "jackal", "wolf", "dire-wolf", "warg", "lynx", "panther", "lion", "dire-boar", "wild-bull",
            "brown-bear", "cave-bear", "eagle", "giant-bat", "grey-ooze", "ochre-jelly", "black-pudding",
            "razorcap", "gazer", "goblin-warrior", "goblin-chief", "orc", "orc-warrior", "orc-chieftain",
            "kobold-warrior", "cutthroat", "bandit", "bandit-captain", "skeleton-warrior", "skeleton-knight",
            "zombie", "ghoul", "wight", "wraith", "ogre", "ogre-warlord", "troll", "hill-giant", "frost-giant",
            "lesser-demon", "greater-demon");

    /** The room's outline: a regular polygon of this many sides and this circumradius (metres), standing on a side. */
    public static final int SIDES = 12;
    public static final double RADIUS = 20.0;

    /** The outline's inradius, and the side of the square box from the origin it fills, twice that. */
    public static final double INRADIUS = RADIUS * Math.cos(Math.PI / SIDES);
    public static final double BOX = 2 * INRADIUS;

    /** The room's middle: the box's. */
    public static final Position MIDDLE = new Position(INRADIUS, INRADIUS);

    /** At most this many dens of one prototype. */
    public static final int MAX_DENS_PER_MOB = 4;

    /** A den's centre keeps this far from the walls, and this far from another den's and the player's. */
    public static final double DEN_MARGIN = 1.5;
    public static final double DEN_SPACING = 4.0;

    /** Spots tried per den before the arena is given up (it never is in {@code ArenaGameTest}'s sweep). */
    public static final int DEN_ATTEMPTS = 100;

    /** How many live mobs a den keeps, and its wait between two (seconds). */
    public static final int DEN_CAP = 3;
    public static final Spawn.Interval DEN_INTERVAL = new Spawn.Interval(15.0, 5.0, 5.0, 40.0);

    private final Characters characters;

    /** Arenas whose players are made by {@code characters}. */
    public ArenaGame(Characters characters) {
        this.characters = characters;
    }

    /** {@code count} dens of {@code prototype}, one of {@link #MOBS}. */
    public record DenCount(@JsonProperty(required = true) String prototype, @JsonProperty(required = true) int count) {
        public DenCount {
            Check.of("prototype").text(prototype);
            if (!MOBS.contains(prototype)) {
                throw new IllegalArgumentException("dens: " + prototype + " is not an arena mob, one of " + MOBS);
            }
            if (count < 1 || count > MAX_DENS_PER_MOB) {
                throw new IllegalArgumentException(
                        "dens: count of " + prototype + " must be 1 to " + MAX_DENS_PER_MOB + ", got " + count);
            }
        }
    }

    /**
     * The profile's options: the dens, at least one, each prototype once, and the user's {@code character}; null:
     * the default one ({@link Characters#defaultChoice}).
     */
    public record Options(@JsonProperty(required = true) List<DenCount> dens, CharacterChoice character) {

        /** These dens, and the default character. */
        public Options(List<DenCount> dens) {
            this(dens, null);
        }

        public Options {
            Check.of("dens").required(dens);
            if (dens.isEmpty()) {
                throw new IllegalArgumentException("dens: at least one is needed");
            }
            dens = List.copyOf(dens);
            Set<String> seen = new HashSet<>();
            for (DenCount den : dens) {
                Check.of("dens").required(den);
                if (!seen.add(den.prototype())) {
                    throw new IllegalArgumentException("dens: " + den.prototype() + " is listed twice");
                }
            }
        }

        /**
         * The arena's creature set: the prototypes of the dens (a human player is smaller than the least cell allows).
         */
        public CreatureSet creatures() {
            return CreatureSet.of(dens.stream().map(DenCount::prototype).toList());
        }

        /**
         * The dens, each at a spot within {@code reach} of the middle drawn from {@code chance}
         * ({@link ArenaGame#spot}) apart from the middle's and the others', with an id from {@code rng}.
         */
        List<Entity> placeDens(double reach, Chance chance, RandomGenerator rng) {
            List<Entity> placed = new ArrayList<>();
            List<Position> taken = new ArrayList<>(List.of(MIDDLE));
            for (DenCount count : dens) {
                for (int i = 0; i < count.count(); i++) {
                    Position spot = spot(chance, placed.size(), reach, taken);
                    taken.add(spot);
                    placed.add(den(count.prototype(), spot).withId(ResourceKind.ENTITY.newId(rng)));
                }
            }
            return placed;
        }

        /** Each chosen faction hostile to every other chosen one, in the dens' order; never to {@code player}. */
        Factions factions() {
            Set<String> chosen = new LinkedHashSet<>();
            dens.forEach(den -> chosen.add(Prototypes.standard().get(den.prototype()).faction()));
            Map<String, Faction> factions = new LinkedHashMap<>();
            for (String faction : chosen) {
                factions.put(faction, new Faction(chosen.stream().filter(other -> !other.equals(faction)).toList()));
            }
            return new Factions(factions);
        }
    }

    /**
     * A made arena: its resources, each with its id, the room's {@code cells}, and how it was made for the
     * area's first log entry: {@code generation} ({@code {profile, options, room, tessellation, generator}}).
     */
    public record Arena(Game game, Area area, Characters.Character character, List<Entity> dens,
            List<Entity> walls, List<Cell> cells, FilledStash rack, Map<String, Object> generation) {
        public Arena {
            dens = List.copyOf(dens);
            walls = List.copyOf(walls);
            cells = List.copyOf(cells);
        }
    }

    /**
     * How far a den's centre may be from the middle: the outline's inradius less two cells of side
     * {@code cellSide} (the ring of wall cells inside it, and any part of one) and {@link #DEN_MARGIN}.
     */
    static double denReach(double cellSide) {
        return INRADIUS - 2 * cellSide - DEN_MARGIN;
    }

    /**
     * An arena with {@code options}, made by {@code owner}, who plays a character, named as
     * they chose, else for their username. {@code rng} draws the room's cells (the hexagons' origin, and the cells'
     * ids), the dens' spots (every spot tried), the player's id and then the character ({@link Characters#make}), the
     * game's seed ({@code build} the server's git sha), the other ids, and last the rack's ({@link ArenaRack#make}).
     *
     * @throws IllegalStateException if a den finds no spot in {@link #DEN_ATTEMPTS}
     * @throws IllegalArgumentException if the options' character names a race, class or background there isn't
     */
    public Arena make(Options options, Owner owner, RandomGenerator rng, String build) {
        Controller user = new Controller.User(owner.sub());
        CharacterChoice choice = options.character() == null ? characters.defaultChoice() : options.character();
        CreatureSet creatures = options.creatures();
        ArenaRoom room = ArenaRoom.make(creatures, rng);
        Chance chance = new Chance(rng);
        List<Entity> dens = options.placeDens(denReach(creatures.cellSide()), chance, rng);
        String playerId = ResourceKind.ENTITY.newId(rng);
        Characters.Character character = characters.make(choice, choice.nameOr(owner.username()), rng)
                .placed(playerId, MIDDLE, user);
        Game game = new Game("Arena", GameSeed.draw(rng, build)).withFactions(options.factions()).withOwner(owner);
        Area area = new Area("Arena", 0.0, 0, new Turn(playerId, user, 0.0), List.of())
                .withPassage(creatures.radius());
        List<Entity> walls = room.walls().stream().map(wall -> wall.<Entity>withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        return new Arena(game.withId(ResourceKind.GAME.newId(rng)),
                area.withId(ResourceKind.AREA.newId(rng)), character, dens, walls, room.cells(),
                new ArenaRack(rng).make(), generation(options, choice, creatures));
    }

    private static Entity den(String prototype, Position spot) {
        Spawn.Params spawn = new Spawn.Params(List.of(new Spawn.Choice(1.0, prototype)), DEN_CAP, DEN_INTERVAL, null);
        return new EntityTemplate("den").at(spot).withBehaviour(new Behaviour.Repeat(spawn.spec()));
    }

    /**
     * A spot within {@code reach} of the middle and at least {@link #DEN_SPACING} from every taken
     * one, tried uniformly in the square round that circle.
     */
    private static Position spot(Chance chance, int index, double reach, List<Position> taken) {
        for (int attempt = 0; attempt < DEN_ATTEMPTS; attempt++) {
            double x = chance.uniform(MIDDLE.x() - reach, MIDDLE.x() + reach);
            double y = chance.uniform(MIDDLE.y() - reach, MIDDLE.y() + reach);
            Position spot = new Position(x, y);
            boolean inside = Math.hypot(MIDDLE.x() - x, MIDDLE.y() - y) <= reach;
            if (inside && taken.stream()
                    .allMatch(placed -> Math.hypot(placed.x() - x, placed.y() - y) >= DEN_SPACING)) {
                return spot;
            }
        }
        throw new IllegalStateException("den " + index + ": no spot in " + DEN_ATTEMPTS + " tries");
    }

    private static Map<String, Object> generation(Options options, CharacterChoice choice, CreatureSet creatures) {
        Map<String, Object> room = new LinkedHashMap<>();
        room.put("shape", "regular");
        room.put("sides", SIDES);
        room.put("radius", RADIUS);
        room.put("middle", MIDDLE);
        room.put("cellSide", creatures.cellSide());
        Map<String, Object> generation = new LinkedHashMap<>();
        generation.put("profile", PROFILE);
        Map<String, Object> made = new LinkedHashMap<>();
        made.put("dens", options.dens());
        made.put("character", choice);
        generation.put("options", made);
        generation.put("room", room);
        ArenaRoom.describe(generation, creatures);
        return generation;
    }
}
