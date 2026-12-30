import { act, fireEvent, screen } from '@testing-library/react';
import { vi } from 'vitest';
import type { Point } from '../resources/fields.ts';
import type { RestEnd } from '../api/rest.ts';
import type { Destination, WalkEnd } from '../api/way.ts';
import { ALICE, json, mockApi, storeTestSession, type RecordedRequest } from './mockApi.ts';
import { toward } from '../game/control/steps.ts';
import { renderAt } from './renderAt.tsx';
import { StubWebSocket } from './stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
export const ME = 'entity:00000000-0000-4000-8000-000000000006';
export const GOBLIN = 'entity:00000000-0000-4000-8000-000000000009';
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';
const enc = encodeURIComponent;

type State = { id: string } & Record<string, unknown>;
type Change = Record<string, unknown>;

/** What the world does with a step, or a request to go: moves the character there, unless told otherwise. */
export interface StepOutcome {
  /** A refusal instead. */
  refused?: { status: number; error: string };
  /** The character's keys after it. */
  set?: Record<string, unknown>;
  /** Other changes of the same advance. */
  changes?: Change[];
  /** Why a walk is over; by default it is once the character is there, and only then. */
  ended?: WalkEnd;
  /** The mob that came into sight, for that. */
  mob?: string;
}

interface RestOutcome {
  ended?: RestEnd;
  mob?: string;
}

interface WorldOptions {
  me?: Record<string, unknown>;
  others?: State[];
  /** Whose turn it is; the character's by default. */
  active?: string;
  /** The way to a point; straight there by default. */
  way?: (to: Point) => Point[] | null | Promise<Point[] | null>;
  /** The way is only the one step a walk takes. */
  oneStep?: boolean;
  /** Why the nth rest to full, from 0, is over, and the mob for that; there is more by default. */
  onRest?: (index: number) => RestOutcome;
  /** The outcome of the nth step, from 0; a promise holds the answer back. */
  onStep?: (index: number) => StepOutcome | Promise<StepOutcome>;
}

