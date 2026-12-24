import { screen, waitFor, act } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { openGameTab } from '../test/gameTab.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { writePreference } from '../prefs/store.ts';
import { showEveryMessage } from '../test/showEveryMessage.ts';

beforeEach(showEveryMessage);
// These tests sample frames of an advance, so they play at the unhurried 1 s.
beforeEach(() => writePreference(PREFS.animationDuration, 1000));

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

const history = logEntry(1, { kind: 'action-end', actionInProgress: { type: 'wait', seq: 1 } });
const newEntries = [
  logEntry(2, {
    kind: 'intent',
    time: 1042,
    controller: { kind: 'service', principal: 'orbital' },
    actionSpec: { type: 'step', params: { to: { x: 4, y: 4 } } },
  }),
  logEntry(3, {
    kind: 'action-start',
    time: 1042,
    cause: 2,
    root: 2,
    actionInProgress: { type: 'step', seq: 3 },
  }),
  logEntry(4, {
    kind: 'action-end',
    time: 1043,
    cause: 3,
    root: 2,
    actionInProgress: { type: 'step', params: { to: { x: 4, y: 4 } }, seq: 3 },
    result: { to: { x: 4, y: 4 }, reached: true, stoppedAt: { x: 4, y: 4 } },
    changes: [{ id: ORBITER, type: 'entity', op: 'changed', version: 2, state: orbiter(2, 4, 4) }],
  }),
];

/** Opens the view on the history, with the socket live; the orbiter is at x = 8. */
async function openLiveView() {
  mockWorld({
    [LOG_PATH(0)]: () => logPage([history]),
    [LOG_PATH(1)]: [() => logPage([]), () => logPage(newEntries)],
  });
  const { container } = renderAt(AREA_PATH);
  function mark(container: HTMLElement) {
    return container.querySelector(`[data-entity-id="${ORBITER}"] circle`);
  }
  await waitFor(() => expect(mark(container)).toHaveAttribute('cx', '8'));
  openGameTab();
  const ws = StubWebSocket.last;
  act(() => ws.open());
  act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
  await new Promise((resolve) => setTimeout(resolve, 100));
  return { container, ws, mark };
}

/** Every x the room draws for the orbiter, from now until `stop()`. */
function recordOrbiterX(container: HTMLElement, mark: (container: HTMLElement) => Element | null) {
  const seen: number[] = [];
  const observer = new MutationObserver(() => {
    const cx = mark(container)?.getAttribute('cx');
    if (cx != null) seen.push(Number(cx));
  });
  observer.observe(container, { attributes: true, subtree: true, childList: true });
  return { seen, stop: () => observer.disconnect() };
}

function receiveAdvance(ws: StubWebSocket) {
  act(() =>
    ws.receive({
      type: 'changes',
      area: AREA,
      logSeq: 4,
      changes: [
        { id: AREA, resourceKind: 'area', version: 4, set: { time: 1043.0 } },
        {
          id: ORBITER,
          resourceKind: 'entity',
          version: 2,
          set: { position: orbiter(2, 4, 4).position },
        },
      ],
    }),
  );
}

describe('area view animates an advance', () => {
  it('shows the new game time at once, and walks the orbiter to its end state over the advance', async () => {
    const { container, ws, mark } = await openLiveView();
    const recording = recordOrbiterX(container, mark);

    receiveAdvance(ws);
    // The readout jumps with the update; it does not step through the entries' times.
    expect(screen.getByRole('timer')).toHaveTextContent('game time 17:23');

    // The orbiter ends at its end state ...
    await waitFor(() => expect(mark(container)).toHaveAttribute('cx', '4'), { timeout: 2000 });
    await new Promise((resolve) => setTimeout(resolve, 100));
    recording.stop();
    expect(mark(container)).toHaveAttribute('cx', '4');
    // ... after having been drawn on the way, never past either end.
    expect(recording.seen.some((cx) => cx > 4 && cx < 8)).toBe(true);
    expect(Math.min(...recording.seen)).toBeGreaterThanOrEqual(4);
    expect(Math.max(...recording.seen)).toBeLessThanOrEqual(8);
    // The panel and the readout show the truth throughout.
    expect(screen.getByRole('timer')).toHaveTextContent('game time 17:23');
    // The log panel shows the intent line.
    expect(container.querySelector('[data-seq="2"] .log-what')).toHaveTextContent(
      'orbital chose step',
    );
  });

  it('does not animate the history read when the view opens', async () => {
    mockWorld({
      [LOG_PATH(0)]: () => logPage([history, ...newEntries]),
      [LOG_PATH(4)]: () => logPage([]),
    });
    const { container } = renderAt(AREA_PATH);
    function mark(container: HTMLElement) {
      return container.querySelector(`[data-entity-id="${ORBITER}"] circle`);
    }
    await screen.findByRole('region', { name: 'Messages' });
    openGameTab();
    await waitFor(() => expect(container.querySelector('[data-seq="4"]')).not.toBeNull());
    expect(mark(container)).toHaveAttribute('cx', '8');
    expect(container.querySelector('[data-acting]')).toBeNull();
  });

  it('does not wait for log entries the character did not see', async () => {
    mockWorld({
      [LOG_PATH(0)]: () => logPage([history]),
      [LOG_PATH(1)]: [() => logPage([]), () => json(200, { entries: [], first: 1, last: 4 })],
    });
    const { container } = renderAt(AREA_PATH);
    function mark(container: HTMLElement) {
      return container.querySelector(`[data-entity-id="${ORBITER}"] circle`);
    }
    await waitFor(() => expect(mark(container)).toHaveAttribute('cx', '8'));
    const ws = StubWebSocket.last;
    act(() => ws.open());
    act(() => ws.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
    await new Promise((resolve) => setTimeout(resolve, 100));
    receiveAdvance(ws);
    // Well before the 3 s the hold would otherwise last.
    await waitFor(() => expect(mark(container)).toHaveAttribute('cx', '4'), { timeout: 1500 });
  });

  it('draws no ring on the map while a log entry plays', async () => {
    const { container, ws, mark } = await openLiveView();
    receiveAdvance(ws);
    await waitFor(() => expect(mark(container)).not.toHaveAttribute('cx', '8'), { timeout: 2000 });
    expect(container.querySelector('.acting-ring')).toBeNull();
    expect(container.querySelector('[data-acting]')).toBeNull();
    await waitFor(() => expect(mark(container)).toHaveAttribute('cx', '4'), { timeout: 2000 });
  });
});
