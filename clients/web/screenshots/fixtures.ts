// The mocked world: one game, one area with a room of entities, and a log. The
// log is the replay fixture of the unit tests (src/replay/throwFixture.ts) with a
// snapshot that holds the whole room, so the live view and the replay agree.
import { AREA, ORBITER, PILLAR, RUBBLE, throwEntries, throwSnapshot } from '../src/replay/throwFixture.ts';
import type { LogChange, LogEntry } from '../src/log/types.ts';

export { AREA, PILLAR, RUBBLE };
export const GAME = 'game:00000000-0000-4000-8000-000000000001';
export const HUMANOID = ORBITER;
export const MOUSE = 'entity:00000000-0000-4000-8000-000000000007';
export const STAIRS = 'entity:00000000-0000-4000-8000-000000000008';

export const USER = { id: '6f1c2a9e-1111-4c2e-9a77-000000000001', username: 'alice', createdAt: '2026-11-09T10:15:30.123456Z' };

const entity = (id: string, fields: Record<string, unknown>) => ({
  ...{ id, resourceKind: 'entity', version: 1, children: [] },
  ...fields,
});

const body = { overlap: false, damageable: true };
const humanoidState = { entityKind: 'mob', prototype: 'orbiter', name: 'orbiter', position: { x: 2, y: 2 }, mass: 70, radius: 0.25, speed: 1.4, ...body, hp: 20 };
const mouseState = { entityKind: 'mob', prototype: 'mouse', name: 'mouse', position: { x: 7.5, y: 6 }, mass: 20, radius: 0.04, speed: 0.5, ...body, hp: 3, behaviour: { kind: 'random' } };
const pillarState = { entityKind: 'fixed', prototype: 'pillar', name: 'pillar', position: { x: 5, y: 4 }, mass: 6360000, radius: 0.5, overlap: false, damageable: true, hp: 100 };
const rubbleState = { entityKind: 'fixed', prototype: 'rubble', name: 'rubble', position: { x: 3.5, y: 6.5 }, mass: 40, radius: 0.3, overlap: true };
const stairsState = { entityKind: 'fixed', prototype: 'stairs-down', name: 'stairs down', position: { x: 9, y: 1 }, mass: 1, radius: 0.4, overlap: true };
// The test room's stairs lead to the dive level's stairs (a level below); those lead nowhere yet (`to` null).
export const DIVE_STAIRS = 'entity:00000000-0000-4000-8000-000000000316';

type Box = [number, number, number, number];

const cellId = (n: number) => `cell:00000000-0000-4000-8000-0000000004${String(n).padStart(2, '0')}`;
const rectangle = ([x0, y0, x1, y1]: Box) => [{ x: x0, y: y0 }, { x: x1, y: y0 }, { x: x1, y: y1 }, { x: x0, y: y1 }];
const centre = ([x0, y0, x1, y1]: Box) => ({ x: (x0 + x1) / 2, y: (y0 + y1) / 2 });
const cell = (id: string, kind: string, box: Box, rest: Record<string, unknown> = {}) => ({
  id, resourceKind: 'cell', version: 1, children: [], kind, polygon: rectangle(box), position: centre(box), neighbours: [] as unknown[], ...rest,
});

/** A wall: a `stone-wall` fixed entity naming its `wall` cell (a rectangle); its position is the centroid. */
const wallState = (name: string, box: Box, cell: string, material = 'granite') => ({
  entityKind: 'fixed', prototype: 'stone-wall', name, material, mass: 5000000, overlap: false, damageable: false,
  cell, position: centre(box),
});
const wallsOf = (first: number, cellFirst: number, walls: Array<[string, Box] | [string, Box, string]>) =>
  walls.map(([name, box, material], i) => ({
    id: `entity:00000000-0000-4000-8000-0000000002${String(first + i).padStart(2, '0')}`,
    state: wallState(name, box, cellId(cellFirst + i), material),
    cell: cell(cellId(cellFirst + i), 'wall', box),
  }));

/** Four walls around the 10 x 8 test room, leaving no gap (the corners belong to the north and south walls). */
const roomWalls = wallsOf(0, 0, [
  ['north wall', [-0.5, 8, 10.5, 8.5], 'oak'],
  ['south wall', [-0.5, -0.5, 10.5, 0], 'steel'],
  ['bedrock wall', [-0.5, 0, 0, 8], 'bedrock'],
  ['east wall', [10, 0, 10.5, 8], 'brick'],
]);
export const WALL = roomWalls[3]!.id;
/** A wall of the marker material, as the walls on an area's outline will be: it always has its own pattern. */
export const BEDROCK_WALL = roomWalls[2]!.id;

