import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const PLAYER = 'entity:00000000-0000-4000-8000-000000000003';
const GOBLIN = 'entity:00000000-0000-4000-8000-000000000004';
const RAT = 'entity:00000000-0000-4000-8000-000000000005';
const STAIRS = 'entity:00000000-0000-4000-8000-000000000006';
const enc = encodeURIComponent;
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';
const mine = { kind: 'user', sub: ALICE.id };
const children = [PLAYER, GOBLIN, RAT, STAIRS];

function entity(id: string, name: string, x: number, keys: Record<string, unknown> = {}) {
  return {
    ...{ id, resourceKind: 'entity', version: 5, children: [], entityKind: 'mob', name },
    ...{ position: { x, y: 0 }, radius: 0.25, damageable: true, hp: 5 },
    ...keys,
  };
}
const player = entity(PLAYER, 'alice', 0, {
  ...{ entityKind: 'player', controller: mine, hp: 8, maxHp: 10.5 },
  ...{
    actions: ['step', 'wait', 'strike', 'traverse', 'train'],
    skills: { swords: 1, toughness: 0 },
    skillPoints: 2,
    wielding: { weapon: { reach: 1 }, mass: 9 },
  },
});
const world = [
  player,
  entity(GOBLIN, 'goblin', 0.8),
  entity(RAT, 'giant rat', -1.2),
  entity(STAIRS, 'stairs down', 0, { prototype: 'stairs-down', damageable: false }),
];
const skills = [
  {
    ...{ skill: 'swords', now: { level: 1, factor: 1.1054 } },
    trained: { level: 2, factor: 1.2007 },
  },
  {
    ...{ skill: 'toughness', now: { level: 0, factor: 1 } },
    trained: { level: 1.2, factor: 1.1252 },
  },
];
const RESULT = {
  ...{ character: 'alice', race: 'human', characterClass: 'fighter', background: 'adventurer' },
  ...{
    depth: 2,
    level: 2.5,
    kills: 7,
    killedBy: { prototype: 'goblin', name: 'goblin' },
    time: 3725,
  },
};

function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}
function game(over: boolean) {
  const open = { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'Descent' };
  return over ? { ...open, status: 'closed', closedBecause: fate.because, result: RESULT } : open;
}
const fate = {
  over: false,
  because: 'died',
  world: world as unknown[],
  carried: [] as unknown[],
  odds: {} as Record<string, () => Response>,
  options: [] as unknown[],
};
function odds(target: string) {
  return `GET /api/world/odds/strike?striker=${enc(PLAYER)}&target=${enc(target)}`;
}
function chanceOf(chance: number) {
  return {
    hit: { mean: 0.2, sd: 0.7, chance },
    damage: { mean: 4.213, sd: 0.4213 },
    duration: 1.1,
  };
}

/** An option aimed at something `distance` away. */
function option(type: string, params: Record<string, string>, distance: number, reach: number) {
  const refused = distance > reach ? { refusal: 'too-far' } : {};
  return { type, params, distance, reach, ...refused };
}

function mockWorld() {
  const area = {
    ...{ id: AREA, resourceKind: 'area', version: 3, children, name: 'Level 1', time: 10 },
    activeEntity: { entity: PLAYER, controller: mine, since: 0 },
  };
  return mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () => json(200, game(fate.over)),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () => page(fate.world),
    [`GET /api/world/resources/${enc(PLAYER)}/children?size=200&page=0`]: () => page(fate.carried),
    'POST /api/world/intents': () => json(200, { area: AREA, time: 11, logSeq: 9, version: 6 }),
    [odds(GOBLIN)]: () => json(200, chanceOf(0.63)),
    [odds(RAT)]: () => json(200, chanceOf(0.41)),
    [`GET /api/world/sheet?entity=${enc(PLAYER)}`]: () => json(200, { time: 10, skills }),
    'GET /api/world/options': () => json(200, { time: 10, options: fate.options }),
    ...fate.odds,
  });
}

