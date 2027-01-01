import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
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
    ...(id === STAIRS ? STAIRS_DOWN : {}),
    ...(id === HERMIT && hermitIsMine
      ? { controller: { kind: 'user', sub: ALICE.id }, actions: ['traverse'] }
      : {}),
  };
}
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}
/** Where each entity is now: area id, or null while it is on its way to depth 1. */
type Where = Record<string, string | null>;
const EMPTY_LOG = { entries: [], first: null, last: null };
const SNAPSHOT = {
  ...{ seq: 1, time: 0, kind: 'snapshot', resource: null, cause: null, root: 1 },
  changes: [{ id: AREA_A, type: 'area', op: 'snapshot', version: 1, state: { name: 'Depth 0' } }],
};
const SNAPSHOT_LOG = { entries: [SNAPSHOT], first: 1, last: 1 };
const STAIRS = `entity:${uuidPadded(18)}`;
const STAIRS_DOWN = { prototype: 'stairs-down', name: 'stairs down', leadsTo: 'Depth 1' };

/**
 * `place` answers where the hermit is, as the server knows it; by default as `where` says. `areaB`, when given, answers
 * the read of depth 1.
 */
function mockWorld(
  where: Where,
  place?: () => Response,
  areaB?: (body: () => Response) => Response | Promise<Response>,
  more: Record<string, () => Response | Promise<Response>> = {},
) {
  function held(areaId: string) {
    return Object.keys(where).filter((id) => where[id] === areaId);
  }
  function area(id: string, name: string) {
    return {
      ...{ id, resourceKind: 'area', version: 1, name, time: 0 },
      children: [...held(id), WALL],
      ...(hermitIsMine && where[HERMIT] === id ? { activeEntity: { entity: HERMIT } } : {}),
    };
  }
  const routes: Record<string, () => Response | Promise<Response>> = {
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 1, children: [AREA_A, AREA_B] }),
    [`GET /api/world/where?entity=${enc(HERMIT)}&from=${enc(AREA_A)}`]:
      place ?? (() => json(200, { game: GAME, area: where[HERMIT] ?? AREA_B })),
    ...more,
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
    routes[`GET /api/world/log?area=${enc(id)}&after=0&limit=5&kind=snapshot`] = () =>
      json(200, SNAPSHOT_LOG);
    routes[`GET /api/world/log?area=${enc(id)}&after=1&limit=500`] = () => json(200, EMPTY_LOG);
  }
  if (areaB) {
    const key = `GET /api/world/resources/${enc(AREA_B)}`;
    const body = routes[key] as () => Response;
    routes[key] = () => areaB(body);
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
  const view = renderAt(pathOf(uuidPadded(12)));
  const heading = await screen.findByRole(
    'heading',
    { level: 1, name: 'Depth 0' },
    { timeout: 4000 },
  );
  expect(heading).toBeInTheDocument();
  await waitFor(() => expect(markOf(HERMIT)).not.toBeNull());
  act(() => StubWebSocket.last.open());
  act(() => StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
  return view;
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

function openChatWindow() {
  fireEvent.click(screen.getByRole('button', { name: /^Chat/ }));
}

function type(name: string, value: string) {
  fireEvent.change(screen.getByRole('textbox', { name }), { target: { value } });
}

function followHermit() {
  fireEvent.click(markOf(HERMIT));
  fireEvent.click(screen.getByRole('button', { name: 'Follow' }));
}

describe('a spectator who is not following', () => {
  it('can open the chat, with the cursor in its field', async () => {
    mockWorld({ [HERMIT]: AREA_A, [MOUSE]: AREA_A });
    await openDepthZero();
    openChatWindow();
    const chat = screen.getByRole('region', { name: 'Chat' });
    expect(within(chat).getByRole('textbox', { name: 'Chat message' })).toHaveFocus();
  });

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

/** Follows the hermit on depth 0, with an edit of their one message and a text both unsent. */
async function startTyping(where: Where) {
  const said = { id: 1, revision: 1, speaker: ALICE.username, text: 'hi' };
  const api = mockWorld(where, undefined, undefined, {
    [`GET /api/chat/games/${enc(GAME)}/messages`]: () =>
      json(200, { messages: [{ ...said, sentAt: '2026-12-31T10:00:00Z' }] }),
  });
  await openDepthZero();
  followHermit();
  act(() => StubWebSocket.last.receive({ type: 'subscribed', area: AREA_A }));
  openChatWindow();
  fireEvent.click(await screen.findByRole('button', { name: 'Edit' }));
  type('Edit message', 'hi, all');
  type('Chat message', 'half typed');
  return api;
}

describe('a spectator who follows an entity', () => {
  it('keeps the game’s chat across the stairs: messages, unsent text and open edit', async () => {
    const where: Where = { [HERMIT]: AREA_A, [MOUSE]: AREA_A };
    const api = await startTyping(where);
    where[HERMIT] = AREA_B;
    hermitLeavesDepthZero();
    await screen.findByRole('heading', { level: 1, name: 'Depth 1' });
    openChatWindow();
    expect(screen.getByRole('textbox', { name: 'Edit message' })).toHaveValue('hi, all');
    expect(screen.getByRole('textbox', { name: 'Edit message' })).not.toHaveFocus();
    expect(screen.getByRole('textbox', { name: 'Chat message' })).toHaveValue('half typed');
    expect(api.unmatched.filter((key) => key.includes('/api/chat/'))).toEqual([]);
  });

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
    const fitted = viewBox();
    followHermit();
    expect(viewBox()).not.toBe(fitted);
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

function screenText() {
  return screen.queryByText(/^(Going (up|down) to|Taking the stairs)/);
}

/** The picture behind those words. */
function scene() {
  return document.querySelector('.stairs-screen img')?.getAttribute('src');
}

/** The user's hermit beside the stairs down of depth 0, which it then takes. */
function playerWorld(place?: () => Response, areaB?: Parameters<typeof mockWorld>[2]) {
  hermitIsMine = true;
  const where: Where = { [HERMIT]: AREA_A, [STAIRS]: AREA_A, [MOUSE]: AREA_A };
  mockWorld(where, place, areaB);
  return where;
}

/** Reads of depth 1 that answer only once `load` is called. */
function held() {
  const waiting: (() => void)[] = [];
  let loaded = false;
  function areaB(body: () => Response) {
    return new Promise<Response>((resolve) => {
      if (loaded) resolve(body());
      else waiting.push(() => resolve(body()));
    });
  }
  function load() {
    loaded = true;
    for (const answer of waiting.splice(0)) answer();
  }
  return { areaB, load };
}

/** The server puts the hermit into depth 1, and the socket says so. */
function arrive(where: Where) {
  where[HERMIT] = AREA_B;
  act(() => StubWebSocket.last.open());
  act(() => StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
  act(() => StubWebSocket.last.receive({ type: 'reload', area: AREA_B }));
}

/** The user's hermit is sent down the stairs of depth 0, on the fake clock; `answer` is what the server says to it. */
async function takeStairs() {
  hermitIsMine = true;
  const where: Where = { [HERMIT]: AREA_A, [STAIRS]: AREA_A, [MOUSE]: AREA_A };
  const asked: ((response: Response) => void)[] = [];
  mockWorld(where, undefined, undefined, {
    'GET /api/world/options': () =>
      json(200, {
        time: 0,
        options: [{ type: 'traverse', params: { stairs: STAIRS }, distance: 0, reach: 1 }],
      }),
    'POST /api/world/intents': () => new Promise<Response>((resolve) => asked.push(resolve)),
  });
  await openDepthZero();
  const button = await screen.findByRole('button', { name: 'Take stairs' });
  await waitFor(() => expect(button).toBeEnabled());
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
  fireEvent.click(button);
  return { where, answer: (response: Response) => asked[0]!(response) };
}

/** Lets `ms` pass on the fake clock. */
function pass(ms: number) {
  return act(() => vi.advanceTimersByTimeAsync(ms));
}

describe('the loading screen on the stairs', () => {
  afterEach(() => vi.useRealTimers());

  it('stays from the departure, across the change of page, until the arrival', async () => {
    const slow = held();
    const where = playerWorld(undefined, slow.areaB);
    await openDepthZero();
    where[HERMIT] = null;
    hermitLeavesDepthZero();
    await waitFor(() => expect(currentLocation()).toBe(pathOf(uuidPadded(13))));
    expect(screenText()).toHaveTextContent('Going down to Depth 1…');
    expect(screenText()?.closest('[role="status"]')).not.toBeNull();
    expect(screen.queryByText('Loading area…')).toBeNull();

    await act(async () => slow.load());
    expect(await screen.findByRole('heading', { level: 1, name: 'Depth 1' })).toBeInTheDocument();
    expect(screenText()).not.toBeNull();

    arrive(where);
    await waitFor(() => expect(markOf(HERMIT)).not.toBeNull());
    expect(screenText()).toBeNull();
  });

  it('is up while the server makes the next area, before it says that the character left', async () => {
    const { where, answer } = await takeStairs();
    await pass(200);
    expect(screenText()).toBeNull();
    await pass(200);
    expect(screenText()).toHaveTextContent('Going down to Depth 1…');
    const first = scene();
    await pass(30_000);
    expect(screenText()).not.toBeNull();

    where[HERMIT] = null;
    await act(async () => answer(json(200, { area: AREA_A, time: 1, logSeq: 2, version: 2 })));
    expect(screenText()).not.toBeNull();
    hermitLeavesDepthZero();
    await pass(100);
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
    expect(scene()).toBe(first);
  });

  it('goes when the server refuses the stairs', async () => {
    const { answer } = await takeStairs();
    await pass(1_000);
    expect(screenText()).not.toBeNull();
    await act(async () => answer(json(409, { error: 'too far' })));
    expect(screenText()).toBeNull();
  });

  it('goes when something kept the character from leaving', async () => {
    const { answer } = await takeStairs();
    await pass(1_000);
    await act(async () => answer(json(200, { area: AREA_A, time: 1, logSeq: 2, version: 2 })));
    expect(screenText()).not.toBeNull();
    act(() =>
      StubWebSocket.last.receive({
        type: 'changes',
        area: AREA_A,
        changes: [{ id: HERMIT, resourceKind: 'entity', version: 2, set: { hp: 3 } }],
      }),
    );
    expect(screenText()).toBeNull();
  });

  it('keeps one scene all the way, and takes another the next time', async () => {
    vi.spyOn(Math, 'random').mockReturnValue(0);
    async function cross() {
      const slow = held();
      const where = playerWorld(undefined, slow.areaB);
      const view = await openDepthZero();
      where[HERMIT] = null;
      hermitLeavesDepthZero();
      await waitFor(() => expect(currentLocation()).toBe(pathOf(uuidPadded(13))));
      const departing = scene();
      await act(async () => slow.load());
      await screen.findByRole('heading', { level: 1, name: 'Depth 1' });
      expect(scene()).toBe(departing);
      view.unmount();
      return departing;
    }
    const first = await cross();
    expect(first).toMatch(/\.svg/);
    expect(await cross()).not.toBe(first);
  });

  it('goes when the character does not arrive', async () => {
    const where = playerWorld();
    await openDepthZero();
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    where[HERMIT] = null;
    hermitLeavesDepthZero();
    await pass(1_000);
    expect(screenText()).not.toBeNull();
    await pass(10_000);
    expect(screenText()).toBeNull();
  });

  it('goes when the character is given up as lost on the page it left', async () => {
    playerWorld(() => json(503, { error: 'down' }));
    await openDepthZero();
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    hermitLeavesDepthZero();
    await pass(200);
    expect(screenText()).toBeNull();
    await pass(200);
    expect(screenText()).not.toBeNull();
    await pass(10_000);
    expect(screenText()).toBeNull();
  });

  it('does not show when the server knows of no place it went to, as after a death', async () => {
    const place = vi.fn(() => json(404, { error: 'unknown entity' }));
    playerWorld(place);
    await openDepthZero();
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    hermitLeavesDepthZero();
    await pass(1_000);
    expect(place).toHaveBeenCalledOnce();
    expect(screenText()).toBeNull();
  });

  it('gives way when the area cannot be loaded', async () => {
    const where = playerWorld(undefined, () => json(500, { error: 'boom' }));
    await openDepthZero();
    where[HERMIT] = null;
    hermitLeavesDepthZero();
    await waitFor(() => expect(document.querySelector('.form-error')).not.toBeNull());
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
    expect(screenText()).toBeNull();
  });

  it('does not show for a spectator who follows another creature', async () => {
    const where: Where = { [HERMIT]: AREA_A, [STAIRS]: AREA_A, [MOUSE]: AREA_A };
    mockWorld(where);
    await openDepthZero();
    followHermit();
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    where[HERMIT] = null;
    hermitLeavesDepthZero();
    await pass(1_000);
    expect(currentLocation()).toBe(pathOf(uuidPadded(13)));
    expect(screenText()).toBeNull();
  });

  it('does not show in a replay', async () => {
    playerWorld(() => json(503, { error: 'down' }));
    await openDepthZero();
    fireEvent.click(screen.getByRole('button', { name: 'Replay' }));
    await screen.findByRole('region', { name: 'Replay controls' });
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    hermitLeavesDepthZero();
    await pass(1_000);
    expect(screenText()).toBeNull();
  });
});
