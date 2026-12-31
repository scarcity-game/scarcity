// The mocked world: one game, one area with a room of entities, and a log. The
// log is the replay fixture of the unit tests (src/replay/throwFixture.ts) with a
// snapshot that holds the whole room, so the live view and the replay agree.
import {
  AREA,
  HERMIT,
  PILLAR,
  RUBBLE,
  throwEntries,
  throwSnapshot,
} from '../src/replay/throwFixture.ts';
import { readFileSync } from 'node:fs';
import { field } from '../src/resources/fields.ts';
import type { LogChange, LogEntry } from '../src/log/types.ts';
import { dressedAs, gameAppearances, lookOfItem } from '../src/sprites/appearanceFixture.ts';

export { AREA, PILLAR, RUBBLE };
export const GAME = 'game:00000000-0000-4000-8000-000000000001';
export const HUMANOID = HERMIT;
export const MOUSE = 'entity:00000000-0000-4000-8000-000000000007';
export const STAIRS = 'entity:00000000-0000-4000-8000-000000000008';

export const USER = {
  id: '6f1c2a9e-1111-4c2e-9a77-000000000001',
  username: 'alice',
  createdAt: '2026-11-09T10:15:30.123456Z',
};

/** `state` with the appearance the game writes on it: its prototype's, or a corpse's creature's (docs/creatures.md, "Appearance"). */
function drawn<T extends Record<string, unknown>>(state: T): T {
  const of = typeof state.of === 'string' ? state.of : state.prototype;
  const appearance = typeof of === 'string' ? gameAppearances[of] : undefined;
  return appearance === undefined || state.appearance !== undefined
    ? state
    : { ...state, appearance };
}

function entity(id: string, fields: Record<string, unknown>) {
  return drawn({ ...{ id, resourceKind: 'entity', version: 1, children: [] }, ...fields });
}

const body = { overlap: false, damageable: true };
const humanoidState = {
  entityKind: 'mob',
  prototype: 'human',
  name: 'hermit',
  position: { x: 2, y: 2 },
  mass: 70,
  radius: 0.25,
  speed: 1.4,
  ...body,
  hp: 20,
};
const mouseState = {
  entityKind: 'mob',
  prototype: 'mouse',
  name: 'mouse',
  position: { x: 7.5, y: 6 },
  mass: 20,
  radius: 0.04,
  speed: 0.5,
  ...body,
  hp: 3,
  behaviour: { kind: 'random' },
};
const pillarState = {
  entityKind: 'fixed',
  prototype: 'statue',
  name: 'statue',
  position: { x: 5, y: 4 },
  mass: 6360000,
  radius: 0.5,
  overlap: false,
  damageable: true,
  hp: 100,
};
const rubbleState = {
  entityKind: 'fixed',
  prototype: 'rubble',
  name: 'rubble',
  position: { x: 3.5, y: 6.5 },
  mass: 40,
  radius: 0.3,
  overlap: true,
};
const stairsState = {
  entityKind: 'fixed',
  prototype: 'stairs-down',
  name: 'stairs down',
  position: { x: 9, y: 1 },
  mass: 1,
  radius: 0.4,
  overlap: true,
};
// The test room's stairs lead to the dungeon area's stairs (an area below); those lead nowhere yet (`to` null).
export const DUNGEON_STAIRS = 'entity:00000000-0000-4000-8000-000000000316';

type Box = [number, number, number, number];

function cellId(ordinal: number): string {
  return `cell:00000000-0000-4000-8000-0000000004${String(ordinal).padStart(2, '0')}`;
}

function rectangle([x0, y0, x1, y1]: Box): { x: number; y: number }[] {
  return [
    { x: x0, y: y0 },
    { x: x1, y: y0 },
    { x: x1, y: y1 },
    { x: x0, y: y1 },
  ];
}

function centre([x0, y0, x1, y1]: Box): { x: number; y: number } {
  return { x: (x0 + x1) / 2, y: (y0 + y1) / 2 };
}
function cell(id: string, kind: string, box: Box, rest?: Record<string, unknown>) {
  return {
    id,
    resourceKind: 'cell',
    version: 1,
    children: [],
    kind,
    polygon: rectangle(box),
    position: centre(box),
    neighbours: [] as unknown[],
    ...(rest ?? {}),
  };
}

/** A wall: a `stone-wall` fixed entity naming its `wall` cell (a rectangle); its position is the centroid. */
function wallState(name: string, box: Box, cell: string, material?: string) {
  return {
    entityKind: 'fixed',
    prototype: 'stone-wall',
    name,
    material: material ?? 'granite',
    mass: 5000000,
    overlap: false,
    damageable: false,
    cell,
    position: centre(box),
  };
}
function wallsOf(
  first: number,
  cellFirst: number,
  walls: Array<[string, Box] | [string, Box, string]>,
) {
  return walls.map(([name, box, material], i) => ({
    id: `entity:00000000-0000-4000-8000-0000000002${String(first + i).padStart(2, '0')}`,
    state: wallState(name, box, cellId(cellFirst + i), material),
    cell: cell(cellId(cellFirst + i), 'wall', box),
  }));
}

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
const [north, south, west, east] = roomWalls.map((wall) => wall.cell.id);
const [floorA, floorB, floorC, floorD] = [20, 21, 22, 23].map((ordinal) => cellId(ordinal));
const floorBoxes: Box[] = [
  [0, 0, 5, 4],
  [5, 0, 10, 4],
  [0, 4, 5, 8],
  [5, 4, 10, 8],
];
function floorOf(index: number, neighbours: Array<Record<string, unknown>>, clearance: number) {
  return cell(cellId(20 + index), 'floor', floorBoxes[index]!, { neighbours, clearance });
}
const floorCells = [
  floorOf(
    0,
    [{ cell: south }, { cell: floorB, width: 4 }, { cell: floorC, width: 5 }, { cell: west }],
    2,
  ),
  floorOf(
    1,
    [{ cell: south }, { cell: east }, { cell: floorD, width: 5 }, { cell: floorA, width: 4 }],
    2,
  ),
  floorOf(
    2,
    [{ cell: floorA, width: 5 }, { cell: floorD, width: 4 }, { cell: north }, { cell: west }],
    2,
  ),
  floorOf(
    3,
    [{ cell: floorB, width: 5 }, { cell: east }, { cell: north }, { cell: floorC, width: 4 }],
    2,
  ),
];
// The west wall's cell, edges from its bottom-left vertex: the south wall, the floor beside it (a real tiling
// would split this edge where the two floor cells meet), the north wall, and the end of the tiling.
roomWalls[2]!.cell.neighbours = [
  { cell: south },
  { cell: floorA },
  { cell: north },
  { cell: null },
];
export const FLOOR_CELL = floorCells[0]!.id;
export const roomCells = [...roomWalls.map((wall) => wall.cell), ...floorCells];

export const entities = [
  ...roomWalls.map((wall) => entity(wall.id, wall.state)),
  entity(PILLAR, pillarState),
  entity(HUMANOID, humanoidState),
  entity(MOUSE, mouseState),
  entity(RUBBLE, rubbleState),
  entity(STAIRS, { ...stairsState, to: DUNGEON_STAIRS }),
];

export const game = {
  id: GAME,
  resourceKind: 'game',
  version: 2,
  children: [AREA],
  name: 'Test area',
  seed: 332,
  status: 'open',
  // A game maps each wall material to the pattern every area of it draws it with (docs/areas.md "Materials").
  materialPatterns: { granite: 'setts', oak: 'timber', steel: 'carved', brick: 'brick' },
};
export const area = {
  ...{
    id: AREA,
    resourceKind: 'area',
    version: 3,
    children: [...entities.map((member) => member.id), ...roomCells.map((roomCell) => roomCell.id)],
  },
  ...{ name: 'Test room', time: 1042, depth: 1 },
};

