import { screen, waitFor, within, act, fireEvent } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, problem, storeTestSession } from '../test/mockApi.ts';
import { openGameTab } from '../test/gameTab.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';
import { checksumHex, versionChecksum } from '../resources/versionChecksum.ts';
import { showEveryMessage } from '../test/showEveryMessage.ts';

beforeEach(showEveryMessage);

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const PILLAR = 'entity:00000000-0000-4000-8000-000000000003';
const ORBITER = 'entity:00000000-0000-4000-8000-000000000004';
const enc = encodeURIComponent;
const GAME_PATH = '/games/00000000-0000-4000-8000-000000000001';
const AREA_PATH = `${GAME_PATH}/areas/00000000-0000-4000-8000-000000000002`;

const areaRes = {
  id: AREA,
  resourceKind: 'area',
  version: 3,
  children: [PILLAR, ORBITER],
  name: 'Test room',
  time: 1042.0,
};
const pillar = {
  id: PILLAR,
  resourceKind: 'entity',
  version: 1,
  children: [],
  ...{ entityKind: 'fixed', name: 'pillar', position: { x: 5, y: 4 } },
};
function orbiter(version: number, x: number, y: number) {
  return {
    id: ORBITER,
    resourceKind: 'entity',
    version,
    children: [],
    ...{ entityKind: 'mob', name: 'orbiter', position: { x, y } },
  };
}

function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

function logEntry(seq: number, extra: Record<string, unknown> = {}) {
  return {
    seq,
    area: AREA,
    time: 1042 + seq,
    kind: 'action-start',
    cause: null,
    root: seq,
    resource: ORBITER,
    actionInProgress: { type: 'throw', seq },
    draws: [],
    changes: [],
    ...extra,
  };
}
function logPage(entries: unknown[]) {
  return json(200, {
    entries,
    first: entries.length ? 1 : null,
    last: entries.length ? (entries[entries.length - 1] as { seq: number }).seq : null,
  });
}
function LOG_PATH(after: number) {
  return `GET /api/world/log?area=${enc(AREA)}&after=${after}&limit=500`;
}