export function mobAt(x: number, y: number, keys: Record<string, unknown> = {}): State {
  return {
    ...{ id: GOBLIN, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob' },
    ...{ prototype: 'goblin', name: 'goblin', position: { x, y }, radius: 0.25 },
    ...{ damageable: true, hp: 5, maxHp: 7 },
    ...keys,
  };
}

/** A wall `x` 21 to 21.2, `y` 15 to 25: between (20, 20) and what is east of it. */
export const WALL: State = {
  ...{ id: 'entity:00000000-0000-4000-8000-0000000000aa', resourceKind: 'entity', version: 1 },
  ...{ children: [], entityKind: 'fixed', prototype: 'wall', name: 'wall', overlap: false },
  position: { x: 21.1, y: 20 },
  polygon: [
    { x: 21, y: 15 },
    { x: 21.2, y: 15 },
    { x: 21.2, y: 25 },
    { x: 21, y: 25 },
  ],
};

/** A pebble the character carries; name it in their `children`. */
export const PEBBLE: State = {
  ...{ id: 'item:00000000-0000-4000-8000-0000000000bb', resourceKind: 'item', version: 1 },
  ...{ children: [], prototype: 'pebble', name: 'pebble', throwable: true, count: 3 },
};

function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

function lengthOf(points: Point[]): number {
  let length = 0;
  for (const [i, end] of points.slice(1).entries())
    length += Math.hypot(end.x - points[i]!.x, end.y - points[i]!.y);
  return length;
}

const MINE = { kind: 'user', sub: ALICE.id };

/** Where the creature named, or the point, is. */
function placeOf(to: Point | string, others: State[]): Point {
  if (typeof to !== 'string') return to;
  if (to === 'loot')
    return others.find(({ prototype }) => prototype === 'stash')!.position as Point;
  return others.find(({ id }) => id === to)!.position as Point;
}

function restsOf(requests: RecordedRequest[]): unknown[] {
  return requests.filter(({ path }) => path === '/api/world/rest').map(({ body }) => body);
}

function restAnswer(version: number, outcome: RestOutcome): Response {
  const more = outcome.ended === undefined;
  return json(200, { area: AREA, time: 70, logSeq: 0, version, more, ...outcome });
}

/** The options there are: a throw of each thing carried at each creature, all of them too far. */
function throwsOf(carried: readonly string[], others: State[]) {
  const targets = others.filter(({ damageable }) => damageable === true);
  const options = carried.flatMap((item) =>
    targets.map((target) => ({
      ...{ type: 'throw', params: { item, target: target.id }, refusal: 'too-far' },
    })),
  );
  return json(200, { time: 10, options });
}

/**
 * The user's character at (20, 20), 1 m/s and at version 5, in an area whose server moves it. The map follows it framed
 * to its vision: at 200 x 200 px that is 10 px a metre, with the character's place at the start at pixel (100, 100).
 */
export function walkWorld({
  me = {},
  others = [],
  active = ME,
  way,
  oneStep = false,
  onStep,
  onRest = () => ({}),
}: WorldOptions = {}) {
  let version = 5;
  let areaVersion = 3;
  let position = { x: 20, y: 20 };
  const steps: Point[] = [];
  const otherActions: unknown[] = [];
  const character: State & { children: string[] } = {
    ...{ id: ME, resourceKind: 'entity', version, entityKind: 'player' },
    children: [],
    ...{ prototype: 'human', name: 'alice', position, radius: 0.3, speed: 1, stepReach: 5 },
    ...{ vision: 10, damageable: true, hp: 10, maxHp: 10, actions: ['step', 'wait'] },
    controller: MINE,
    ...me,
  };
  const area = {
    ...{ id: AREA, resourceKind: 'area', version: areaVersion, name: 'Dungeon', time: 10 },
    children: [ME, ...others.map((other) => other.id)],
    activeEntity: { entity: active, controller: MINE, since: 0 },
  };
  function send(changes: Change[]) {
    act(() => StubWebSocket.last.receive({ type: 'changes', area: AREA, changes }));
  }
  /** A metre of the way, straight there. */
  function go({ body }: RecordedRequest) {
    const end = placeOf((body as Destination).to, others);
    const to = toward(position, end, 1) ?? position;
    return move(to, lengthOf([to, end]) === 0);
  }
  async function move(to: Point, isThere = false) {
    steps.push(to);
    const outcome = (await onStep?.(steps.length - 1)) ?? {};
    if (outcome.refused) return json(outcome.refused.status, { error: outcome.refused.error });
    version += 1;
    position = to;
    const set = { position, ...outcome.set };
    position = set.position;
    const moved = { id: ME, resourceKind: 'entity', version, set };
    setTimeout(() => send([...(outcome.changes ?? []), moved]), 0);
    const ended = outcome.ended ?? (isThere ? 'arrived' : undefined);
    const walked = { more: ended === undefined, ended, mob: outcome.mob };
    return json(200, { area: AREA, time: 11, logSeq: 0, version, ...walked });
  }
  /** Any action but a step only takes the turn. */
  function intent(request: RecordedRequest) {
    const { actionSpec } = request.body as {
      actionSpec: { type: string; params: { to: Point } };
    };
    if (actionSpec.type === 'step') return move(actionSpec.params.to);
    otherActions.push(actionSpec);
    version += 1;
    return json(200, { area: AREA, time: 11, logSeq: 0, version });
  }
  async function plan({ path }: RecordedRequest) {
    const query = new URL(path, 'http://test').searchParams;
    const creature = query.get('to');
    const to = placeOf(
      creature ?? { x: Number(query.get('x')), y: Number(query.get('y')) },
      others,
    );
    const legs = way ? await way(to) : [to];
    return json(200, { way: legs && { legs, length: lengthOf([position, ...legs]), oneStep } });
  }
  storeTestSession({ token: 'jwt-alice' });
  const api = mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    'GET /api/world/resources?type=game': () => page([]),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'G' }),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () =>
      page([character, ...others]),
    [`GET /api/world/resources/${enc(ME)}/children?size=200&page=0`]: () =>
      page(others.filter(({ id }) => character.children.includes(id))),
    'GET /api/world/way': plan,
    'GET /api/world/options': () => throwsOf(character.children, others),
    'GET /api/world/odds/throw': () => json(200, { range: 4, distance: 5 }),
    'POST /api/world/go': go,
    'POST /api/world/rest': () => {
      version += 1;
      return restAnswer(version, onRest(restsOf(api.requests).length - 1));
    },
    'POST /api/world/intents': intent,
  });
  return {
    /** Where each step was to go, those of walks included. */
    steps,
    /** Each request to go, without the entity, its version and what it picks up. */
    goes: () =>
      api.requests
        .filter(({ path }) => path === '/api/world/go')
        .map(({ body }) => ({
          ...(body as Change),
          ...{ entity: undefined, ifVersion: undefined, pickUp: undefined },
        })),
    /** What each request to go says to pick up on the way. */
    picks: () =>
      api.requests
        .filter(({ path }) => path === '/api/world/go')
        .map(({ body }) => (body as Destination).pickUp),
    /** The posted actions that were no steps. */
    otherActions,
    /** Each request to rest to full. */
    rests: () => restsOf(api.requests),
    /** The queries for a way, without the entity: an object of their keys. */
    asked: () =>
      api.requests
        .filter((request) => request.path.startsWith('/api/world/way'))
        .map((request) => new URL(request.path, 'http://test').searchParams)
        .map((query) => Object.fromEntries([...query].filter(([key]) => key !== 'entity'))),
    versions: () =>
      api.requests
        .filter(({ path }) => path === '/api/world/intents' || path === '/api/world/go')
        .map((request) => (request.body as { ifVersion: number }).ifVersion),
    send,
    /** The area's next version with these keys. */
    changeArea: (keys: Record<string, unknown>) => {
      areaVersion += 1;
      send([{ id: AREA, resourceKind: 'area', version: areaVersion, ...keys }]);
    },
  };
}

export function stubSocket() {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
}

/** Opens the area; the map is 200 x 200 px. */
export async function openMap() {
  const page = renderAt(AREA_PATH);
  await screen.findByRole('heading', { level: 1, name: 'Dungeon' });
  const svg = await screen.findByRole('img', { name: 'Room' });
  await screen.findAllByRole('button', { name: 'alice' });
  act(() => StubWebSocket.last.open());
  svg.getBoundingClientRect = () => ({ left: 0, top: 0, width: 200, height: 200 }) as DOMRect;
  return { svg, unmount: page.unmount };
}

/** The pixel of a point `east` and `north` of the character, which the map keeps in its middle. */
export function pixel(east: number, north: number) {
  return { clientX: 100 + east * 10, clientY: 100 - north * 10 };
}

/** Right-clicks the map that far from the character. */
export function goTo(svg: Element, east: number, north: number) {
  fireEvent.contextMenu(svg, pixel(east, north));
}