function snapshotChange(id: string, state: Record<string, unknown>): LogChange {
  return { id, type: 'entity', op: 'snapshot', version: 1, state };
}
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
    snapshotChange(STAIRS, { ...stairsState, to: DUNGEON_STAIRS }),
    ...roomWalls.map((wall) => snapshotChange(wall.id, wall.state)),
  ],
};

// After the throw the hermit walks: the replay stands on the start of a `step`, so its sprite is moving.
const walk: LogEntry = {
  ...{
    seq: 26,
    area: AREA,
    time: 1063.5,
    kind: 'action-start',
    cause: null,
    root: 26,
    resource: HUMANOID,
  },
  ...{ draws: [], actionInProgress: { type: 'step', params: { to: { x: 4, y: 2 } }, seq: 26 } },
  changes: [
    snapshotChange(HUMANOID, {
      ...humanoidState,
      actionInProgress: { type: 'step', params: { to: { x: 4, y: 2 } }, seq: 26 },
    }),
  ].map((change) => ({ ...change, op: 'changed' as const, version: 6 })),
};

// A second later the step (a channel) has moved on: speed 1.4, so 1.4 of its 2.0, and the log says where it got to.
const stepAction = {
  type: 'step',
  params: { to: { x: 4, y: 2 } },
  start: 1063.5,
  end: 1064.93,
  timing: 'channel',
  seq: 26,
};
const walkOn: LogEntry = {
  ...{
    seq: 27,
    area: AREA,
    time: 1064.5,
    kind: 'action-progress',
    cause: 26,
    root: 26,
    resource: HUMANOID,
  },
  ...{ draws: [], actionInProgress: stepAction },
  result: { from: { x: 2, y: 2 }, at: { x: 3.4, y: 2 }, distance: 1.4, blocked: false },
  changes: [
    snapshotChange(HUMANOID, {
      ...humanoidState,
      position: { x: 3.4, y: 2 },
      actionInProgress: stepAction,
    }),
  ].map((change) => ({ ...change, op: 'changed' as const, version: 6 })),
};

// Half a second on, something acts upon the hermit: the mouse's recovery is logged, the step is interrupted where it got to.
const bite: LogEntry = {
  ...{
    seq: 28,
    area: AREA,
    time: 1065,
    kind: 'effect',
    cause: null,
    root: 28,
    resource: null,
    draws: [],
    changes: [],
  },
  loggedEffect: { type: 'damage', params: { target: HUMANOID } },
  actedUpon: [
    { resource: HUMANOID, interrupted: true },
    { resource: MOUSE, interrupted: false },
  ],
  result: { hpBefore: 20, hpAfter: 19 },
};
const stoppedAt = { x: 3.65, y: 2 };
const interrupted: LogEntry = {
  ...{
    seq: 29,
    area: AREA,
    time: 1065,
    kind: 'action-interrupted',
    cause: 28,
    root: 28,
    resource: HUMANOID,
  },
  ...{ draws: [], actionInProgress: { ...stepAction, end: 1065 } },
  result: { reached: false, to: { x: 4, y: 2 }, stoppedAt },
  changes: [snapshotChange(HUMANOID, { ...humanoidState, position: stoppedAt, hp: 19 })].map(
    (change) => ({ ...change, op: 'changed' as const, version: 7 }),
  ),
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
  const changes = entry.changes.map((change) =>
    change.state ? { ...change, state: drawn(change.state) } : change,
  );
  return { ...entry, changes, category: 'game', type, level };
}

export const log: LogEntry[] = [snapshot, ...throwEntries, walk, walkOn, bite, interrupted].map(
  (entry) => withMessage(entry),
);

/** A second game holding only `area`: its game page lists the one area. */
export const SOLO_GAME = 'game:00000000-0000-4000-8000-000000000002';
// The signed-in user made it, so its page offers them "Abandon game" (#572).
export const soloGame = {
  id: SOLO_GAME,
  resourceKind: 'game',
  version: 1,
  children: [AREA],
  name: 'Solo area',
  status: 'open',
  owner: { sub: USER.id, username: USER.username },
};
/** Someone else's descent, abandoned: the games list shows a closed game and its owner. */
export const bobsGame = {
  id: 'game:00000000-0000-4000-8000-000000000003',
  resourceKind: 'game',
  version: 4,
  children: [AREA],
  name: 'Descent',
  status: 'closed',
  statusAt: '2026-11-28T18:00:00Z',
  closedBecause: 'abandoned',
  owner: { sub: '0d6f0c1e-2222-4c2e-9a77-000000000002', username: 'bob' },
};

// A dungeon area as world generates it (#311): libs/world-seed `GeneratedAreas.make(1, new SplittableRandom(311))`, rounded to
// mm. Squares of 0.8 m with rooms and corridors in a 24 x 18 m box; the hermit on the stairs up, the stairs down, a mouse.
export const DUNGEON = 'area:00000000-0000-4000-8000-000000000300';
const dungeonWalls = wallsOf(
  10,
  10,
  (
    [
      [0, 0, 24, 1.6],
      [0, 1.6, 16.8, 2.4],
      [19.2, 1.6, 24, 17.6],
      [0, 2.4, 5.6, 4.8],
      [8, 2.4, 16.8, 4],
      [13.6, 4, 17.6, 4.8],
      [18.4, 4, 19.2, 17.6],
      [0, 4.8, 2.4, 17.6],
      [4.8, 4.8, 5.6, 6.4],
      [8, 4.8, 9.6, 6.4],
      [15.2, 4.8, 17.6, 6.4],
      [4.8, 7.2, 6.4, 10.4],
      [15.2, 7.2, 18.4, 17.6],
      [6.4, 8, 9.6, 10.4],
      [2.4, 8.8, 3.2, 17.6],
      [4, 8.8, 4.8, 12.8],
      [4.8, 10.4, 5.6, 12.8],
      [8.8, 10.4, 12, 11.2],
      [13.6, 10.4, 15.2, 11.2],
      [8.8, 12, 11.2, 12.8],
      [3.2, 13.6, 11.2, 17.6],
      [11.2, 14.4, 15.2, 17.6],
    ] as Box[]
  ).map((box): [string, Box] => ['stone wall', box]),
);
const dungeonEntities = [
  ...dungeonWalls.map((wall) => entity(wall.id, wall.state)),
  entity('entity:00000000-0000-4000-8000-000000000315', {
    ...humanoidState,
    name: 'hermit',
    prototype: 'humanoid',
    position: { x: 6.8, y: 11.6 },
    radius: 0.3,
    controller: { kind: 'service', principal: 'hermit' },
  }),
  entity(DUNGEON_STAIRS, { ...stairsState, position: { x: 18, y: 2.8 }, to: null }),
  entity('entity:00000000-0000-4000-8000-000000000317', {
    ...mouseState,
    position: { x: 13.2, y: 7.6 },
  }),
];
export const dungeon = {
  ...{
    id: DUNGEON,
    resourceKind: 'area',
    version: 1,
    children: [
      ...dungeonEntities.map((member) => member.id),
      ...dungeonWalls.map((wall) => wall.cell.id),
    ],
  },
  ...{ name: 'Dungeon 3', time: 310, depth: 2 },
};
export const dungeonCells = dungeonWalls.map((wall) => wall.cell);
export { dungeonEntities };