function mockWorld(extra: Record<string, () => Response> = {}) {
  return mockApi({
    [LOG_PATH(0)]: () => logPage([]),
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources?type=game`]: () =>
      page([
        {
          id: GAME,
          resourceKind: 'game',
          version: 2,
          children: [AREA],
          name: 'Test area',
        },
      ]),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, {
        id: GAME,
        resourceKind: 'game',
        version: 2,
        children: [AREA],
        name: 'Test area',
      }),
    [`GET /api/world/resources/${enc(GAME)}/children?type=area`]: () => page([areaRes]),
    [`GET /api/world/resources?type=area&game=${enc(GAME)}&size=50&page=0`]: () =>
      json(200, { items: [areaRes], page: 0, size: 50, total: 1 }),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, areaRes),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () =>
      page([pillar, orbiter(1, 8, 4)]),
    ...extra,
    // The log store's first request is a one-entry probe for first and last.
    [`GET /api/world/log?area=${enc(AREA)}&after=0&limit=1`]:
      extra[LOG_PATH(0)] ?? (() => logPage([])),
  });
}

type Api = ReturnType<typeof mockWorld>;

/** Every request to a path starting with `prefix` carried the session's token. */
function expectAuthorized(api: Api, prefix: string) {
  for (const request of api.requests.filter((candidate) => candidate.path.startsWith(prefix))) {
    expect(request.headers.get('Authorization')).toBe('Bearer jwt-alice');
  }
}

async function expectLoaded(api: Api, orbiterMark: () => Element | null) {
  // First test in the file: allow for module cold start under parallel load.
  expect(
    await screen.findByRole('heading', { level: 1, name: 'Test room' }, { timeout: 4000 }),
  ).toBeInTheDocument();
  await waitFor(() => expect(orbiterMark()).toHaveAttribute('cx', '8'));
  expect(orbiterMark()).toHaveAttribute('cy', '-4');
  expectAuthorized(api, '/api/world');
}

// Socket: auth first, subscribe only after ready.
function expectSubscribesAfterReady(ws: StubWebSocket) {
  expect(ws.url).toMatch(/^ws:\/\/.*\/api\/subscriptions\/ws\?area=/);
  expect(ws.url.endsWith(`?area=${AREA}`)).toBe(true);
  act(() => ws.open());
  expect(ws.sent).toEqual([{ type: 'auth', token: 'jwt-alice' }]);
  act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
  expect(ws.sent.at(-1)).toEqual({ type: 'subscribe', area: AREA });
  expect(screen.getByRole('status')).toHaveTextContent('Live');
}

/** How often a resource was read; the sheet of what is selected is read again when it changes. */
function resourceReads(api: ReturnType<typeof mockApi>) {
  return api.requests.filter(({ path }) => path.startsWith('/api/world/resources')).length;
}

async function expectOrbiterMoves(api: Api, ws: StubWebSocket, orbiterMark: () => Element | null) {
  // A checksum of what we hold: no resync, no extra GETs.
  const before = resourceReads(api);
  act(() =>
    ws.receive({
      type: 'checksum',
      area: AREA,
      checksum: checksumHex(
        versionChecksum([
          [AREA, 3],
          [PILLAR, 1],
          [ORBITER, 1],
        ]),
      ),
    }),
  );
  expect(resourceReads(api)).toBe(before);

  // A tick: the orbiter moves to (5, 7), which is drawn at y = 8 - 7 = 1.
  act(() =>
    ws.receive({
      type: 'changes',
      area: AREA,
      changes: [
        {
          id: ORBITER,
          resourceKind: 'entity',
          version: 2,
          set: { position: orbiter(2, 5, 7).position },
        },
      ],
    }),
  );
  expect(orbiterMark()).toHaveAttribute('cx', '5');
  expect(orbiterMark()).toHaveAttribute('cy', '-7');
  // Selected, the orbiter's panel shows the new position.
  fireEvent.click(orbiterMark()!.closest('[data-entity-id]')!);
  const panel = within(screen.getByRole('complementary', { name: 'Inspector' }));
  expect(panel.getByText('(5, 7) m')).toBeInTheDocument();
  expect(resourceReads(api)).toBe(before); // patch applied without a GET
}

/** Opens the socket and says ready. */
function goLive(ws: StubWebSocket) {
  act(() => ws.open());
  act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
}

describe('area view', () => {
  it('loads the area, shows it, subscribes after ready and moves the orbiter on changes', async () => {
    const api = mockWorld();
    const { container } = renderAt(AREA_PATH);
    function orbiterMark() {
      return container.querySelector(`[data-entity-id="${ORBITER}"] circle`);
    }

    await expectLoaded(api, orbiterMark);
    const ws = StubWebSocket.last;
    expectSubscribesAfterReady(ws);
    await expectOrbiterMoves(api, ws, orbiterMark);
  });

  it('shows the area time and jumps to the new one from an area change', async () => {
    mockWorld();
    renderAt(AREA_PATH);
    await screen.findByRole('heading', { level: 1, name: 'Test room' });
    await waitFor(() => expect(screen.getByRole('timer')).toHaveTextContent('game time 17:22'));
    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
    act(() =>
      ws.receive({
        type: 'changes',
        area: AREA,
        changes: [
          {
            id: AREA,
            resourceKind: 'area',
            version: 4,
            set: { time: 7.0 },
          },
        ],
      }),
    );
    await waitFor(() => expect(screen.getByRole('timer')).toHaveTextContent('game time 7 s'));
  });

  it('leaving the page closes the socket', async () => {
    mockWorld();
    renderAt(AREA_PATH);
    await screen.findByRole('heading', { level: 1, name: 'Test room' });
    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
    act(() => screen.getByRole('button', { name: 'Log out' }).click());
    await waitFor(() => expect(ws.closed).toBe(true));
  });

  it('a 4401 close sends the player back to login once the session is over', async () => {
    mockWorld({ 'POST /api/auth/refresh': () => problem(401) });
    renderAt(AREA_PATH);
    await screen.findByRole('heading', { level: 1, name: 'Test room' });
    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.serverClose(4401));
    await waitFor(() => expect(currentLocation()).toMatch(/^\/login/));
    expect(StubWebSocket.instances).toHaveLength(1);
  });
});

describe('games and game views', () => {
  it('lists games and opens one, which lists its only area to pick', async () => {
    mockWorld();
    renderAt('/games');
    const link = await screen.findByRole('link', { name: 'Test area' });
    expect(link).toHaveAttribute('href', GAME_PATH);
    expect(screen.getByText(GAME)).toBeInTheDocument();
    act(() => link.click());
    const areaLink = await screen.findByRole('link', { name: 'Test room' });
    expect(currentLocation()).toBe(GAME_PATH);
    act(() => areaLink.click());
    expect(await screen.findByRole('heading', { level: 1, name: 'Test room' })).toBeInTheDocument();
    expect(currentLocation()).toBe(AREA_PATH);
    expect(currentLocation()).not.toMatch(/:|%3A/i);
    expect(screen.getByRole('link', { name: 'Back to game' })).toHaveAttribute('href', GAME_PATH);
    expect(screen.getByRole('link', { name: 'Areas' })).toHaveAttribute(
      'href',
      `${GAME_PATH}/areas`,
    );
  });

  it('still opens an old-style link that carries the prefixes', async () => {
    const api = mockWorld();
    renderAt(`/games/${enc(GAME)}/areas/${enc(AREA)}`);
    expect(await screen.findByRole('heading', { level: 1, name: 'Test room' })).toBeInTheDocument();
    expect(api.requests.some((request) => request.path.includes('game%3Agame'))).toBe(false);
    expect(StubWebSocket.last.url.endsWith(`/ws?area=${AREA}`)).toBe(true);
  });

  it('shows not-found for a segment with the wrong prefix', async () => {
    const api = mockWorld();
    renderAt(`/games/${enc(AREA)}`);
    expect(await screen.findByRole('heading', { level: 1, name: 'Not found' })).toBeInTheDocument();
    expect(api.requests.filter((request) => request.path.startsWith('/api/world'))).toHaveLength(0);
  });

  it('shows not-found for an area segment with the wrong prefix', async () => {
    const api = mockWorld();
    renderAt(`/games/${enc(GAME)}/areas/${enc(GAME)}`);
    expect(await screen.findByRole('heading', { level: 1, name: 'Not found' })).toBeInTheDocument();
    expect(api.requests.filter((request) => request.path.startsWith('/api/world'))).toHaveLength(0);
  });

  it('shows the log, reads new entries when the socket goes live, highlights the entity and stops on close', async () => {
    const api = mockWorld({
      [LOG_PATH(0)]: () =>
        logPage([
          logEntry(1, {
            draws: [
              { for: 'behaviour', dist: 'categorical', weights: [2.0, 1.0], u: 0.7, value: 1 },
            ],
          }),
        ]),
      [LOG_PATH(1)]: () =>
        logPage([logEntry(2, { root: 2, actionInProgress: { type: 'wait', seq: 2 } })]),
    });
    const { container, unmount } = renderAt(AREA_PATH);
    const logPanel = await screen.findByRole('region', { name: 'Messages' });
    openGameTab();
    await waitFor(() => expect(logPanel.querySelector('[data-seq="1"]')).not.toBeNull());
    expect(
      within(logPanel).getByText('behaviour: categorical weights=[2, 1] u=0.7 -> value=1'),
    ).toBeInTheDocument();
    expectAuthorized(api, '/api/world/log');

    // Going live reads the log once (until then it polls every 5 s), which brings entry 2.
    goLive(StubWebSocket.last);
    await waitFor(() => expect(logPanel.querySelector('[data-seq="2"]')).not.toBeNull());

    await expectHoverRingsEntity(container, logPanel);
    await expectPollingStopsOnClose(api, unmount);
  });
});

/** Hovering an entry rings its entity in the room. */
async function expectHoverRingsEntity(container: HTMLElement, logPanel: HTMLElement) {
  await waitFor(() =>
    expect(container.querySelector(`[data-entity-id="${ORBITER}"]`)).not.toBeNull(),
  );
  fireEvent.mouseOver(logPanel.querySelector('[data-seq="1"]') as HTMLElement);
  expect(container.querySelector(`[data-entity-id="${ORBITER}"] .highlight-ring`)).not.toBeNull();
  fireEvent.mouseOut(logPanel.querySelector('[data-seq="1"]') as HTMLElement);
  expect(container.querySelector('.highlight-ring')).toBeNull();
}

/** Closing the view stops the polling. */
async function expectPollingStopsOnClose(api: Api, unmount: () => void) {
  unmount();
  function logRequests() {
    return api.requests.filter((request) => request.path.startsWith('/api/world/log')).length;
  }
  const count = logRequests();
  await new Promise((resolve) => setTimeout(resolve, 1300));
  expect(logRequests()).toBe(count);
}