// The test room's floor: four cells of 5 x 4 m (a 2 x 2 grid), edges counter-clockwise from the bottom-left vertex.
// The cells hold the numbers world's generator would write: `clearance` is the centroid's distance to the nearest
// wall, an edge's `width` twice the greatest distance from a point on it to a wall.
const [north, south, west, east] = roomWalls.map((w) => w.cell.id);
const [floorA, floorB, floorC, floorD] = [20, 21, 22, 23].map(cellId);
const floorBoxes: Box[] = [[0, 0, 5, 4], [5, 0, 10, 4], [0, 4, 5, 8], [5, 4, 10, 8]];
const floorOf = (n: number, neighbours: Array<Record<string, unknown>>, clearance: number) =>
  cell(cellId(20 + n), 'floor', floorBoxes[n]!, { neighbours, clearance });
const floorCells = [
  floorOf(0, [{ cell: south }, { cell: floorB, width: 4 }, { cell: floorC, width: 5 }, { cell: west }], 2),
  floorOf(1, [{ cell: south }, { cell: east }, { cell: floorD, width: 5 }, { cell: floorA, width: 4 }], 2),
  floorOf(2, [{ cell: floorA, width: 5 }, { cell: floorD, width: 4 }, { cell: north }, { cell: west }], 2),
  floorOf(3, [{ cell: floorB, width: 5 }, { cell: east }, { cell: north }, { cell: floorC, width: 4 }], 2),
];
// The west wall's cell, edges from its bottom-left vertex: the south wall, the floor beside it (a real tiling
// would split this edge where the two floor cells meet), the north wall, and the end of the tiling.
roomWalls[2]!.cell.neighbours = [{ cell: south }, { cell: floorA }, { cell: north }, { cell: null }];
export const FLOOR_CELL = floorCells[0]!.id;
export const roomCells = [...roomWalls.map((w) => w.cell), ...floorCells];

export const entities = [
  ...roomWalls.map((w) => entity(w.id, w.state)),
  entity(PILLAR, pillarState),
  entity(HUMANOID, humanoidState),
  entity(MOUSE, mouseState),
  entity(RUBBLE, rubbleState),
  entity(STAIRS, { ...stairsState, to: DIVE_STAIRS }),
];

export const game = { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'Test area', seed: 332,
  // A game maps each wall material to the pattern every area of it draws it with (docs/resources.md "Materials").
  materialPatterns: { granite: 'setts', oak: 'timber', steel: 'carved', brick: 'brick' } };
export const area = {
  ...{ id: AREA, resourceKind: 'area', version: 3, children: [...entities.map((e) => e.id), ...roomCells.map((c) => c.id)] },
  ...{ name: 'Test room', time: 1042, depth: 1 },
};

const snapshotChange = (id: string, state: Record<string, unknown>): LogChange => ({ id, type: 'entity', op: 'snapshot', version: 1, state });
const areaChange = throwSnapshot.changes[0]!;

// The snapshot holds the room at the start of the throw. The throw's pebble and
// rubble come and go in the entries after it (the live room shows the rubble).
const snapshot: LogEntry = {
  ...throwSnapshot,
  changes: [
    areaChange,
    snapshotChange(PILLAR, pillarState),
    snapshotChange(HUMANOID, humanoidState),
    snapshotChange(MOUSE, mouseState),
    snapshotChange(STAIRS, { ...stairsState, to: DIVE_STAIRS }),
    ...roomWalls.map((w) => snapshotChange(w.id, w.state)),
  ],
};

// After the throw the orbiter walks: the replay stands on the start of a `step`, so its sprite is moving.
const walk: LogEntry = {
  ...{ seq: 26, area: AREA, time: 1063.5, kind: 'action-start', cause: null, root: 26, resource: HUMANOID },
  ...{ draws: [], actionInProgress: { type: 'step', params: { to: { x: 4, y: 2 } }, seq: 26 } },
  changes: [
    snapshotChange(HUMANOID, { ...humanoidState, actionInProgress: { type: 'step', params: { to: { x: 4, y: 2 } }, seq: 26 } }),
  ].map((c) => ({ ...c, op: 'changed' as const, version: 6 })),
};