// A vault (#482, #518, #1487): the user's character, a human fighter adventurer as character generation makes it, is a `player` the signed-in user
// controls, wearing its kit, and a mouse. In one area it is the player's turn, in the other the mouse's.
const PLAYER_SLOTS = [
  'hand.main',
  'hand.off',
  'head',
  'neck',
  'body',
  'cloak',
  'bracelet',
  'ring',
  'boots',
];
const KIT = ['short-sword', 'buckler', 'leather-cap', 'leather-armour', 'leather-boots'];
const playerState = {
  ...{
    entityKind: 'player',
    name: 'alice',
    characterClass: 'fighter',
    background: 'adventurer',
    position: { x: 2, y: 2 },
  },
  ...{
    mass: 71200,
    radius: 0.28,
    speed: 1,
    stepReach: 5,
    vision: 10,
    overlap: false,
    damageable: true,
    hp: 12,
    maxHp: 12,
  },
  ...{
    level: 1,
    strength: 4.1,
    dexterity: 3.9,
    intelligence: 4.0,
    attributeGains: { strength: 0.1, dexterity: 0.1, intelligence: 0.1 },
  },
  ...{
    skills: { swords: 1.0, armour: 0, shields: 0 },
    aptitudes: { armour: 1.4, shields: 1.4, swords: 1.3, dodging: 0.9 },
  },
  ...{
    actions: ['step', 'wait', 'strike', 'pick-up', 'drop', 'equip', 'unequip', 'train'],
    category: 'humanoid',
    slots: PLAYER_SLOTS,
  },
  ...{ controller: { kind: 'user', sub: USER.id } },
  ...dressedAs('human', KIT),
};
const vaultMouse = {
  ...mouseState,
  position: { x: 6, y: 5 },
  controller: { kind: 'service', principal: 'microbe' },
};
// Items (#520, #1487): the player wears its kit (the short sword wielded); a stash 0.8 m east holds a cloak and an amulet from the rack.
type FixtureItem = { id: string } & Record<string, unknown>;
function item(id: string, name: string, state: Record<string, unknown>): FixtureItem {
  return {
    id,
    resourceKind: 'item',
    version: 1,
    children: [],
    prototype: name.replace(' ', '-'),
    look: lookOfItem(name.replace(' ', '-')),
    name,
    measure: 'unique',
    ...state,
  };
}
interface VaultItems {
  carried: FixtureItem[];
  stashed: FixtureItem[];
}
function heldInHands(id: (index: number) => string): FixtureItem[] {
  return [
    item(id(1), 'short sword', {
      ...{ mass: 1200, slots: ['hand.main'], equipped: true },
      weapon: {
        ...{ skill: 'swords', damage: 2.3147, accuracy: 1.05, reach: 0.6, strikeTime: 1 },
        damageTypes: { slashing: 0.7, piercing: 0.3, bludgeoning: 0 },
        ...{ finesse: 0.5, procs: { crit: 0.0512 } },
      },
    }),
    item(id(2), 'buckler', {
      ...{ mass: 1500, slots: ['hand.off'], equipped: true },
      armour: { protection: { slashing: 3, piercing: 3, bludgeoning: 4 }, coverage: 0.15 },
      shield: { evasion: 0.3 },
    }),
  ];
}
function wornOnBody(id: (index: number) => string): FixtureItem[] {
  return [
    item(id(5), 'leather cap', {
      ...{ mass: 300, slots: ['head'], equipped: true },
      armour: { protection: { slashing: 2, piercing: 1.5, bludgeoning: 3 }, coverage: 0.1 },
    }),
    item(id(6), 'leather armour', {
      ...{ mass: 6000, slots: ['body'], equipped: true },
      armour: { protection: { slashing: 3, piercing: 2, bludgeoning: 4 }, coverage: 0.6 },
    }),
    item(id(7), 'leather boots', {
      ...{ mass: 900, slots: ['boots'], equipped: true },
      armour: { protection: { slashing: 2, piercing: 1.5, bludgeoning: 2.5 }, coverage: 0.1 },
    }),
  ];
}
function rackedItems(id: (index: number) => string): FixtureItem[] {
  return [
    item(id(3), 'cloak', {
      ...{ mass: 1100, slots: ['cloak'] },
      armour: { protection: { slashing: 0.5, piercing: 0.3, bludgeoning: 1 }, coverage: 0.3 },
    }),
    item(id(4), 'amulet', { mass: 50, slots: ['neck'] }),
  ];
}
function vaultItems(serial: number): VaultItems {
  function itemId(index: number) {
    return `item:00000000-0000-4000-8000-00000000${serial}0${index}`;
  }
  return { carried: [...heldInHands(itemId), ...wornOnBody(itemId)], stashed: rackedItems(itemId) };
}
function vaultEntities(ids: [string, string], stashId: string, held: VaultItems) {
  return [
    entity(ids[0], {
      ...playerState,
      version: 5,
      children: held.carried.map((carried) => carried.id),
    }),
    entity(ids[1], vaultMouse),
    entity(stashId, {
      entityKind: 'npc',
      prototype: 'stash',
      name: 'stash',
      position: { x: 2.8, y: 2 },
      radius: 0.2,
      children: held.stashed.map((stashed) => stashed.id),
    }),
  ];
}
/** The enchantments of what the player of the vault has: a sword's, a ring's and an amulet's. */
const CLEAVING = {
  ...{ name: 'cleaving', level: 3, changes: {} },
  charges: { use: 'cleave', amount: { flat: 3, share: 0 }, refill: 20 },
};
const REGENERATION = {
  ...{ name: 'regeneration', level: 2, changes: {} },
  mending: { flat: 0, share: 0.01 },
};
const SWING_BACK = {
  ...{ name: 'swing-back', level: 1, changes: {} },
  charges: { use: 'swing-back', amount: { flat: 1, share: 0 }, refill: 60 },
};
const plainItems = vaultItems(41);
const [plainSword, ...plainRest] = plainItems.carried;
const sword = {
  ...plainSword!,
  ...{ name: 'fine short sword of cleaving (3)', quality: 'fine', enchantment: CLEAVING },
};
const ring = item('item:00000000-0000-4000-8000-000000004108', 'copper ring', {
  ...{ name: 'copper ring of regeneration (2)', mass: 5, slots: ['ring'], equipped: true },
  enchantment: REGENERATION,
});
/** Carried, not worn: what the Equipment window offers instead. */
const greatsword = item('item:00000000-0000-4000-8000-000000004109', 'greatsword', {
  ...{ mass: 3200, slots: ['hand.main', 'hand.off'] },
});
const plate = item('item:00000000-0000-4000-8000-000000004110', 'plate armour', {
  ...{ mass: 20000, slots: ['body'] },
});
export const vaultYoursItems: VaultItems = {
  carried: [sword, ...plainRest, ring, greatsword, plate],
  stashed: plainItems.stashed.map((each) =>
    each.prototype === 'amulet'
      ? { ...each, name: 'amulet of swing back (1)', enchantment: SWING_BACK }
      : each,
  ),
};
/** At game time 120 the sword has one of its three cleaves back. */
const vaultEnchantments = [
  { item: sword.id, enchantment: CLEAVING, charge: { share: 0, at: 112 } },
  { item: ring.id, enchantment: REGENERATION },
];
export const vaultOtherItems = vaultItems(42);
function vaultArea(id: string, name: string, children: unknown[], activeEntity: unknown) {
  return {
    ...{
      id,
      resourceKind: 'area',
      version: 3,
      children: (children as { id: string }[]).map((child) => child.id),
      name,
      time: 120,
      depth: 1,
    },
    activeEntity,
  };
}
export const VAULT_YOURS = 'area:00000000-0000-4000-8000-000000000400';
export const VAULT_OTHER = 'area:00000000-0000-4000-8000-000000000410';
const plainVault = vaultEntities(
  ['entity:00000000-0000-4000-8000-000000000401', 'entity:00000000-0000-4000-8000-000000000402'],
  'entity:00000000-0000-4000-8000-000000000403',
  vaultYoursItems,
);
export const vaultYoursEntities = plainVault.map((each, index) =>
  index === 0 ? { ...each, enchantments: vaultEnchantments } : each,
);
export const vaultOtherEntities = vaultEntities(
  ['entity:00000000-0000-4000-8000-000000000411', 'entity:00000000-0000-4000-8000-000000000412'],
  'entity:00000000-0000-4000-8000-000000000413',
  vaultOtherItems,
);
function turn(actor: { id: string; controller?: unknown }) {
  return { entity: actor.id, controller: actor.controller, since: 100 };
}
export const vaultYours = vaultArea(
  VAULT_YOURS,
  'Vault',
  vaultYoursEntities,
  turn(vaultYoursEntities[0]!),
);
export const vaultOther = vaultArea(
  VAULT_OTHER,
  'Vault (mouse to act)',
  vaultOtherEntities,
  turn(vaultOtherEntities[1]!),
);

