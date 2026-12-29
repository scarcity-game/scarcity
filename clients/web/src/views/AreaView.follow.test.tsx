import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

function uuidPadded(suffix: number) {
  return `00000000-0000-4000-8000-0000000000${suffix}`;
}
const GAME = `game:${uuidPadded(11)}`;
const AREA_A = `area:${uuidPadded(12)}`;
const AREA_B = `area:${uuidPadded(13)}`;
const DIVER = `entity:${uuidPadded(15)}`;
const WALL = `entity:${uuidPadded(17)}`;
const MOUSE = `entity:${uuidPadded(16)}`;
const enc = encodeURIComponent;
function pathOf(areaUuid: string) {
  return `/games/${uuidPadded(11)}/areas/${areaUuid}`;
}

/** A wall box round x 0..10, y 0..8: the shapes the view fits to. */
const WALL_SHAPE = {
  prototype: 'stone-wall',
  entityKind: 'fixed',
  polygon: [
    { x: 0, y: 0 },
    { x: 10, y: 0 },
    { x: 10, y: 8 },
    { x: 0, y: 8 },
  ],
};

/** Whether the diver is the signed-in user's own character. */
let diverIsMine = false;

function entity(id: string, entityKind: string) {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    entityKind,
    name: id === DIVER ? 'diver' : 'mouse',
    position: { x: 1, y: 1 },
    ...(id === WALL ? WALL_SHAPE : {}),
    ...(id === DIVER && diverIsMine ? { controller: { kind: 'user', sub: ALICE.id } } : {}),
  };
}
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}
/** Each area's log entries, served by its log routes. */
type Logs = Record<string, unknown[]>;
function logOf(logs: Logs, area: string): unknown[] {
  return (logs[area] ??= []);
}
function logPage(entries: unknown[]) {
  return () =>
    json(200, {
      entries,
      first: entries.length ? 1 : null,
      last: entries.length ? entries.length : null,
    });
}

/** The `depart` effect entry of `entity` leaving `area` for `toArea` (docs/action-types.md). */
function departEntry(seq: number, area: string, entity: string, toArea: string) {
  return {
    seq,
    area,
    time: 1,
    kind: 'effect',
    cause: null,
    root: seq,
    resource: entity,
    loggedEffect: { type: 'depart', params: { entity, stairs: WALL } },
    result: { toStairs: MOUSE, toArea, made: false },
    draws: [],
    changes: [{ id: entity, type: 'entity', op: 'delete' }],
  };
}

/** Where each entity is now: area id, or null while it is between areas. */
type Where = Record<string, string | null>;

function mockWorld(where: Where, logs: Logs = {}, onAreasListed: () => void = () => {}) {
  function held(areaId: string) {
    return Object.keys(where).filter((id) => where[id] === areaId);
  }
  function area(id: string, name: string) {
    return {
      ...{ id, resourceKind: 'area', version: 1, name, time: 0 },
      children: [...held(id), WALL],
    };
  }
  const routes: Record<string, () => Response> = {
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 1, children: [AREA_A, AREA_B] }),
    [`GET /api/world/resources/${enc(GAME)}/children?size=200&page=0`]: () => {
      onAreasListed();
      return page([area(AREA_A, 'Depth 0'), area(AREA_B, 'Depth 1')]);
    },
  };
  for (const [id, name] of [
    [AREA_A, 'Depth 0'],
    [AREA_B, 'Depth 1'],
  ] as const) {
    routes[`GET /api/world/resources/${enc(id)}`] = () => json(200, area(id, name));
    routes[`GET /api/world/resources/${enc(id)}/children?size=200&page=0`] = () =>
      page(
        [...held(id), WALL].map((entityId) => entity(entityId, entityId === DIVER ? 'npc' : 'mob')),
      );
    routes[`GET /api/world/log?area=${enc(id)}&after=0&limit=1`] = () =>
      logPage(logOf(logs, id).slice(0, 1))();
    routes[`GET /api/world/log?area=${enc(id)}&after=0&limit=500`] = () =>
      logPage(logOf(logs, id))();
  }
  return mockApi(routes);
}