// A second later the step (a channel) has moved on: speed 1.4, so 1.4 of its 2.0, and the log says where it got to.
const stepAction = { type: 'step', params: { to: { x: 4, y: 2 } }, start: 1063.5, end: 1064.93, timing: 'channel', seq: 26 };
const walkOn: LogEntry = {
  ...{ seq: 27, area: AREA, time: 1064.5, kind: 'action-progress', cause: 26, root: 26, resource: HUMANOID },
  ...{ draws: [], actionInProgress: stepAction },
  result: { from: { x: 2, y: 2 }, at: { x: 3.4, y: 2 }, distance: 1.4, blocked: false },
  changes: [
    snapshotChange(HUMANOID, { ...humanoidState, position: { x: 3.4, y: 2 }, actionInProgress: stepAction }),
  ].map((c) => ({ ...c, op: 'changed' as const, version: 6 })),
};

// Half a second on, something acts upon the orbiter: the mouse's recovery is logged, the step is interrupted where it got to.
const bite: LogEntry = {
  ...{ seq: 28, area: AREA, time: 1065, kind: 'effect', cause: null, root: 28, resource: null, draws: [], changes: [] },
  loggedEffect: { type: 'damage', params: { target: HUMANOID } },
  actedUpon: [
    { resource: HUMANOID, interrupted: true },
    { resource: MOUSE, interrupted: false },
  ],
  result: { hpBefore: 20, hpAfter: 19 },
};
const stoppedAt = { x: 3.65, y: 2 };
const interrupted: LogEntry = {
  ...{ seq: 29, area: AREA, time: 1065, kind: 'action-interrupted', cause: 28, root: 28, resource: HUMANOID },
  ...{ draws: [], actionInProgress: { ...stepAction, end: 1065 } },
  result: { reached: false, to: { x: 4, y: 2 }, stoppedAt },
  changes: [snapshotChange(HUMANOID, { ...humanoidState, position: stoppedAt, hp: 19 })].map((c) => ({ ...c, op: 'changed' as const, version: 7 })),
};

// What world writes on each entry (docs/log.md, "Messages"): the type and level by kind and action.
function withMessage(entry: LogEntry): LogEntry {
  const action = entry.actionInProgress?.type;
  let type = 'event';
  let level = 2;
  if (entry.kind === 'snapshot') [type, level] = ['snapshot', 0];
  else if (entry.kind === 'intent') [type, level] = ['intent', 4];
  else if (entry.loggedEffect?.type === 'damage') [type, level] = ['damage', 7];
  else if (action === 'step') [type, level] = ['movement', 3];
  else if (action === 'wait') [type, level] = ['wait', 1];
  return { ...entry, category: 'game', type, level };
}

export const log: LogEntry[] = [snapshot, ...throwEntries, walk, walkOn, bite, interrupted].map(withMessage);

/** A second game holding only `area`: its game page lists the one area. */
export const SOLO_GAME = 'game:00000000-0000-4000-8000-000000000002';
export const soloGame = { id: SOLO_GAME, resourceKind: 'game', version: 1, children: [AREA], name: 'Solo area' };

// A dive level as world generates it (#311): libs/world-seed `Levels.make(1, new SplittableRandom(311))`, rounded to
// mm. Squares of 0.8 m with rooms and corridors in a 24 x 18 m box; the diver on the stairs up, the stairs down, a mouse.
export const DIVE = 'area:00000000-0000-4000-8000-000000000300';
const diveWalls = wallsOf(10, 10, ([
  [0, 0, 24, 1.6], [0, 1.6, 16.8, 2.4], [19.2, 1.6, 24, 17.6], [0, 2.4, 5.6, 4.8], [8, 2.4, 16.8, 4],
  [13.6, 4, 17.6, 4.8], [18.4, 4, 19.2, 17.6], [0, 4.8, 2.4, 17.6], [4.8, 4.8, 5.6, 6.4], [8, 4.8, 9.6, 6.4],
  [15.2, 4.8, 17.6, 6.4], [4.8, 7.2, 6.4, 10.4], [15.2, 7.2, 18.4, 17.6], [6.4, 8, 9.6, 10.4], [2.4, 8.8, 3.2, 17.6],
  [4, 8.8, 4.8, 12.8], [4.8, 10.4, 5.6, 12.8], [8.8, 10.4, 12, 11.2], [13.6, 10.4, 15.2, 11.2], [8.8, 12, 11.2, 12.8],
  [3.2, 13.6, 11.2, 17.6], [11.2, 14.4, 15.2, 17.6],
] as Box[]).map((box): [string, Box] => ['stone wall', box]));
const diveEntities = [
  ...diveWalls.map((w) => entity(w.id, w.state)),
  entity('entity:00000000-0000-4000-8000-000000000315', { ...humanoidState, name: 'diver', prototype: 'humanoid', position: { x: 6.8, y: 11.6 }, radius: 0.3, controller: { kind: 'service', principal: 'diver' } }),
  entity(DIVE_STAIRS, { ...stairsState, position: { x: 18, y: 2.8 }, to: null }),
  entity('entity:00000000-0000-4000-8000-000000000317', { ...mouseState, position: { x: 13.2, y: 7.6 } }),
];
export const dive = {
  ...{ id: DIVE, resourceKind: 'area', version: 1, children: [...diveEntities.map((e) => e.id), ...diveWalls.map((w) => w.cell.id)] },
  ...{ name: 'Dive level 2', time: 310, depth: 2 },
};
export const diveCells = diveWalls.map((w) => w.cell);
export { diveEntities };