// A descent's floor (#1509): the player's turn beside the stairs down, a goblin and a giant rat within its sword's reach.
export const DESCENT = 'area:00000000-0000-4000-8000-000000000800';
export const DESCENT_GOBLIN = 'entity:00000000-0000-4000-8000-000000000802';
export const DESCENT_GIANT = 'entity:00000000-0000-4000-8000-000000000805';
/** A rat killed on that floor, and the corpse it left. */
const DEAD_RAT = 'entity:00000000-0000-4000-8000-000000000807';
export const RAT_CORPSE = 'entity:00000000-0000-4000-8000-000000000806';
export const DESCENT_PLAYER = 'entity:00000000-0000-4000-8000-000000000801';
function mobAt(
  id: string,
  name: string,
  position: { x: number; y: number },
  keys: Record<string, unknown>,
) {
  return entity(id, {
    entityKind: 'mob',
    prototype: name.replace(' ', '-'),
    name,
    position,
    mass: 9000,
    overlap: false,
    damageable: true,
    ...keys,
  });
}
export const DESCENT_DAGGER = 'item:00000000-0000-4000-8000-000000000809';
function potion(id: string, of: string, count: number, draught: Record<string, unknown>) {
  return item(id, `potion of ${of}`, { measure: 'count', count, mass: 201.37 * count, draught });
}
/** What the player carries: a sword it can't throw, pebbles and a dagger it can, and potions. */
export const descentItems = [
  item('item:00000000-0000-4000-8000-000000000808', 'short sword', {
    mass: 1200,
    weapon: { skill: 'swords', procs: { crit: 0.0312 } },
    slots: ['hand.main'],
    equipped: true,
  }),
  item('item:00000000-0000-4000-8000-00000000080a', 'pebble', {
    measure: 'count',
    count: 7,
    mass: 214,
    throwable: true,
  }),
  item(DESCENT_DAGGER, 'dagger', {
    ...{ mass: 450, slots: ['hand.main'], throwable: true },
    weapon: { skill: 'daggers', procs: { crit: 0.0527 } },
  }),
  potion('item:00000000-0000-4000-8000-00000000080b', 'healing (2)', 2, {
    effect: 'heal',
    amount: { flat: 10, share: 0.2 },
    effectTemplate: {
      name: 'healing',
      changes: {},
      mending: { flat: 0.5, share: 0 },
      span: { until: 30 },
    },
  }),
  potion('item:00000000-0000-4000-8000-00000000080c', 'cleaving (3)', 1, {
    effect: 'affect',
    effectTemplate: {
      name: 'cleaving',
      level: 3,
      changes: {},
      supply: { use: 'cleave', amount: { flat: 3, share: 0 } },
      span: { until: 60 },
    },
  }),
  potion('item:00000000-0000-4000-8000-00000000080d', 'berserk rage', 1, {
    effect: 'affect',
    effectTemplate: {
      name: 'berserk-rage',
      changes: { speed: 2.5, strength: 2 },
      span: { until: 30, renews: 30, most: 90 },
    },
  }),
];
/** Two stashes: one in reach with two things in it, and one farther off with a single stack. */
const DESCENT_STASH = 'entity:00000000-0000-4000-8000-000000000820';
const DESCENT_DARTS = 'entity:00000000-0000-4000-8000-000000000821';
export const descentFinds: Record<string, FixtureItem[]> = {
  [DESCENT_STASH]: [
    item('item:00000000-0000-4000-8000-000000000822', 'leather cap', {
      mass: 300,
      slots: ['head'],
    }),
    item('item:00000000-0000-4000-8000-000000000823', 'hand axe', {
      mass: 900,
      slots: ['hand.main'],
    }),
  ],
  [DESCENT_DARTS]: [
    item('item:00000000-0000-4000-8000-000000000824', 'dart', {
      ...{ measure: 'count', count: 6, mass: 180, throwable: true },
    }),
  ],
};
function stashAt(id: string, position: { x: number; y: number }) {
  const children = descentFinds[id]!.map((held) => held.id);
  return entity(id, {
    ...{ entityKind: 'fixed', prototype: 'stash', name: 'stash', radius: 0.1 },
    ...{ damageable: false, position, children },
  });
}
export const descentEntities = [
  entity(DESCENT_PLAYER, {
    ...playerState,
    position: { x: 4, y: 3 },
    hp: 7.3,
    maxHp: 10.5,
    version: 5,
    level: 2.31,
    skillPoints: 2,
    skills: { swords: 1.04, armour: 0, shields: 0, dodging: 0, toughness: 0, listening: 0 },
    aptitudes: { toughness: 1.2, armour: 1.1, shields: 1.1, throwing: 0.9, unarmed: 0.9 },
    actions: [
      'step',
      'rest',
      'wait',
      'strike',
      'throw',
      'pick-up',
      'drop',
      'equip',
      'unequip',
      'train',
      'traverse',
      'yell',
    ],
    children: descentItems.map((held) => held.id),
    wielding: { weapon: { skill: 'swords', reach: 0.9 }, mass: 1200 },
  }),
  mobAt(
    DESCENT_GOBLIN,
    'goblin',
    { x: 5.1, y: 3.4 },
    {
      radius: 0.2,
      hp: 2.8,
      maxHp: 7,
      level: 2.1,
      strength: 2.6,
      dexterity: 5.2,
      intelligence: 1.4,
      speed: 1.3,
      faction: 'goblins',
      actions: ['step', 'wait', 'strike', 'traverse', 'yell'],
      actionInProgress: {
        type: 'strike',
        params: { target: DESCENT_PLAYER },
        start: 3724.4,
        end: 3725.6,
        timing: 'start',
      },
      ...dressedAs('goblin', []),
    },
  ),
  mobAt(
    DESCENT_GIANT,
    'hill giant',
    { x: 8.6, y: 5.6 },
    {
      radius: 0.85,
      hp: 21,
      maxHp: 44,
      level: 6.4,
      speed: 1.1,
      faction: 'giants',
      ...dressedAs('hill-giant', []),
    },
  ),
  entity(RAT_CORPSE, {
    ...dressedAs('giant-rat', []),
    entityKind: 'fixed',
    prototype: 'corpse',
    name: 'giant rat corpse',
    of: 'giant-rat',
    bones: true,
    position: { x: 2.6, y: 2.4 },
    radius: 0.15,
    mass: 900,
    overlap: true,
    damageable: false,
  }),
  mobAt(
    'entity:00000000-0000-4000-8000-000000000803',
    'giant rat',
    { x: 4.3, y: 1.9 },
    { radius: 0.15, hp: 3, maxHp: 3, ...dressedAs('giant-rat', []) },
  ),
  entity('entity:00000000-0000-4000-8000-000000000804', {
    entityKind: 'fixed',
    prototype: 'stairs-down',
    name: 'stairs down',
    leadsTo: 'Dungeon 3',
    position: { x: 3.4, y: 3.5 },
    radius: 0.4,
    mass: 1,
    overlap: true,
    damageable: false,
  }),
  stashAt(DESCENT_STASH, { x: 3.4, y: 3.5 }),
  stashAt(DESCENT_DARTS, { x: 2.2, y: 5.4 }),
];
export const descent = {
  ...vaultArea(DESCENT, 'Dungeon 2', descentEntities, turn(descentEntities[0]!)),
  depth: 2,
  time: 3725,
};
const FIGHT_TAGS: Record<string, [type: string, level: number]> = {
  'melee-attack': ['attack', 7],
  damage: ['damage', 7],
  die: ['death', 6],
  experience: ['experience', 6],
};
function gaussian(what: string, mean: number, sd: number, value: number) {
  return { for: what, dist: 'gaussian', mean, sd, value };
}
/** The draw of whether a hit is a crit, by its `chance`. */
function critDraw(chance: number, uniform: number) {
  return { for: 'crit', dist: 'bernoulli', p: chance, u: uniform, value: uniform < chance };
}
/** The draw of a blow of alice's that came out as `value`. */
function damageDraw(mode: number, value: number) {
  return {
    ...{ for: 'damage', dist: 'split-gaussian', mode },
    ...{ left: 0.071 * mode, right: 0.141 * mode, value },
  };
}
/** Where everything stood when the log began, the rat alive. */
const descentStart = [
  ...descentEntities.filter((each) => each.id !== RAT_CORPSE),
  mobAt(
    DEAD_RAT,
    'giant rat',
    { x: 2.6, y: 2.4 },
    { radius: 0.15, hp: 2.1, maxHp: 3, ...dressedAs('giant-rat', []) },
  ),
];
/** The end of a fight on that floor: the player kills a rat, and trades blows with the goblin. */
export const descentLog: LogEntry[] = [
  {
    time: 3718,
    kind: 'snapshot',
    changes: descentStart.map(({ id, ...state }) => ({
      id,
      type: 'entity',
      op: 'snapshot',
      state,
    })),
    type: 'snapshot',
    level: 0,
  },
  {
    time: 3719,
    kind: 'action-start',
    resource: DESCENT_PLAYER,
    actionInProgress: { type: 'strike', params: { target: DEAD_RAT } },
    type: 'attack',
    level: 7,
  },
  {
    time: 3719,
    loggedEffect: { type: 'melee-attack', params: { source: DESCENT_PLAYER, target: DEAD_RAT } },
    result: { hit: true },
    draws: [gaussian('hit', 0.21, 0.7, 0.58)],
  },
  {
    time: 3719,
    loggedEffect: { type: 'damage', params: { target: DEAD_RAT } },
    result: { hpBefore: 2.1, hpAfter: 0, taken: 2.1 },
    draws: [damageDraw(4.2, 4.37)],
    changes: [],
  },
  {
    time: 3719,
    loggedEffect: { type: 'die', params: { target: DEAD_RAT } },
    result: { corpse: RAT_CORPSE, lasts: 210 },
    changes: [{ id: DEAD_RAT, type: 'entity', op: 'destroyed' }],
  },
  {
    time: 3719,
    loggedEffect: { type: 'experience', params: { dead: DEAD_RAT } },
    result: {
      dead: DEAD_RAT,
      recipients: [{ entity: DESCENT_PLAYER, levelBefore: 2.27, levelAfter: 2.31 }],
    },
  },
  {
    time: 3720.1,
    kind: 'action-end',
    resource: DESCENT_PLAYER,
    actionInProgress: { type: 'strike', params: { target: DEAD_RAT } },
    type: 'attack',
    level: 1,
  },
  {
    time: 3722.3,
    loggedEffect: {
      type: 'raise-skill',
      params: { entity: DESCENT_PLAYER, skill: 'swords', points: 1 },
    },
    result: {
      entity: DESCENT_PLAYER,
      skill: 'swords',
      points: 1,
      aptitude: 1.04,
      level: 1.04,
      skillPoints: 2,
    },
    type: 'skill',
    level: 8,
  },
  {
    time: 3722.3,
    kind: 'action-start',
    resource: DESCENT_PLAYER,
    actionInProgress: { type: 'strike', params: { target: DESCENT_GOBLIN } },
    type: 'attack',
    level: 7,
  },
  {
    time: 3722.3,
    loggedEffect: {
      type: 'melee-attack',
      params: { source: DESCENT_PLAYER, target: DESCENT_GOBLIN },
    },
    result: { hit: true, procs: ['crit'] },
    draws: [gaussian('hit', 0.13, 0.7, 0.82), critDraw(0.0312, 0.0174)],
  },
  {
    time: 3722.3,
    loggedEffect: { type: 'damage', params: { target: DESCENT_GOBLIN } },
    result: { hpBefore: 7, hpAfter: 2.8, taken: 4.2 },
    draws: [damageDraw(6.15, 6.3)],
  },
  {
    time: 3722.3,
    loggedEffect: {
      type: 'discover-skill',
      params: { entity: DESCENT_GOBLIN, skill: 'toughness' },
    },
    result: { entity: DESCENT_GOBLIN, skill: 'toughness' },
    type: 'skill',
    level: 4,
  },
  {
    time: 3724.4,
    kind: 'action-start',
    resource: DESCENT_GOBLIN,
    actionInProgress: { type: 'strike', params: { target: DESCENT_PLAYER } },
    type: 'attack',
    level: 7,
  },
  {
    time: 3724.4,
    loggedEffect: {
      type: 'melee-attack',
      params: { source: DESCENT_GOBLIN, target: DESCENT_PLAYER },
    },
    result: { hit: false },
    draws: [gaussian('hit', -0.31, 0.7, -0.42)],
  },
].map((part, i): LogEntry => {
  const [type, level] = FIGHT_TAGS[part.loggedEffect?.type ?? ''] ?? [part.type, part.level];
  return {
    seq: i + 1,
    area: DESCENT,
    kind: 'effect',
    cause: null,
    root: 1,
    resource: null,
    draws: [],
    changes: [],
    category: 'game',
    ...part,
    type,
    level,
  };
});
/** A game whose character died on that floor. */
export const DEAD_GAME = 'game:00000000-0000-4000-8000-000000000008';
export const deadGame = {
  ...{
    id: DEAD_GAME,
    resourceKind: 'game',
    version: 9,
    children: [DESCENT],
    name: 'Descent',
    status: 'closed',
    statusAt: '2026-12-24T18:00:00.123Z',
    closedBecause: 'died',
  },
  owner: { sub: USER.id, username: USER.username },
  result: {
    ...{
      character: 'alice',
      race: 'human',
      characterClass: 'fighter',
      background: 'adventurer',
      depth: 2,
      level: 2.61,
      kills: 14,
    },
    ...{ killedBy: { prototype: 'goblin', name: 'goblin' }, time: 3725 },
  },
};
/** The same, won: its character holds the prize. */
export const WON_GAME = 'game:00000000-0000-4000-8000-00000000000a';
export const wonGame = {
  ...deadGame,
  id: WON_GAME,
  closedBecause: 'won',
  result: {
    ...deadGame.result,
    depth: 16,
    level: 38.51,
    kills: 412,
    killedBy: undefined,
    time: 98_765,
  },
};
/** The same once archived. */
export const ARCHIVED_GAME = 'game:00000000-0000-4000-8000-000000000009';
export const archivedGame = {
  ...deadGame,
  id: ARCHIVED_GAME,
  version: 11,
  children: [],
  status: 'archived',
};