beforeEach(() => {
  diverIsMine = false;
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

function markOf(id: string) {
  return document.querySelector(`[data-entity-id="${id}"]`) as Element;
}

async function openDepthZero() {
  renderAt(pathOf(uuidPadded(12)));
  const heading = await screen.findByRole(
    'heading',
    { level: 1, name: 'Depth 0' },
    { timeout: 4000 },
  );
  expect(heading).toBeInTheDocument();
  await waitFor(() => expect(markOf(DIVER)).not.toBeNull());
  act(() => StubWebSocket.last.open());
  act(() => StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
}

/**
 * The diver is gone from depth 0 (its list and a deleted change). With `logs`, it left by the
 * stairs for depth 1: the batch's log entry is its departure.
 */
function diverLeavesDepthZero(logs?: Logs) {
  const log = logs && logOf(logs, AREA_A);
  log?.push(departEntry(log.length + 1, AREA_A, DIVER, AREA_B));
  act(() =>
    StubWebSocket.last.receive({
      type: 'changes',
      area: AREA_A,
      ...(log ? { logSeq: log.length } : {}),
      changes: [
        { id: AREA_A, resourceKind: 'area', version: 2, childrenRemoved: [DIVER] },
        { id: DIVER, resourceKind: 'entity', deleted: true },
      ],
    }),
  );
}

function followDiver() {
  fireEvent.click(markOf(DIVER));
  fireEvent.click(screen.getByRole('button', { name: 'Follow' }));
}

describe('a spectator who is not following', () => {
  it('stays on the area when an entity leaves it', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    where[DIVER] = AREA_B;
    diverLeavesDepthZero(logs);
    await waitFor(() => expect(markOf(DIVER)).toBeNull());
    expect(screen.getByRole('heading', { level: 1, name: 'Depth 0' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('stays when only selecting, not following, the entity that leaves', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    fireEvent.click(markOf(DIVER));
    where[DIVER] = AREA_B;
    diverLeavesDepthZero(logs);
    await waitFor(() => expect(markOf(DIVER)).toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });
});

describe('a spectator who follows an entity', () => {
  it('offers Follow, then Stop following', async () => {
    mockWorld({ [DIVER]: AREA_A, [MOUSE]: AREA_A });
    await openDepthZero();
    followDiver();
    const stop = screen.getByRole('button', { name: 'Stop following' });
    expect(stop).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(stop);
    expect(screen.getByRole('button', { name: 'Follow' })).toHaveAttribute('aria-pressed', 'false');
  });

  it('changes area with the entity and goes on following it there', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    followDiver();
    where[DIVER] = AREA_B;
    diverLeavesDepthZero(logs);
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
    await waitFor(() => expect(markOf(DIVER)).not.toBeNull());
    fireEvent.click(markOf(DIVER));
    expect(screen.getByRole('button', { name: 'Stop following' })).toBeInTheDocument();
  });

  it('goes to the area its departure names, without listing the game, while it is between areas', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    let listed = 0;
    mockWorld(where, logs, () => (listed += 1));
    await openDepthZero();
    followDiver();
    where[DIVER] = null;
    diverLeavesDepthZero(logs);
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(markOf(DIVER)).toBeNull();
    expect(listed).toBe(0);
  });

  it('waits for the departure in the log when the change that removes the entity comes first', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    followDiver();
    where[DIVER] = AREA_B;
    diverLeavesDepthZero();
    await waitFor(() => expect(markOf(DIVER)).toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
    logOf(logs, AREA_A).push(departEntry(1, AREA_A, DIVER, AREA_B));
    act(() =>
      StubWebSocket.last.receive({ type: 'checksum', area: AREA_A, checksum: 'x', logSeq: 1 }),
    );
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
  });

  it('stays after it stops following, when the entity leaves', async () => {
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    followDiver();
    fireEvent.click(screen.getByRole('button', { name: 'Stop following' }));
    where[DIVER] = AREA_B;
    diverLeavesDepthZero(logs);
    await waitFor(() => expect(markOf(DIVER)).toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('centres the map on the followed entity', async () => {
    mockWorld({ [DIVER]: AREA_A, [MOUSE]: AREA_A });
    await openDepthZero();
    function viewBox() {
      return document.querySelector('.room-svg')?.getAttribute('viewBox');
    }
    expect(viewBox()).toBe('-0.5 -8.5 11 9');
    followDiver();
    expect(viewBox()).not.toBe('-0.5 -8.5 11 9');
  });
});

describe('a player', () => {
  it('changes area with their own character, though the map had stopped following it', async () => {
    diverIsMine = true;
    const where: Where = { [DIVER]: AREA_A, [MOUSE]: AREA_A };
    const logs: Logs = {};
    mockWorld(where, logs);
    await openDepthZero();
    fireEvent.click(screen.getByRole('button', { name: 'Fit' }));
    where[DIVER] = AREA_B;
    diverLeavesDepthZero(logs);
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
  });

  it('stays to look at an area their character is not in', async () => {
    diverIsMine = true;
    const where: Where = { [DIVER]: AREA_B, [MOUSE]: AREA_A };
    mockWorld(where);
    renderAt(pathOf(uuidPadded(12)));
    await waitFor(() => expect(markOf(MOUSE)).not.toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });
});
