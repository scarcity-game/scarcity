// A busy area for the measurements: the floor and walls of a generated one, many creatures and what a
// long fight leaves behind. The same every time.
import { readFileSync } from 'node:fs';
import {
  vaultYours,
  vaultYoursEntities,
  battlefieldEntities,
  bestiaryEntities,
  graveyardEntities,
} from '../screenshots/fixtures.ts';
import type { LogEntry } from '../src/log/types.ts';

type State = Record<string, unknown> & { id: string; version: number; children: string[] };
interface Point {
  x: number;
  y: number;
}

const MOBS = 40;
const STAINS = 150;
const REMAINS = 40;
/** Creatures that move in each turn. */
const MOVING = 15;

interface GeneratedArea {
  /** What the floor is made of. */
  ground: string;
  floor: number[][];
  walls: { polygon: number[]; material: string }[];
  scenery: Record<string, unknown>[];
}
const generated: GeneratedArea = JSON.parse(
  readFileSync(new URL('./area.json', import.meta.url), 'utf8'),
);

export const AREA = 'area:00000000-0000-4000-8000-00000000be00';

function idOf(kind: string, group: number, ordinal: number): string {
  return `${kind}:00000000-0000-4000-8${group}00-${String(ordinal).padStart(12, '0')}`;
}

function pointsOf(flat: readonly number[]): Point[] {
  return Array.from({ length: flat.length / 2 }, (_, i) => ({
    x: flat[2 * i]!,
    y: flat[2 * i + 1]!,
  }));
}

function middleOf(points: readonly Point[]): Point {
  const sum = { x: 0, y: 0 };
  for (const { x, y } of points) {
    sum.x += x;
    sum.y += y;
  }
  return { x: sum.x / points.length, y: sum.y / points.length };
}

const cells: State[] = generated.floor.map((flat, i) => {
  const polygon = pointsOf(flat);
  const id = idOf('cell', 1, i);
  const position = middleOf(polygon);
  return { id, version: 1, children: [], resourceKind: 'cell', kind: 'floor', polygon, position };
});

/** The middle of some floor cell: another one for each `ordinal`, spread over the area. */
function spot(ordinal: number): Point {
  return cells[(ordinal * 97) % cells.length]!.position as Point;
}

const base = { version: 1, children: [], resourceKind: 'entity' };
const walls: State[] = generated.walls.map(({ polygon, material }, i) => ({
  ...base,
  id: idOf('entity', 2, i),
  entityKind: 'fixed',
  prototype: 'wall',
  name: `${material} wall`,
  overlap: false,
  damageable: false,
  material,
  polygon: pointsOf(polygon),
}));
const scenery: State[] = generated.scenery.map((state, i) => ({
  ...base,
  ...state,
  id: idOf('entity', 3, i),
}));

function spread(from: readonly unknown[], count: number, group: number): State[] {
  return Array.from({ length: count }, (_, i) => ({
    ...(from[i % from.length] as State),
    id: idOf('entity', group, i),
    children: [],
    on: undefined,
    position: spot(i * group + group),
  }));
}

/** The scenes' entities, which have looser types. */
const made = [
  ...bestiaryEntities,
  ...graveyardEntities,
  ...battlefieldEntities,
] as unknown as State[];
const beasts = made.filter((each) => each.entityKind === 'mob');
const stains = made.filter((each) => String(each.prototype).includes('blood'));
const remains = made.filter((each) => /corpse|bones/.test(String(each.prototype)));
const mobs = spread(beasts, MOBS, 4).map((mob) => ({ ...mob, maxHp: Number(mob.hp) * 1.4 }));

const player = {
  ...(vaultYoursEntities[0] as unknown as State),
  id: idOf('entity', 7, 0),
  children: [],
  position: spot(3),
};

export const entities: State[] = [
  ...walls,
  ...scenery,
  ...spread(stains, STAINS, 5),
  ...spread(remains, REMAINS, 6),
  ...mobs,
  player,
];
const children = [...entities, ...cells];
export const area = {
  ...(vaultYours as unknown as State),
  id: AREA,
  version: 1,
  name: 'Busy area',
  floor: generated.ground,
  children: children.map((each) => each.id),
  activeEntity: { ...(vaultYours.activeEntity as object), entity: player.id },
};

/** The game as it goes on: each `turn` moves some creatures there or back, as an advance of the server does. */
export class Course {
  readonly log: LogEntry[] = [];
  private readonly state = new Map(entities.map((each) => [each.id, each]));
  private areaState: State = area;
  private turns = 0;

  children(): State[] {
    return [...this.state.values(), ...cells];
  }

  area(): State {
    return this.areaState;
  }

  /** The `changes` frame of the next advance, whose entries are in the log from now on. */
  turn(): unknown {
    const fromLogSeq = this.log.length;
    this.turns += 1;
    const time = 120 + this.turns;
    const steps = Array.from({ length: MOVING }, (_, i) =>
      this.step(mobs[(this.turns * MOVING + i) % MOBS]!.id, time),
    );
    this.areaState = { ...this.areaState, version: this.areaState.version + 1, time };
    const areaVersion = this.areaState.version;
    return {
      type: 'changes',
      area: AREA,
      changes: [...steps, { id: AREA, version: areaVersion, set: { time }, unset: [] }],
      fromLogSeq,
      logSeq: this.log.length,
      part: 1,
      parts: 1,
    };
  }

  private step(id: string, time: number): object {
    const before = this.state.get(id)!;
    const from = before.position as Point;
    const to = { x: from.x + (this.turns % 2 === 0 ? -0.6 : 0.6), y: from.y };
    const after = { ...before, version: before.version + 1, position: to };
    this.state.set(id, after);
    const seq = this.log.length + 1;
    this.log.push({
      ...{ seq, area: AREA, time, kind: 'action-end', cause: null, root: seq, draws: [] },
      ...{ category: 'game', type: 'movement', level: 3, advance: this.turns, resource: id },
      actionInProgress: { type: 'step', params: { to }, start: time - 1, end: time },
      result: { reached: true },
      changes: [{ id, type: 'entity', op: 'changed', version: after.version, state: after }],
    });
    return { id, version: after.version, set: { position: to }, unset: [] };
  }
}