const HEROES = [
  'alice',
  'Brak',
  'Mossbeard the Unlikely',
  'Ysolde',
  'Tam',
  "K'rrg",
  'Old Nan',
  'Wick',
];
const KILLERS = ['goblin', 'giant', 'jackal', 'kobold', undefined];
/** Two pages of scores, already in order; every fourth is the user's own. */
export const scores = Array.from({ length: 73 }, (_, i) => {
  const killer = KILLERS[i % KILLERS.length];
  return {
    game: `game:00000000-0000-4000-8000-${String(1000 + i).padStart(12, '0')}`,
    owner:
      i % 4 === 2
        ? deadGame.owner
        : {
            sub: `other-${i % 3}`,
            username: ['bob', 'carol', 'dungeoneer-with-a-long-name'][i % 3],
          },
    result: {
      ...{
        character: HEROES[i % HEROES.length],
        race: 'human',
        characterClass: 'fighter',
        background: 'adventurer',
      },
      ...{
        depth: Math.floor((73 - i) / 9),
        level: 1 + (73 - i) * 0.087654321,
        kills: 80 - i,
        time: 420.123 + (73 - i) * 151.7,
      },
      ...(killer === undefined ? {} : { killedBy: { prototype: killer, name: killer } }),
    },
    won: i < 2,
    endedAt: new Date(Date.UTC(2026, 11, 24, 18) - i * 7_654_321).toISOString(),
  };
});

