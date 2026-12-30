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
const HERMIT = `entity:${uuidPadded(15)}`;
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

/** Whether the hermit is the signed-in user's own character. */
let hermitIsMine = false;

function entity(id: string, entityKind: string) {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    entityKind,
    name: id === HERMIT ? 'hermit' : 'mouse',
    position: { x: 1, y: 1 },
    ...(id === WALL ? WALL_SHAPE : {}),
    ...(id === HERMIT && hermitIsMine ? { controller: { kind: 'user', sub: ALICE.id } } : {}),
  };
}
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}
/** Where each entity is now: area id, or null while it is on its way to depth 1. */
type Where = Record<string, string | null>;
const EMPTY_LOG = { entries: [], first: null, last: null };

/** `place` answers where the hermit is, as the server knows it; by default as `where` says. */
function mockWorld(where: Where, place?: () => Response) {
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
    [`GET /api/world/where?entity=${enc(HERMIT)}&from=${enc(AREA_A)}`]:
      place ?? (() => json(200, { game: GAME, area: where[HERMIT] ?? AREA_B })),
  };
  for (const [id, name] of [
    [AREA_A, 'Depth 0'],
    [AREA_B, 'Depth 1'],
  ] as const) {
    routes[`GET /api/world/resources/${enc(id)}`] = () => json(200, area(id, name));
    routes[`GET /api/world/resources/${enc(id)}/children?size=200&page=0`] = () =>
      page(
        [...held(id), WALL].map((entityId) =>
          entity(entityId, entityId === HERMIT ? 'npc' : 'mob'),
        ),
      );
    routes[`GET /api/world/log?area=${enc(id)}&after=0&limit=1`] = () => json(200, EMPTY_LOG);
    routes[`GET /api/world/log?area=${enc(id)}&after=0&limit=500`] = () => json(200, EMPTY_LOG);
  }
  return mockApi(routes);
}

beforeEach(() => {
  hermitIsMine = false;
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
  await waitFor(() => expect(markOf(HERMIT)).not.toBeNull());
  act(() => StubWebSocket.last.open());
  act(() => StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
}

/** The hermit is gone from depth 0 (its list and a deleted change). */
function hermitLeavesDepthZero() {
  act(() =>
    StubWebSocket.last.receive({
      type: 'changes',
      area: AREA_A,
      changes: [
        { id: AREA_A, resourceKind: 'area', version: 2, childrenRemoved: [HERMIT] },
        { id: HERMIT, resourceKind: 'entity', deleted: true },
      ],
    }),
  );
}

function followHermit() {
  fireEvent.click(markOf(HERMIT));
  fireEvent.click(screen.getByRole('button', { name: 'Follow' }));
}

describe('a spectator who is not following', () => {
  it('stays on the area when an entity leaves it', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    await waitFor(() => expect(markOf(HERMIT)).toBeNull());
    expect(screen.getByRole('heading', { level: 1, name: 'Depth 0' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('stays when only selecting, not following, the entity that leaves', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    fireEvent.click(markOf(HERMIT));
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    await waitFor(() => expect(markOf(HERMIT)).toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });
});

describe('a spectator who follows an entity', () => {
  it('offers Follow, then Stop following', async () => {
    mockWorld({ [HERMIT]: AREA_A, [MOUSE]: AREA_A });
    await openDepthZero();
    followHermit();
    const stop = screen.getByRole('button', { name: 'Stop following' });
    expect(stop).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(stop);
    expect(screen.getByRole('button', { name: 'Follow' })).toHaveAttribute('aria-pressed', 'false');
  });

  it('changes area with the entity and goes on following it there', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    followHermit();
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
    await waitFor(() => expect(markOf(HERMIT)).not.toBeNull());
    fireEvent.click(markOf(HERMIT));
    expect(screen.getByRole('button', { name: 'Stop following' })).toBeInTheDocument();
  });

  it('goes where it is on its way to while it is between areas', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    followHermit();
    where[HERMIT] = null;
    hermitLeavesDepthZero();
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(markOf(HERMIT)).toBeNull();
  });

  it('asks again where it is when the server fails', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    let asked = 0;
    mockWorld(where, () => {
      asked += 1;
      return asked === 1 ? json(503, { error: 'down' }) : json(200, { game: GAME, area: AREA_B });
    });
    await openDepthZero();
    followHermit();
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(asked).toBe(2);
  });

  it('stays when the server knows of no place it went to', async () => {
    const place = vi.fn(() => json(404, { error: 'unknown entity' }));
    mockWorld({ [HERMIT]: AREA_A, [MOUSE]: AREA_A }, place);
    await openDepthZero();
    followHermit();
    hermitLeavesDepthZero();
    await waitFor(() => expect(place).toHaveBeenCalledOnce());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('gives up after a while', async () => {
    const place = vi.fn(() => json(503, { error: 'down' }));
    mockWorld({ [HERMIT]: AREA_A, [MOUSE]: AREA_A }, place);
    await openDepthZero();
    followHermit();
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    try {
      hermitLeavesDepthZero();
      await act(() => vi.advanceTimersByTimeAsync(9_500));
      expect(place.mock.calls.length).toBeGreaterThan(5);
      await act(() => vi.advanceTimersByTimeAsync(1_000));
      place.mockClear();
      await act(() => vi.advanceTimersByTimeAsync(5_000));
    } finally {
      vi.useRealTimers();
    }
    expect(place).not.toHaveBeenCalled();
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('stays after it stops following, when the entity leaves', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    followHermit();
    fireEvent.click(screen.getByRole('button', { name: 'Stop following' }));
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    await waitFor(() => expect(markOf(HERMIT)).toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });

  it('centres the map on the followed entity', async () => {
    mockWorld({ [HERMIT]: AREA_A, [MOUSE]: AREA_A });
    await openDepthZero();
    function viewBox() {
      return document.querySelector('.room-svg')?.getAttribute('viewBox');
    }
    expect(viewBox()).toBe('-0.5 -8.5 11 9');
    followHermit();
    expect(viewBox()).not.toBe('-0.5 -8.5 11 9');
  });
});

describe('a player', () => {
  it('changes area with their own character, though the map had stopped following it', async () => {
    hermitIsMine = true;
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    fireEvent.click(screen.getByRole('button', { name: 'Fit' }));
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
  });

  it('stays to look at an area their character is not in', async () => {
    hermitIsMine = true;
    const where: Where = { [HERMIT]: AREA_B, [MOUSE]: AREA_A };
    mockWorld(where);
    renderAt(pathOf(uuidPadded(12)));
    await waitFor(() => expect(markOf(MOUSE)).not.toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(12)));
  });
});