async function openArea() {
  const api = mockWorld();
  renderAt(AREA_PATH);
  await screen.findByRole('region', { name: 'Your entity' });
  act(() => StubWebSocket.last.open());
  act(() => StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: 'alice' }));
  return api;
}
async function posted(api: ReturnType<typeof mockWorld>) {
  function intents() {
    return api.requests.filter((request) => request.path === '/api/world/intents');
  }
  await waitFor(() => expect(intents()).toHaveLength(1));
  return intents()[0]!.body;
}
async function strikeControl() {
  return within(await screen.findByRole('group', { name: 'Strike' }));
}
function playerGoes() {
  act(() =>
    StubWebSocket.last.receive({
      ...{ type: 'changes', area: AREA },
      changes: [
        { id: AREA, resourceKind: 'area', version: 4, childrenRemoved: [PLAYER] },
        { id: PLAYER, resourceKind: 'entity', deleted: true },
      ],
    }),
  );
}

beforeEach(() => {
  fate.over = false;
  fate.because = 'died';
  fate.world = world;
  fate.carried = [];
  fate.odds = {};
  fate.options = [
    option('strike', { target: RAT }, 0.7, 1),
    option('strike', { target: GOBLIN }, 0.3, 1),
    option('traverse', { stairs: STAIRS }, 0, 1),
  ];
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

describe('striking', () => {
  it('aims at the nearest creature within reach', async () => {
    const api = await openArea();
    expect((await strikeControl()).getByRole('combobox', { name: 'Target' })).toHaveValue(GOBLIN);
    fireEvent.click((await strikeControl()).getByRole('button', { name: 'Strike' }));
    expect(await posted(api)).toEqual({
      entity: PLAYER,
      actionSpec: { type: 'strike', params: { target: GOBLIN } },
      ifVersion: 5,
    });
  });

  it('aims at the creature clicked on the map', async () => {
    const api = await openArea();
    fireEvent.click(document.querySelector(`[data-entity-id="${RAT}"]`)!);
    expect((await strikeControl()).getByRole('combobox', { name: 'Target' })).toHaveValue(RAT);
    fireEvent.click((await strikeControl()).getByRole('button', { name: 'Strike' }));
    expect(await posted(api)).toMatchObject({ actionSpec: { params: { target: RAT } } });
  });
});

describe('throwing', () => {
  const PEBBLES = 'item:00000000-0000-4000-8000-000000000007';
  const DAGGER = 'item:00000000-0000-4000-8000-000000000008';
  const RING = 'item:00000000-0000-4000-8000-000000000009';
  function item(id: string, name: string, keys: Record<string, unknown>) {
    return { ...{ id, resourceKind: 'item', version: 1, children: [], name }, ...keys };
  }
  function oddsOf(target: string, thrown: string) {
    return `GET /api/world/odds/throw?thrower=${enc(PLAYER)}&target=${enc(target)}&item=${enc(thrown)}`;
  }
  async function throwControl() {
    return within(await screen.findByRole('group', { name: 'Throw' }));
  }
  const far = { ...chanceOf(0.5), range: 12.5, distance: 13 };
  const near = { ...chanceOf(0.52), range: 12.5, distance: 8.5 };

  beforeEach(() => {
    const carried = [
      item(RING, 'copper ring', {}),
      item(PEBBLES, 'pebble', { count: 12, throwable: true }),
      item(DAGGER, 'dagger', { equipped: true, throwable: true }),
    ];
    const keys = { actions: ['strike', 'throw'], children: carried.map(({ id }) => id) };
    fate.world = [
      { ...player, ...keys },
      entity(GOBLIN, 'goblin', 9),
      entity(RAT, 'giant rat', 13.5),
    ];
    fate.carried = carried;
    fate.options = [PEBBLES, DAGGER].flatMap((thrown) => [
      option('throw', { item: thrown, target: GOBLIN }, 8.5, 12.5),
      option('throw', { item: thrown, target: RAT }, 13, 12.5),
    ]);
    fate.options.push(option('strike', { target: GOBLIN }, 8.5, 1));
    fate.odds = {
      [oddsOf(GOBLIN, PEBBLES)]: () => json(200, near),
      [oddsOf(GOBLIN, DAGGER)]: () => json(200, { ...near, ...chanceOf(0.7) }),
      [oddsOf(RAT, PEBBLES)]: () => json(200, far),
    };
  });

  it('throws the picked item at a creature beyond the reach of a strike', async () => {
    const api = await openArea();
    expect(screen.queryByRole('button', { name: 'Strike' })).toBeNull();
    const items = (await throwControl()).getByRole('combobox', { name: 'Item' });
    expect(
      within(items)
        .getAllByRole('option')
        .map((each) => each.textContent),
    ).toEqual(['pebble (12)', 'dagger, equipped']);
    expect(await (await throwControl()).findByText(/^52% to hit/)).toBeInTheDocument();
    fireEvent.change(items, { target: { value: DAGGER } });
    expect(await (await throwControl()).findByText(/^70% to hit/)).toBeInTheDocument();
    fireEvent.click((await throwControl()).getByRole('button', { name: 'Throw' }));
    expect(await posted(api)).toMatchObject({
      actionSpec: { type: 'throw', params: { item: DAGGER, target: GOBLIN } },
    });
  });

  it('says when the target is out of range, and offers no throw', async () => {
    await openArea();
    fireEvent.change((await throwControl()).getByRole('combobox', { name: 'Target' }), {
      target: { value: RAT },
    });
    expect(
      await (await throwControl()).findByText('out of range, it flies 12.5 m'),
    ).toBeInTheDocument();
    expect((await throwControl()).getByRole('button', { name: 'Throw' })).toBeDisabled();
  });
});

describe('what cannot be done', () => {
  it('has no control: nothing to strike, no stairs, nothing to throw', async () => {
    const thrower = { ...player, actions: ['step', 'wait', 'strike', 'traverse', 'throw'] };
    fate.world = [thrower, entity(GOBLIN, 'goblin', 9)];
    fate.options = [option('strike', { target: GOBLIN }, 8.5, 1)];
    await openArea();
    expect(screen.getByRole('button', { name: 'Navigate' })).toBeInTheDocument();
    for (const name of [/Strike/, /stairs/, /Throw/])
      expect(screen.queryByRole('button', { name })).toBeNull();
  });
});

describe('the inspector', () => {
  it('offers a player no Follow: the map follows their character', async () => {
    await openArea();
    fireEvent.click(document.querySelector(`[data-entity-id="${GOBLIN}"]`)!);
    const panel = within(screen.getByRole('complementary', { name: 'Inspector' }));
    expect(panel.getByRole('heading', { name: 'goblin' })).toBeInTheDocument();
    expect(panel.queryByRole('button', { name: 'Follow' })).toBeNull();
  });
});

describe('the exact values', () => {
  it("are on hover, for the target's distance and the odds", async () => {
    fate.options = [option('strike', { target: GOBLIN }, 0.73456, 1)];
    await openArea();
    const target = (await strikeControl()).getByRole('combobox', { name: 'Target' });
    expect(target).toHaveTextContent('goblin, 73 cm');
    expect(target.title).toMatch(/^0\.73456\d* m$/);
    expect(within(target).getByRole('option')).toHaveAttribute('title', target.title);
    const shown = await (await strikeControl()).findByText(/^63% to hit/);
    expect(shown.title).toContain('a chance of 0.63.');
    expect(shown.title).toContain('takes 1.1 s.');
  });
});

describe('the odds', () => {
  it('are those of the target, and follow it', async () => {
    await openArea();
    expect(
      await (await strikeControl()).findByText('63% to hit, 4.213 ± 0.4213 damage, 1.1 s'),
    ).toBeInTheDocument();
    fireEvent.change((await strikeControl()).getByRole('combobox', { name: 'Target' }), {
      target: { value: RAT },
    });
    expect(await (await strikeControl()).findByText(/^41% to hit/)).toBeInTheDocument();
    expect((await strikeControl()).queryByText(/63%/)).toBeNull();
  });

  it('are read again when the target changes', async () => {
    const api = await openArea();
    await (await strikeControl()).findByText(/^63% to hit/);
    function reads() {
      return api.requests.filter((request) => `GET ${request.path}` === odds(GOBLIN)).length;
    }
    const before = reads();
    act(() =>
      StubWebSocket.last.receive({
        ...{ type: 'changes', area: AREA },
        changes: [{ id: GOBLIN, resourceKind: 'entity', version: 6, set: { hp: 2 } }],
      }),
    );
    await waitFor(() => expect(reads()).toBe(before + 1));
  });
});

describe('training', () => {
  function skill(name: string) {
    const button = screen.getByRole('button', { name: `Train ${name}` });
    return { button, row: button.closest('li')! };
  }

  it('shows what a point would do, as the server says, and spends one', async () => {
    const api = await openArea();
    fireEvent.click(screen.getByRole('button', { name: 'Skills (2)' }));
    await screen.findByRole('button', { name: 'Train swords' });
    expect(skill('swords').row).toHaveTextContent('1 (×1.105)+→2 (×1.201)');
    expect(skill('toughness').row).toHaveTextContent('0 (×1)+→1.2 (×1.125)');
    expect(screen.getByText('Points to spend: 2, no refunds.')).toBeInTheDocument();
    fireEvent.click(skill('toughness').button);
    expect(await posted(api)).toEqual({
      entity: PLAYER,
      actionSpec: { type: 'train', params: { skill: 'toughness', points: 1 } },
      ifVersion: 5,
    });
  });

  it('offers nothing to train once the points are spent', async () => {
    await openArea();
    fireEvent.click(screen.getByRole('button', { name: 'Skills (2)' }));
    await screen.findByRole('button', { name: 'Train swords' });
    act(() =>
      StubWebSocket.last.receive({
        ...{ type: 'changes', area: AREA },
        changes: [{ id: PLAYER, resourceKind: 'entity', version: 6, set: { skillPoints: 0 } }],
      }),
    );
    expect(await screen.findByText(/^No skill points to spend/)).toBeInTheDocument();
    expect(screen.queryByText(/no refunds/)).toBeNull();
    expect(screen.getByRole('button', { name: 'Skills' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Train swords' })).toBeNull();
  });
});

describe('the stairs', () => {
  it('are taken from beside them', async () => {
    const api = await openArea();
    fireEvent.click(await screen.findByRole('button', { name: 'Take the stairs down' }));
    expect(await posted(api)).toMatchObject({
      actionSpec: { type: 'traverse', params: { stairs: STAIRS } },
    });
  });
});

describe('when my character goes', () => {
  it('shows how the game went if it died', async () => {
    await openArea();
    fate.over = true;
    playerGoes();
    const result = await screen.findByRole('region', { name: 'Result' });
    expect(result).toHaveTextContent('alice died');
    expect(result).toHaveTextContent('Killed bygoblin');
    expect(result).toHaveTextContent('Deepest floor2');
    expect(result).toHaveTextContent('Kills7');
    expect(within(result).getByRole('link', { name: 'High scores' })).toHaveAttribute(
      'href',
      '/scores',
    );
    expect(screen.queryByRole('region', { name: 'Your entity' })).toBeNull();
  });

  it('shows that it won once it holds the prize, though it is still there', async () => {
    await openArea();
    fate.over = true;
    fate.because = 'won';
    act(() =>
      StubWebSocket.last.receive({
        ...{ type: 'changes', area: AREA },
        changes: [{ id: PLAYER, resourceKind: 'entity', version: 6, set: { might: 4 } }],
      }),
    );
    const result = await screen.findByRole('region', { name: 'Result' });
    expect(result).toHaveTextContent('alice won');
    expect(result).not.toHaveTextContent('Killed by');
    expect(screen.queryByRole('region', { name: 'Your entity' })).toBeNull();
  });

  it('shows no result if it only took the stairs', async () => {
    const api = await openArea();
    function reads() {
      return api.requests.filter((request) => request.path.endsWith(enc(GAME))).length;
    }
    const before = reads();
    playerGoes();
    await waitFor(() => expect(reads()).toBeGreaterThan(before));
    expect(screen.queryByRole('region', { name: 'Result' })).toBeNull();
  });
});