// A graveyard (#544): the remains of each creature with a body at each stage (docs/creatures.md, "Corpses"),
// a row per creature (fresh, rotten, bones, then more fresh ones for other poses and turns), and a goblin
// standing on a corpse, listed first: the corpse is drawn under it.
export const GRAVEYARD = 'area:00000000-0000-4000-8000-000000000500';
function graveId(ordinal: number): string {
  return `entity:00000000-0000-4000-8000-0000000005${String(ordinal).padStart(2, '0')}`;
}
/** The rotten goblin corpse, beside the goblin. */
export const ROTTEN_GOBLIN = graveId(2);
type Creature = [of: string, name: string, radius: number];
function remains(
  ordinal: number,
  [of, name, radius]: Creature,
  stage: string,
  position: { x: number; y: number },
) {
  const named = {
    corpse: `${name} corpse`,
    'rotten-corpse': `rotten ${name} corpse`,
    bones: `${name} bones`,
  }[stage];
  return entity(graveId(ordinal), {
    entityKind: 'fixed',
    prototype: stage,
    name: named,
    of,
    bones: true,
    position,
    radius,
    mass: 1000,
    overlap: true,
    damageable: false,
  });
}
const STAGES = ['corpse', 'rotten-corpse', 'bones', 'corpse', 'corpse', 'corpse'];
const creatures: Creature[] = [
  ['goblin', 'goblin', 0.25],
  ['wild-dog', 'wild dog', 0.22],
  ['mouse', 'mouse', 0.04],
];
export const graveyardEntities = [
  entity(graveId(90), {
    entityKind: 'mob',
    prototype: 'goblin',
    name: 'goblin',
    position: { x: 1, y: 4.5 },
    radius: 0.25,
    mass: 40000,
    overlap: false,
    damageable: true,
    hp: 8,
  }),
  ...creatures.flatMap((creature, row) =>
    STAGES.map((stage, col) =>
      remains(row * 10 + col + 1, creature, stage, { x: 1 + col * 0.9, y: 4.5 - row * 1.1 }),
    ),
  ),
];
export const graveyard = {
  ...{
    id: GRAVEYARD,
    resourceKind: 'area',
    version: 1,
    children: graveyardEntities.map((member) => member.id),
  },
  ...{ name: 'Graveyard', time: 900, depth: 1 },
};

// A battlefield (#544): blood of a fight (docs/creatures.md, "Stains") in a walled room. A fresh fight by the east
// wall: a goblin struck a wild dog many times, the blood flew away from the blows, some onto the wall; an old fight
// in the west, only stains and dried blood round a rotten corpse; blue and green blood; the goblin stands on blood.
export const BATTLEFIELD = 'area:00000000-0000-4000-8000-000000000600';
function fieldId(ordinal: number): string {
  return `entity:00000000-0000-4000-8000-000000000${String(600 + ordinal)}`;
}
const fieldWalls = wallsOf(40, 40, [
  ['north wall', [-0.3, 4, 6.3, 4.3]],
  ['south wall', [-0.3, -0.3, 6.3, 0]],
  ['west wall', [-0.3, 0, 0, 4]],
  ['east wall', [6, 0, 6.3, 4]],
]);
const EAST_FACE = 6;
/** A seeded random source (mulberry32), so the screenshots stay the same. */
function seeded(seed: number) {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let mixed = Math.imul(state ^ (state >>> 15), state | 1);
    mixed ^= mixed + Math.imul(mixed ^ (mixed >>> 7), mixed | 61);
    return ((mixed ^ (mixed >>> 14)) >>> 0) / 4294967296;
  };
}
type Fight = {
  from: { x: number; y: number };
  at: { x: number; y: number };
  spread: number;
  stages: string[];
  bloodColor: string;
  reach?: number;
};
/** Where one drop of a blow along `line` comes down: on the east wall when it flies that far. */
function landing(
  { at, line, spread, far }: { at: Fight['at']; line: number; spread: number; far: number },
  rng: () => number,
) {
  const direction = line + (rng() - 0.5) * 2 * spread;
  const reach = 0.2 + rng() * far;
  const position = { x: at.x + Math.cos(direction) * reach, y: at.y + Math.sin(direction) * reach };
  if (position.x <= EAST_FACE) return { direction, position, on: undefined };
  const distance = (EAST_FACE - at.x) / Math.cos(direction);
  return {
    direction,
    position: { x: EAST_FACE, y: at.y + Math.sin(direction) * distance },
    on: fieldWalls[3]!.id,
  };
}
let stainNo = 0;
/** Blood of `fight`: one stain per stage listed, flown from the blow through the target, onto the east wall when it reaches it. */
function bloodOf(
  { from, at, spread, stages, bloodColor, reach: far = 0.7 }: Fight,
  rng: () => number,
) {
  const line = Math.atan2(at.y - from.y, at.x - from.x);
  return stages.map((stage) => {
    const { direction, position, on } = landing({ at, line, spread, far }, rng);
    stainNo += 1;
    const name = { blood: 'blood', 'dried-blood': 'dried blood', bloodstain: 'bloodstain' }[stage];
    return entity(fieldId(stainNo), {
      entityKind: 'fixed',
      prototype: stage,
      name,
      bloodColor,
      direction,
      position,
      radius: 0.06 + rng() * 0.1,
      overlap: true,
      damageable: false,
      ...(on ? { on } : {}),
    });
  });
}
const rng = seeded(544);
function fresh(count: number): string[] {
  return Array.from({ length: count }, (_, i) => (i % 3 === 2 ? 'dried-blood' : 'blood'));
}