// An arena (#482, #518): the spectator, as `seed/spectator.json` makes it, is a `player` the signed-in user controls, and a mouse. In one area it is the
// spectator's turn, in the other the mouse's.
const spectatorState = { entityKind: 'player', prototype: 'spectator', name: 'spectator', position: { x: 2, y: 2 }, mass: 70000, radius: 0.3, speed: 1, stepReach: 5, vision: 10, overlap: true, damageable: false, actions: ['step', 'wait'], controller: { kind: 'user', sub: USER.id } };
const arenaMouse = { ...mouseState, position: { x: 6, y: 5 }, controller: { kind: 'service', principal: 'microbe' } };
const arenaEntities = (ids: [string, string]) => [entity(ids[0], { ...spectatorState, version: 5 }), entity(ids[1], arenaMouse)];
const arenaArea = (id: string, name: string, children: unknown[], activeEntity: unknown) => ({
  ...{ id, resourceKind: 'area', version: 3, children: (children as { id: string }[]).map((e) => e.id), name, time: 120, depth: 1 },
  activeEntity,
});
export const ARENA_YOURS = 'area:00000000-0000-4000-8000-000000000400';
export const ARENA_OTHER = 'area:00000000-0000-4000-8000-000000000410';
export const arenaYoursEntities = arenaEntities(['entity:00000000-0000-4000-8000-000000000401', 'entity:00000000-0000-4000-8000-000000000402']);
export const arenaOtherEntities = arenaEntities(['entity:00000000-0000-4000-8000-000000000411', 'entity:00000000-0000-4000-8000-000000000412']);
const turn = (e: { id: string; controller?: unknown }) => ({ entity: e.id, controller: e.controller, since: 100 });
export const arenaYours = arenaArea(ARENA_YOURS, 'Arena', arenaYoursEntities, turn(arenaYoursEntities[0]!));
export const arenaOther = arenaArea(ARENA_OTHER, 'Arena (mouse to act)', arenaOtherEntities, turn(arenaOtherEntities[1]!));

// A graveyard (#544): the remains of each creature with a body at each stage (docs/resources.md, "Corpses"),
// a row per creature (fresh, rotten, bones, then more fresh ones for other poses and turns), and a goblin
// standing on a corpse, listed first: the corpse is drawn under it.
export const GRAVEYARD = 'area:00000000-0000-4000-8000-000000000500';
const graveId = (n: number) => `entity:00000000-0000-4000-8000-0000000005${String(n).padStart(2, '0')}`;
/** The rotten goblin corpse, beside the goblin. */
export const ROTTEN_GOBLIN = graveId(2);
type Creature = [of: string, name: string, radius: number];
const remains = (n: number, [of, name, radius]: Creature, stage: string, position: { x: number; y: number }) => {
  const named = { corpse: `${name} corpse`, 'rotten-corpse': `rotten ${name} corpse`, bones: `${name} bones` }[stage];
  return entity(graveId(n), {
    entityKind: 'fixed', prototype: stage, name: named, of, bones: true, position, radius,
    mass: 1000, overlap: true, damageable: false,
  });
};
const STAGES = ['corpse', 'rotten-corpse', 'bones', 'corpse', 'corpse', 'corpse'];
const creatures: Creature[] = [['goblin', 'goblin', 0.25], ['wild-dog', 'wild dog', 0.22], ['mouse', 'mouse', 0.04]];
export const graveyardEntities = [
  entity(graveId(90), { entityKind: 'mob', prototype: 'goblin', name: 'goblin', position: { x: 1, y: 4.5 }, radius: 0.25, mass: 40000, overlap: false, damageable: true, hp: 8 }),
  ...creatures.flatMap((creature, row) =>
    STAGES.map((stage, col) => remains(row * 10 + col + 1, creature, stage, { x: 1 + col * 0.9, y: 4.5 - row * 1.1 }))),
];
export const graveyard = {
  ...{ id: GRAVEYARD, resourceKind: 'area', version: 1, children: graveyardEntities.map((e) => e.id) },
  ...{ name: 'Graveyard', time: 900, depth: 1 },
};
