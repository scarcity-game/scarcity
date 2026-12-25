import { act, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const ELSEWHERE = 'area:00000000-0000-4000-8000-000000000003';
const HERO = 'entity:00000000-0000-4000-8000-000000000006';
const GOBLIN = 'entity:00000000-0000-4000-8000-000000000007';
const GAME_PATH = '/games/00000000-0000-4000-8000-000000000001';
const AREA_PATH = `${GAME_PATH}/areas/00000000-0000-4000-8000-000000000002`;
const STUCK_TURN = `/api/world/games/${encodeURIComponent(GAME)}/stuck-turn`;
const LONG = 20_000;

const mine = { kind: 'user', sub: ALICE.id };
const service = { kind: 'service', principal: 'brawler' };

function entity(id: string, name: string, keys: object) {
  return {
    ...{ id, resourceKind: 'entity', version: 1, children: [], name, position: { x: 1, y: 1 } },
    ...keys,
  };
}
const hero = entity(HERO, 'alice', { entityKind: 'player', actions: ['wait'], controller: mine });
const goblin = entity(GOBLIN, 'goblin', { entityKind: 'mob', controller: service });

function turnOf(id: string) {
  return { entity: id, controller: id === HERO ? mine : service, since: 0 };
}
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

interface World {
  answers: (() => Response)[];
  children?: (typeof goblin & { remembered?: boolean })[];
  /** Whose turn it is, when it is in sight. */
  active?: string;
}

function openWorld({ answers, children = [hero, goblin], active }: World, path = AREA_PATH) {
  const area = {
    ...{ id: AREA, resourceKind: 'area', version: 3, name: 'Arena', time: 10 },
    children: children.map(({ id }) => id),
    ...(active === undefined ? {} : { activeEntity: turnOf(active) }),
  };
  const owner = { sub: ALICE.id, username: ALICE.username };
  const areas = [AREA, ELSEWHERE];
  const api = mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${encodeURIComponent(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 2, children: areas, name: 'G', owner }),
    'GET /api/world/resources': () => page([]),
    [`GET /api/world/resources/${encodeURIComponent(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${encodeURIComponent(AREA)}/children`]: () => page(children),
    'GET /api/world/log': () => json(200, { entries: [], first: null, last: null }),
    [`GET ${STUCK_TURN}`]: answers,
  });
  renderAt(path);
  return { asked: () => api.requests.filter((request) => request.path === STUCK_TURN).length };
}

async function wait(ms: number) {
  await act(() => vi.advanceTimersByTimeAsync(ms));
}

function notice() {
  return screen.queryByText('You found a bug:')?.parentElement ?? null;
}

function stuck() {
  return json(200, { stuck: true, entity: GOBLIN });
}
function unseen() {
  return json(200, { stuck: true });
}
function fine() {
  return json(200, { stuck: false });
}
function down() {
  return json(503, {});
}

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true });
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('a turn that a bug keeps from being taken', () => {
  it('is told, by name, once the server says it is stuck', async () => {
    const world = openWorld({ answers: [fine, stuck], active: GOBLIN });
    await screen.findByText('Not your turn');
    await wait(4000);
    expect(world.asked()).toBe(1);
    expect(notice()).toBeNull();
    await wait(6000);
    expect(notice()).toHaveTextContent(
      "You found a bug: the goblin can't take its turn. The game is stuck; we have been told.",
    );
  });

  it('is told until the turn is taken', async () => {
    const world = openWorld({ answers: [stuck], active: GOBLIN });
    await screen.findByText('Not your turn');
    await wait(4000);
    expect(notice()).not.toBeNull();
    const set = { activeEntity: turnOf(HERO) };
    const changes = [{ id: AREA, resourceKind: 'area', version: 4, set }];
    act(() => StubWebSocket.last.open());
    act(() => StubWebSocket.last.receive({ type: 'changes', area: AREA, changes }));
    await waitFor(() => expect(screen.getByText('Your turn')).toBeInTheDocument());
    expect(notice()).toBeNull();
    const asked = world.asked();
    await wait(LONG);
    expect(world.asked()).toBe(asked);
  });

  it('goes when the server no longer says so, not when it has no answer', async () => {
    openWorld({ answers: [stuck, down, fine], active: GOBLIN });
    await screen.findByText('Not your turn');
    await wait(4000);
    expect(notice()).not.toBeNull();
    await wait(5500);
    expect(notice()).not.toBeNull();
    await wait(5500);
    expect(notice()).toBeNull();
  });
});

describe('whose turn is stuck, and who is told', () => {
  it('names no creature that is out of sight', async () => {
    openWorld({ answers: [unseen], children: [hero] });
    await screen.findByText('Not your turn');
    await wait(4000);
    expect(notice()).toHaveTextContent("You found a bug: a creature can't take its turn.");
  });

  it('names no creature that is only remembered', async () => {
    openWorld({ answers: [stuck], children: [hero, { ...goblin, remembered: true }] });
    await screen.findByText('Not your turn');
    await wait(4000);
    expect(notice()).toHaveTextContent("You found a bug: a creature can't take its turn.");
  });

  it('says nothing while the service is down, however long it takes', async () => {
    const world = openWorld({ answers: [fine], active: GOBLIN });
    await screen.findByText('Not your turn');
    await wait(LONG);
    expect(world.asked()).toBeGreaterThan(2);
    expect(notice()).toBeNull();
  });

  it('is not asked about on the own turn', async () => {
    const world = openWorld({ answers: [stuck], active: HERO });
    await screen.findByText('Your turn');
    await wait(LONG);
    expect(world.asked()).toBe(0);
  });

  it("tells the game's owner whose character is on its way between two areas", async () => {
    openWorld({ answers: [unseen], children: [goblin] });
    await screen.findByRole('heading', { level: 1, name: 'Arena' });
    await wait(100); // the game, which says whose it is, may come after the area
    await wait(4000);
    expect(notice()).not.toBeNull();
  });

  it("tells it on the game's page, which looks for the character", async () => {
    openWorld({ answers: [unseen] }, GAME_PATH);
    await screen.findByText(/Looking for the area/);
    await wait(4000);
    expect(notice()).not.toBeNull();
  });
});