function stained(count: number): string[] {
  return Array.from({ length: count }, (_, i) => (i % 3 === 0 ? 'dried-blood' : 'bloodstain'));
}
const fieldStains = [
  ...bloodOf(
    {
      from: { x: 3.9, y: 2.1 },
      at: { x: 5, y: 2.1 },
      spread: 0.8,
      stages: fresh(22),
      bloodColor: 'red',
      reach: 1.1,
    },
    rng,
  ),
  ...bloodOf(
    {
      from: { x: 5.2, y: 2.2 },
      at: { x: 4.6, y: 2.1 },
      spread: 0.6,
      stages: fresh(5),
      bloodColor: 'red',
    },
    rng,
  ),
  ...bloodOf(
    {
      from: { x: 0.6, y: 3.2 },
      at: { x: 1.5, y: 1.4 },
      spread: Math.PI,
      stages: stained(18),
      bloodColor: 'red',
    },
    rng,
  ),
  ...bloodOf(
    {
      from: { x: 2.2, y: 0.6 },
      at: { x: 2.9, y: 3.1 },
      spread: 0.4,
      stages: fresh(6),
      bloodColor: 'blue',
    },
    rng,
  ),
  ...bloodOf(
    {
      from: { x: 4.2, y: 0.4 },
      at: { x: 4.4, y: 0.9 },
      spread: 0.6,
      stages: fresh(5),
      bloodColor: 'green',
    },
    rng,
  ),
];
const stainOnWall = fieldStains.find((stain) => field(stain, 'on') !== undefined)!;
const wallStain = {
  id: stainOnWall.id,
  on: field<string>(stainOnWall, 'on'),
  position: field<{ x: number; y: number }>(stainOnWall, 'position'),
};
/** A fresh red stain on the east wall, to select. */
export const WALL_BLOOD = wallStain.id;
// The goblin of the fresh fight, standing on blood.
const FIELD_GOBLIN = fieldId(90);
export const battlefieldEntities = [
  ...fieldWalls.map((wall) => entity(wall.id, wall.state)),
  entity(FIELD_GOBLIN, {
    entityKind: 'mob',
    prototype: 'goblin',
    name: 'goblin',
    position: { x: 4.45, y: 2.1 },
    radius: 0.25,
    mass: 40000,
    overlap: false,
    damageable: true,
    hp: 8,
  }),
  ...fieldStains,
  entity(fieldId(91), {
    entityKind: 'fixed',
    prototype: 'corpse',
    name: 'wild dog corpse',
    of: 'wild-dog',
    bones: true,
    position: { x: 5.05, y: 2.1 },
    radius: 0.22,
    mass: 1000,
    overlap: true,
    damageable: false,
  }),
  entity(fieldId(92), {
    entityKind: 'fixed',
    prototype: 'rotten-corpse',
    name: 'rotten goblin corpse',
    of: 'goblin',
    bones: true,
    position: { x: 1.5, y: 1.4 },
    radius: 0.25,
    mass: 1000,
    overlap: true,
    damageable: false,
  }),
  // What covered the ground before the fights: the blood lies on it.
  ...[
    { prototype: 'lichen', position: { x: 5.3, y: 2.3 }, radius: 0.4 },
    { prototype: 'lichen', position: { x: 1.1, y: 1.8 }, radius: 0.4 },
    { prototype: 'puddle', position: { x: 3.1, y: 3 }, radius: 0.45 },
  ].map(({ prototype, position, radius }, i) =>
    entity(fieldId(93 + i), {
      ...{ entityKind: 'fixed', prototype, name: prototype, position, radius },
      ...{ overlap: true, damageable: false },
    }),
  ),
];
export const battlefieldCells = fieldWalls.map((wall) => wall.cell);
export const battlefield = {
  ...{
    id: BATTLEFIELD,
    resourceKind: 'area',
    version: 1,
    children: [
      ...battlefieldEntities.map((member) => member.id),
      ...battlefieldCells.map((wallCell) => wallCell.id),
    ],
  },
  ...{ name: 'Battlefield', time: 900, depth: 1 },
};

// The battlefield's log: the goblin's last blow on the wild dog, the blood it splattered, the dog's death, and an
// older stain drying (docs/action-types.md, "Blood", "Ageing").
const DOG = fieldId(93);
function fieldEntry(
  seq: number,
  [type, target]: [string, string],
  result: unknown,
  time?: number,
): LogEntry {
  return {
    ...{
      seq,
      area: BATTLEFIELD,
      time: time ?? 895,
      kind: 'effect',
      cause: null,
      root: seq,
      resource: null,
      draws: [],
      changes: [],
    },
    loggedEffect: { type, params: { target } },
    result,
  };
}
export const battlefieldLog: LogEntry[] = [
  fieldEntry(
    1,
    ['next-stage', fieldStains[30]!.id],
    { from: 'blood', into: 'dried-blood', lasts: 356.2 },
    880,
  ),
  fieldEntry(2, ['damage', DOG], { hpBefore: 3.1, hpAfter: 0 }),
  fieldEntry(3, ['bleed', DOG], {
    threshold: 0.27,
    gap: 0.73,
    blood: wallStain.id,
    on: wallStain.on,
    at: wallStain.position,
    lasts: 101.4,
  }),
  fieldEntry(4, ['die', DOG], { corpse: fieldId(91), lasts: 196.5 }),
].map((entry) => ({
  ...entry,
  category: 'game',
  type: entry.loggedEffect?.type === 'die' ? 'death' : 'event',
  level: entry.loggedEffect?.type === 'die' ? 6 : 2,
}));

