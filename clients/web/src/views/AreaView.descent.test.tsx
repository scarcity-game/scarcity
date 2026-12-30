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
    level: 1.5,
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
    hit: { mean: 0.2, sd: 0.7, chance, crushing: { above: 0.6931, chance: chance / 3 } },
    damage: {
      mean: 4.213,
      ...{
        plain: { mode: 3.5, left: 0.2, right: 0.4, mean: 3.6596 },
        crushing: { mode: 5.25, left: 0.3, right: 0.6, mean: 5.4894 },
        procs: [],
      },
    },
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
    ...{ id: AREA, resourceKind: 'area', version: 3, children, name: 'Dungeon 1', time: 10 },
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
function command(name: string) {
  return screen.getByRole('button', { name });
}
function target() {
  return screen.getByRole('region', { name: 'Target' });
}
/** Once the options are there. */
async function ready(name: string) {
  await waitFor(() => expect(command(name)).toBeEnabled());
  return command(name);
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
  it('aims at the nearest creature, and says what a strike would do', async () => {
    const api = await openArea();
    const strike = await ready('Strike');
    expect(target()).toHaveTextContent('goblin');
    await waitFor(() => expect(strike).toHaveAccessibleDescription('63% · 4.213 hp'));
    expect(strike.title).toContain('a chance of 0.63.');
    expect(strike.title).toContain('takes 1.1 s.');
    fireEvent.click(strike);
    expect(await posted(api)).toEqual({
      entity: PLAYER,
      actionSpec: { type: 'strike', params: { target: GOBLIN } },
      ifVersion: 5,
    });
  });

  it('aims at the creature clicked on the map, by its key too', async () => {
    const api = await openArea();
    fireEvent.click(document.querySelector(`[data-entity-id="${RAT}"]`)!);
    expect(target()).toHaveTextContent('giant rat');
    await waitFor(() => expect(command('Strike')).toHaveAccessibleDescription('41% · 4.213 hp'));
    fireEvent.keyDown(document.body, { key: 's' });
    expect(await posted(api)).toMatchObject({ actionSpec: { params: { target: RAT } } });
  });

  it('goes to the next creature by Tab, further away and round again', async () => {
    await openArea();
    await ready('Strike');
    fireEvent.keyDown(document.body, { key: 'Tab' });
    expect(target()).toHaveTextContent('giant rat');
    fireEvent.keyDown(document.body, { key: 'Tab' });
    expect(target()).toHaveTextContent('goblin');
    // From a button Tab moves the focus, as ever.
    fireEvent.keyDown(command('Strike'), { key: 'Tab' });
    expect(target()).toHaveTextContent('goblin');
  });

  it('keeps its place when it cannot be done, and says why', async () => {
    fate.options = [option('strike', { target: GOBLIN }, 8.5, 1)];
    const api = await openArea();
    await waitFor(() => expect(command('Strike')).toHaveAccessibleDescription('out of reach'));
    expect(command('Strike')).toBeDisabled();
    fireEvent.keyDown(document.body, { key: 's' });
    expect(command('Throw')).toHaveAccessibleDescription('nothing to throw');
    expect(command('Take stairs')).toHaveAccessibleDescription('none in reach');
    expect(api.requests.some(({ path }) => path === '/api/world/intents')).toBe(false);
  });

  it('keeps every button with nobody in sight', async () => {
    fate.world = [player, entity(GOBLIN, 'goblin', 2, { remembered: true })];
    fate.options = [];
    await openArea();
    expect(target()).toHaveTextContent('No creature in sight');
    for (const name of ['Strike', 'Bash'])
      expect(command(name)).toHaveAccessibleDescription('nobody in sight');
    expect(command('Next foe')).toBeDisabled();
  });

  it('reads the odds again when the target changes', async () => {
    const api = await openArea();
    await waitFor(() => expect(command('Strike')).toHaveAccessibleDescription(/^63%/));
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

describe('threats', () => {
  beforeEach(() => {
    fate.world = world.map((each) => ({ ...each, maxHp: 9 }));
    const threats = [
      { entity: GOBLIN, threat: 'deadly' },
      { entity: RAT, threat: 'easy' },
    ];
    fate.odds = { 'GET /api/world/odds/threats': () => json(200, { time: 10, threats }) };
  });

  it('says how dangerous each creature is, in every list and on the map', async () => {
    await openArea();
    await waitFor(() => expect(target()).toHaveTextContent('deadly'));
    const row = document.querySelector(`.nearby [data-resource-id="${RAT}"]`);
    expect(row).toHaveTextContent('easy');
    function pips(id: string) {
      return document.querySelectorAll(`[data-health-of="${id}"] .threat-pips rect`).length;
    }
    expect([pips(GOBLIN), pips(RAT)]).toEqual([4, 1]);
  });

  it('asks for them again at a new level, not at every wound', async () => {
    const api = await openArea();
    await waitFor(() => expect(target()).toHaveTextContent('deadly'));
    function reads() {
      return api.requests.filter(({ path }) => path.startsWith('/api/world/odds/threats')).length;
    }
    function playerIs(version: number, set: Record<string, unknown>) {
      const changes = [{ id: PLAYER, resourceKind: 'entity', version, set }];
      act(() => StubWebSocket.last.receive({ type: 'changes', area: AREA, changes }));
    }
    const before = reads();
    playerIs(6, { hp: 3, level: 2.1 });
    playerIs(7, { hp: 2, level: 2.9 });
    playerIs(8, { level: 3.1 });
    await waitFor(() => expect(reads()).toBe(before + 2));
  });
});

describe('throwing', () => {
  const PEBBLES = 'item:00000000-0000-4000-8000-000000000007';
  const DAGGER = 'item:00000000-0000-4000-8000-000000000008';
  const RING = 'item:00000000-0000-4000-8000-000000000009';
  function item(id: string, name: string, keys: Record<string, unknown>) {
    return { ...{ id, resourceKind: 'item', version: 1, children: [], name }, ...keys };
  }
  function oddsOf(at: string, thrown: string) {
    return `GET /api/world/odds/throw?thrower=${enc(PLAYER)}&target=${enc(at)}&item=${enc(thrown)}`;
  }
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
    fate.odds = {
      [oddsOf(GOBLIN, PEBBLES)]: () => json(200, near),
      [oddsOf(GOBLIN, DAGGER)]: () => json(200, { ...near, ...chanceOf(0.7) }),
    };
  });

  it('throws the chosen item at the target', async () => {
    const api = await openArea();
    await waitFor(() => expect(command('Throw')).toHaveAccessibleDescription(/^52%/));
    fireEvent.click(command('Settings: Throw'));
    const settings = within(screen.getByRole('region', { name: 'Throw: settings' }));
    const items = settings.getAllByRole('radio').map((each) => each.closest('label')!.textContent);
    expect(items).toEqual(['pebble (12)', 'dagger, equipped']);
    fireEvent.click(settings.getByRole('radio', { name: 'dagger, equipped' }));
    await waitFor(() => expect(command('Throw')).toHaveAccessibleDescription(/^70%/));
    fireEvent.click(command('Throw'));
    expect(await posted(api)).toMatchObject({
      actionSpec: { type: 'throw', params: { item: DAGGER, target: GOBLIN } },
    });
  });

  it('says how far it flies when the target is out of range', async () => {
    await openArea();
    await ready('Throw');
    fireEvent.click(document.querySelector(`[data-entity-id="${RAT}"]`)!);
    expect(command('Throw')).toHaveAccessibleDescription('it flies 12.5 m');
    expect(command('Throw')).toBeDisabled();
  });
});

describe('the inspector', () => {
  it('offers a player no Follow: the map follows their character', async () => {
    await openArea();
    fireEvent.click(document.querySelector(`[data-entity-id="${GOBLIN}"]`)!);
    const panel = within(screen.getByRole('region', { name: 'Selected' }));
    expect(panel.getByRole('heading', { name: 'goblin' })).toBeInTheDocument();
    expect(panel.queryByRole('button', { name: 'Follow' })).toBeNull();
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
    fireEvent.click(await ready('Take stairs'));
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
