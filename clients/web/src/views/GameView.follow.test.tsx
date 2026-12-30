import { fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { currentLocation, renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

function uuid(suffix: number) {
  return `00000000-0000-4000-8000-0000000000${suffix}`;
}
const GAME = `game:${uuid(11)}`;
const AREA_A = `area:${uuid(12)}`;
const AREA_B = `area:${uuid(13)}`;
const HERMIT = `entity:${uuid(15)}`;
const MOUSE = `entity:${uuid(16)}`;
const enc = encodeURIComponent;
const GAME_PATH = `/games/${uuid(11)}`;
function pathOf(areaUuid: string) {
  return `${GAME_PATH}/areas/${areaUuid}`;
}

function area(id: string, name: string, children: string[]) {
  return {
    id,
    resourceKind: 'area',
    version: 1,
    children,
    name,
    width: 10,
    height: 8,
    time: 0,
  };
}
function entity(id: string, entityKind: string) {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    entityKind,
    name: id,
    position: { x: 1, y: 1 },
  };
}
function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}
function logPage() {
  return json(200, { entries: [], first: null, last: null });
}
function idsOf(items: { id: string }[]) {
  return items.map((item) => item.id);
}
type Placed = { id: string; entityKind?: string };

// The filtered list the game page shows while nobody is found (Active by default).
function listRoutes(active: unknown, other: unknown): Record<string, () => Response> {
  function key(all: boolean) {
    return `GET /api/world/resources?type=area&game=${enc(GAME)}${all ? '' : '&has=activeEntity'}&size=50&page=0`;
  }
  function body(items: unknown[]) {
    return () => json(200, { items, page: 0, size: 50, total: items.length });
  }
  return { [key(false)]: body([active]), [key(true)]: body([active, other]) };
}

/**
 * The game-scoped list: one request per kind, not one per area (the entities a kind has,
 * in the areas as the game page sees them), then the area holding the one found.
 */
type Areas = { a: { id: string }; b: { id: string } };
function findRoutes({ a, b }: Areas, nowInA: () => Placed[], inB: Placed[], everyone: Placed[]) {
  const routes: Record<string, () => Response> = {};
  function inGame(kind: string) {
    return [...nowInA(), ...inB].filter((member) => member.entityKind === kind);
  }
  for (const kind of ['player', 'npc']) {
    routes[`GET /api/world/resources?type=entity&game=${enc(GAME)}&entityKind=${kind}&size=1`] =
      () => page(inGame(kind).slice(0, 1));
  }
  function holder(id: string) {
    if (idsOf(nowInA()).includes(id)) return [a];
    return idsOf(inB).includes(id) ? [b] : [];
  }
  for (const member of everyone) {
    routes[`GET /api/world/resources?type=area&game=${enc(GAME)}&child=${enc(member.id)}&size=1`] =
      () => page(holder(member.id));
  }
  return routes;
}

/**
 * Two areas holding `inA` and `inB`. `laterA` is what depth 0 holds when the game
 * page looks again (after the area view was opened with `inA`).
 */
function mockWorld(inA: Placed[], inB: Placed[], laterA = inA) {
  const areaA = area(AREA_A, 'Depth 0', idsOf(inA));
  const areaB = area(AREA_B, 'Depth 1', idsOf(inB));
  let areaViewOpened = false;
  const routes: Record<string, () => Response> = {
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, {
        id: GAME,
        resourceKind: 'game',
        version: 1,
        children: [AREA_A, AREA_B],
        name: 'Descent',
      }),
  };
  Object.assign(
    routes,
    findRoutes({ a: areaA, b: areaB }, () => (areaViewOpened ? laterA : inA), inB, [
      ...inA,
      ...laterA,
      ...inB,
    ]),
  );
  for (const [one, items] of [
    [areaA, inA],
    [areaB, inB],
  ] as const) {
    routes[`GET /api/world/resources/${enc(one.id)}`] = () => json(200, one);
    routes[`GET /api/world/resources/${enc(one.id)}/children?size=200&page=0`] = () => {
      areaViewOpened = true;
      return page(items);
    };
    routes[`GET /api/world/log?area=${enc(one.id)}&after=0&limit=1`] = logPage;
    routes[`GET /api/world/log?area=${enc(one.id)}&after=0&limit=500`] = logPage;
  }
  return { ...mockApi({ ...routes, ...listRoutes(areaA, areaB) }), opened: () => areaViewOpened };
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

describe('Enter goes to the player or npc', () => {
  it('goes to the area holding the npc', async () => {
    mockWorld([entity(MOUSE, 'mob')], [entity(HERMIT, 'npc')]);
    renderAt(GAME_PATH);
    const enter = await screen.findByRole('link', { name: 'Enter' });
    expect(currentLocation()).toBe(GAME_PATH);
    fireEvent.click(enter);
    const heading = await screen.findByRole('heading', { level: 1, name: 'Depth 1' });
    expect(heading).toBeInTheDocument();
    expect(currentLocation()).toBe(pathOf(uuid(13)));
  });

  it('prefers a player to an npc', async () => {
    mockWorld([entity(HERMIT, 'npc')], [entity(MOUSE, 'player')]);
    renderAt(GAME_PATH);
    const enter = await screen.findByRole('link', { name: 'Enter' });
    expect(enter).toHaveAttribute('href', pathOf(uuid(13)));
  });

  it('shows the filtered area list, Active by default, while nobody is found', async () => {
    mockWorld([entity(MOUSE, 'mob')], []);
    renderAt(GAME_PATH);
    expect(
      await screen.findByText(/Looking for the area where the player or npc is/),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Enter' })).toBeDisabled();
    expect(await screen.findByRole('link', { name: 'Depth 0' })).toHaveAttribute(
      'href',
      pathOf(uuid(12)),
    );
    expect(screen.queryByRole('link', { name: 'Depth 1' })).toBeNull();
    expect(screen.getByRole('radio', { name: 'Active' })).toBeChecked();
    expect(screen.queryByRole('link', { name: 'All areas of this game' })).toBeNull();
    expect(currentLocation()).toBe(GAME_PATH);
  });

  it('the All filter on the game page lists every area', async () => {
    mockWorld([entity(MOUSE, 'mob')], []);
    renderAt(`${GAME_PATH}?show=all`);
    expect(await screen.findByRole('link', { name: 'Depth 1' })).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'All' })).toBeChecked();
  });
});