// A bestiary: every creature prototype with a sprite category, in a walled room, four rows of five, each
// standing still, so one picture shows how every category and appearance reads. Values from the prototypes.
export const BESTIARY = 'area:00000000-0000-4000-8000-000000000700';
const bestiaryWalls = wallsOf(50, 50, [
  ['north wall', [-0.3, 10, 8.3, 10.3]],
  ['south wall', [-0.3, -0.3, 8.3, 0]],
  ['west wall', [-0.3, 0, 0, 10]],
  ['east wall', [8, 0, 8.3, 10]],
]);
// prototype, name, radius, mass (grams), hp
const BEASTS: Array<[string, string, number, number, number]> = [
  ['goblin', 'goblin', 0.25, 40000, 8],
  ['wild-dog', 'wild dog', 0.22, 18000, 6],
  ['mouse', 'mouse', 0.04, 20, 3],
  ['cave-spider', 'cave spider', 0.2, 3000, 4],
  ['giant-wasp', 'giant wasp', 0.08, 150, 2],
  ['adder', 'adder', 0.1, 600, 3],
  ['giant-newt', 'giant newt', 0.15, 2000, 4],
  ['wyrmling', 'wyrmling', 0.3, 15000, 9],
  ['crow', 'crow', 0.1, 500, 2],
  ['cave-bat', 'cave bat', 0.07, 60, 2],
  ['wildcat', 'wildcat', 0.2, 5000, 5],
  ['wild-boar', 'wild boar', 0.4, 90000, 10],
  ['kobold', 'kobold', 0.2, 25000, 5],
  ['young-ogre', 'young ogre', 0.45, 150000, 10],
  ['skeleton', 'skeleton', 0.25, 9000, 6],
  ['ghost', 'ghost', 0.25, 100, 5],
  ['imp', 'imp', 0.2, 12000, 6],
  ['green-slime', 'green slime', 0.3, 20000, 7],
  ['floating-eye', 'floating eye', 0.2, 3000, 5],
  ['toadstool', 'toadstool', 0.2, 4000, 5],
  ['brown-bear', 'brown bear', 0.5, 300000, 24],
  ['cave-drake', 'cave drake', 0.6, 300000, 28],
  ['fire-ant', 'fire ant', 0.06, 80, 2],
  ['giant-beetle', 'giant beetle', 0.25, 6000, 12],
  ['giant-centipede', 'giant centipede', 0.15, 1500, 6],
  ['hill-giant', 'hill giant', 0.85, 450000, 44],
  ['zombie', 'zombie', 0.27, 70000, 18],
  ['ghoul', 'ghoul', 0.27, 55000, 15],
];
/** What some beasts wear in the bestiary, so it shows equipment on each body that wields it (#512). */
const GEAR: Record<string, string[]> = {
  goblin: [
    'fine-spear',
    'round-shield',
    'open-helm',
    'leather-armour',
    'leather-gloves',
    'leather-leggings',
    'leather-boots',
  ],
  kobold: ['crude-hatchet', 'cloak', 'leather-gloves', 'leather-boots'],
  'young-ogre': ['crude-maul', 'leather-armour', 'iron-boots'],
  skeleton: ['masterwork-flail', 'kite-shield', 'great-helm', 'gauntlets', 'greaves', 'iron-boots'],
  ghost: ['dagger'],
  'hill-giant': ['fine-great-axe', 'studded-armour', 'gauntlets', 'iron-boots'],
  zombie: ['morning-star', 'leather-armour', 'leather-boots'],
  ghoul: ['quarterstaff'],
};
export const bestiaryEntities = [
  ...bestiaryWalls.map((wall) => entity(wall.id, wall.state)),
  ...BEASTS.map(([prototype, name, radius, mass, hp], i) =>
    entity(`entity:00000000-0000-4000-8000-0000000007${String(10 + i)}`, {
      entityKind: 'mob',
      prototype,
      name,
      radius,
      mass,
      hp,
      overlap: false,
      damageable: true,
      position: { x: 1.2 + (i % 5) * 1.4, y: 8.5 - Math.floor(i / 5) * 1.4 },
      ...(GEAR[prototype] ? dressedAs(prototype, GEAR[prototype]) : {}),
    }),
  ),
];
export const bestiaryCells = bestiaryWalls.map((wall) => wall.cell);
export const bestiary = {
  ...{
    id: BESTIARY,
    resourceKind: 'area',
    version: 1,
    children: [
      ...bestiaryEntities.map((member) => member.id),
      ...bestiaryCells.map((wallCell) => wallCell.id),
    ],
  },
  ...{ name: 'Bestiary', time: 900, depth: 1 },
};

// Fog of war: a generated descent area as the server serves it to a player who has walked through part of it: what is
// in sight now, and what was seen before (`remembered`). fogView.json is the output of world-engine's `Fog` for an area
// of world-seed's, not drawn by hand, so the scene shows the server's own line of sight.
export const FOG = 'area:00000000-0000-4000-8000-000000000900';
export const FOG_PLAYER = 'entity:00000000-0000-4000-8000-000000000901';
interface FogView {
  position: { x: number; y: number };
  cells: (Record<string, unknown> & { id: string })[];
  entities: (Record<string, unknown> & { id: string; name: string; children: string[] })[];
}
const fogView = JSON.parse(
  readFileSync(new URL('./fogView.json', import.meta.url), 'utf8'),
) as FogView;
/** The jackal last seen in the western corridor. */
export const FOG_JACKAL = fogView.entities.find(
  (each) => each.name === 'jackal' && each.remembered === true,
)!.id;
/** The kobold in sight. */
export const FOG_KOBOLD = fogView.entities.find((each) => each.name === 'kobold')!.id;
export const fogItems = vaultItems(43);
/** Scenery in the room the player is in: lamps on its north and west walls, lichen, and a statue in its corner. */
const fogScenery = [
  {
    prototype: 'wall-lamp',
    name: 'wall lamp',
    x: 12.83,
    y: 14.1,
    radius: 0.45,
    direction: -Math.PI / 2,
  },
  { prototype: 'wall-lamp', name: 'wall lamp', x: 10.67, y: 11.94, radius: 0.45, direction: 0 },
  { prototype: 'lichen', name: 'lichen', x: 11.3, y: 9.6, direction: 1 },
  { prototype: 'lichen', name: 'lichen', x: 12.83, y: 6.2, direction: 4 },
  { prototype: 'statue', name: 'statue', x: 14.6, y: 9.6, radius: 0.4, overlap: false },
].map(({ x, y, ...piece }, index) =>
  entity(`entity:00000000-0000-4000-8000-00000000095${index}`, {
    ...{ entityKind: 'fixed', radius: 0.3, overlap: true, damageable: false },
    ...piece,
    position: { x, y },
  }),
);
export const fogEntities = [
  ...fogScenery,
  ...fogView.entities.map((each) => ({
    ...entity(each.id, each),
    id: each.id,
    children: each.children,
  })),
  {
    ...entity(FOG_PLAYER, {
      ...playerState,
      position: fogView.position,
      version: 5,
      wielding: { weapon: { skill: 'swords', reach: 0.9 }, mass: 1200 },
    }),
    id: FOG_PLAYER,
    children: fogItems.carried.map((held) => held.id),
  },
];
export const fogCells = fogView.cells;
/** The same area with no mob in sight, so the player can navigate. */
export const QUIET = 'area:00000000-0000-4000-8000-000000000910';
export const quietEntities = fogEntities.filter(
  (each) => !('entityKind' in each && each.entityKind === 'mob' && !('remembered' in each)),
);
export const quiet = {
  ...vaultArea(
    QUIET,
    'Dungeon 3',
    quietEntities,
    turn({ id: FOG_PLAYER, controller: playerState.controller }),
  ),
  floor: 'clay',
  children: [...quietEntities.map((each) => each.id), ...fogCells.map((each) => each.id)],
};
/** The way from the player into the southern corridor of the west, round two corners. */
export const QUIET_WAY = [
  { x: 10.7, y: 13.62 },
  { x: 8.75, y: 13.62 },
  { x: 6.78, y: 11.3 },
  { x: 6.63, y: 9.29 },
];
export { fogView };
export const fog = {
  ...vaultArea(
    FOG,
    'Dungeon 3',
    fogEntities,
    turn({ id: FOG_PLAYER, controller: playerState.controller }),
  ),
  floor: 'clay',
  children: [...fogEntities.map((each) => each.id), ...fogCells.map((each) => each.id)],
};

/** What is kept of every game but the first, which is from before anything was counted. */
export const keptTotals = {
  areasGenerated: 3,
  damageDealt: 187.4193,
  damageTaken: 63.0218,
  metresTravelled: 812.3391,
  mobsKilled: 14,
};
function floorReached(depth: number, time: number, wallTime: string) {
  const body = { depth, area: `Dungeon ${depth + 1}` };
  return { kind: 'depth', body, time, wallTime };
}
export const keptEvents = [
  floorReached(1, 1322.4, '2026-12-24T16:20:00Z'),
  floorReached(2, 2890.1, '2026-12-24T17:31:00Z'),
  {
    ...{ kind: 'status', body: { status: 'closed', closedBecause: 'died' } },
    ...{ time: 3722.5, wallTime: '2026-12-24T18:00:00.123Z' },
  },
];
