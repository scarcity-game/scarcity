import { screen, waitFor, act } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { openGameTab } from '../test/gameTab.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';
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

function mockWorld(extra: Record<string, (() => Response) | Array<() => Response>> = {}) {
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
          state: { name: 'Test area' },
        },
      ]),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, {
        id: GAME,
        resourceKind: 'game',
        version: 2,
        children: [AREA],
        state: { name: 'Test area' },
      }),
    [`GET /api/world/resources/${enc(GAME)}/children?type=area`]: () => page([areaRes]),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, areaRes),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () =>
      page([pillar, orbiter(1, 8, 4)]),
    ...extra,
    // The log store's first request is a one-entry probe for first and last.
    [`GET /api/world/log?area=${enc(AREA)}&after=0&limit=1`]:
      extra[LOG_PATH(0)] ?? (() => logPage([])),
  });
}

describe('area view log follows logSeq', () => {
  it('a changes message with logSeq reads the log once and shows the new entry', async () => {
    const api = mockWorld({
      [LOG_PATH(0)]: () => logPage([logEntry(1)]),
      // The read on going live finds nothing; the one after logSeq finds entry 2.
      [LOG_PATH(1)]: [
        () => logPage([]),
        () => logPage([logEntry(2, { root: 2, actionInProgress: { type: 'wait', seq: 2 } })]),
      ],
    });
    renderAt(AREA_PATH);
    const logPanel = await screen.findByRole('region', { name: 'Messages' });
    openGameTab();
    await waitFor(() => expect(logPanel.querySelector('[data-seq="1"]')).not.toBeNull());

    function logRequests(after: number) {
      return api.requests.filter(
        (request) => request.path === `/api/world/log?area=${enc(AREA)}&after=${after}&limit=500`,
      ).length;
    }

    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));

    // Going live reads once.
    await waitFor(() => expect(logRequests(1)).toBe(1));

    // Wait 300 ms
    await new Promise((resolve) => setTimeout(resolve, 300));

    const before = logRequests(1);

    act(() => ws.receive({ type: 'changes', area: AREA, logSeq: 2, changes: [] }));

    await waitFor(() => expect(logPanel.querySelector('[data-seq="2"]')).not.toBeNull());
    expect(logRequests(1)).toBe(before + 1);
  });

  it('3 s of silence on a live socket after a logSeq causes no log request', async () => {
    const api = mockWorld({
      [LOG_PATH(0)]: () => logPage([logEntry(1)]),
      [LOG_PATH(1)]: () => logPage([]),
    });

    renderAt(AREA_PATH);
    const logPanel = await screen.findByRole('region', { name: 'Messages' });
    openGameTab();
    await waitFor(() => expect(logPanel.querySelector('[data-seq="1"]')).not.toBeNull());

    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));

    // Wait 300 ms
    await new Promise((resolve) => setTimeout(resolve, 300));

    // Receive a checksum with logSeq = 1
    act(() => ws.receive({ type: 'checksum', area: AREA, checksum: '00000000', logSeq: 1 }));

    const count = api.requests.filter((request) =>
      request.path.startsWith('/api/world/log'),
    ).length;

    // Wait 3000 ms (3 seconds)
    await new Promise((resolve) => setTimeout(resolve, 3000));

    expect(api.requests.filter((request) => request.path.startsWith('/api/world/log')).length).toBe(
      count,
    );
  }, 10000);
});
