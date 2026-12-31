import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ALICE, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const SPECTATOR = 'entity:00000000-0000-4000-8000-000000000006';
const NEAR = 'entity:00000000-0000-4000-8000-000000000007';
const FAR = 'entity:00000000-0000-4000-8000-000000000008';
function itemUuid(serial: number) {
  return `item:00000000-0000-4000-8000-0000000001${String(serial).padStart(2, '0')}`;
}
const SWORD = itemUuid(1);
const CAP = itemUuid(2);
const CLUB = itemUuid(3);
const BUCKLER = itemUuid(4);
const AMULET = itemUuid(5);
const POTION = itemUuid(6);
const GREATSWORD = itemUuid(7);
const SHIELD = itemUuid(8);
const enc = encodeURIComponent;
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';
const INTENTS = 'POST /api/world/intents';

const mine = { kind: 'user', sub: ALICE.id };
const myTurn = { entity: SPECTATOR, controller: mine, since: 0 };
function area(activeEntity: unknown) {
  return {
    id: AREA,
    resourceKind: 'area',
    version: 3,
    children: [SPECTATOR, NEAR, FAR],
    name: 'Arena',
    time: 10.0,
    activeEntity,
  };
}
function entity(keys: Record<string, unknown>) {
  return {
    resourceKind: 'entity',
    version: 1,
    children: [],
    radius: 0.3,
    ...keys,
  };
}
function item(itemId: string, name: string, keys: Record<string, unknown> = {}) {
  return {
    id: itemId,
    resourceKind: 'item',
    version: 1,
    children: [],
    prototype: name,
    name,
    measure: 'unique',
    mass: 1000,
    ...keys,
  };
}
const humanoidSlots = ['hand.main', 'hand.off', 'head', 'neck', 'body'];
function spectator(keys: Record<string, unknown> = {}) {
  return entity({
    id: SPECTATOR,
    version: 5,
    children: [SWORD, CAP, CLUB],
    entityKind: 'player',
    prototype: 'spectator',
    name: 'spectator',
    category: 'humanoid',
    slots: humanoidSlots,
    position: { x: 20, y: 20 },
    speed: 1,
    stepReach: 5,
    vision: 10,
    damageable: false,
    actions: ['step', 'wait', 'pick-up', 'drop', 'equip', 'unequip'],
    controller: mine,
    ...keys,
  });
}
function stash(stashId: string, x: number, children: string[]) {
  return entity({
    id: stashId,
    entityKind: 'npc',
    prototype: 'stash',
    name: 'stash',
    position: { x, y: 20 },
    children,
  });
}
const items = [
  item(SWORD, 'short sword', { slots: ['hand.main'], equipped: true }),
  item(CAP, 'leather cap', { slots: ['head'] }),
  item(CLUB, 'great club', { slots: ['hand.main', 'hand.off'], equipped: true }),
  item(BUCKLER, 'buckler', { slots: ['hand.off'], mass: 1234.567 }),
  item(AMULET, 'amulet', { slots: ['neck'] }),
  item(GREATSWORD, 'greatsword', { slots: ['hand.main', 'hand.off'] }),
  item(SHIELD, 'kite shield', { slots: ['hand.off'], equipped: true }),
  item(POTION, 'potion of healing', {
    ...{ measure: 'count', count: 2, mass: 400 },
    draught: {
      effect: 'heal',
      amount: { flat: 10, share: 0.2 },
      effectTemplate: { name: 'healing', changes: {}, span: { until: 30 } },
    },
  }),
];

function number(value: number) {
  return { value, steps: [], sources: [] };
}
/** A sheet of a creature that strikes for `damage` in `time` seconds. */
function sheet(damage: number, time: number) {
  const blow = {
    ...{ skill: 'swords', damageTypes: { slashing: 1, piercing: 0, bludgeoning: 0 } },
    ...{ accuracy: number(1), crushing: 0.1, procs: [] },
    damageDraw: { mean: number(damage) },
  };
  function lasting(seconds: number) {
    return { fact: 'duration', unit: 's', breakdown: number(seconds) };
  }
  return {
    ...{ time: 10, stats: [], skills: [] },
    actions: [
      { action: 'strike', description: { facts: [lasting(time)], blow } },
      { action: 'equip', description: { facts: [lasting(1.25)] } },
      { action: 'unequip', description: { facts: [lasting(1.25)] } },
    ],
    defence: { evasion: number(1.5), pieces: [], mitigation: [] },
    senses: { hearing: number(1) },
  };
}
function sheetOf(change: string, body: unknown) {
  return {
    [`GET /api/world/sheet?entity=${enc(SPECTATOR)}${change}`]: () => json(200, body),
  };
}
const previews = {
  ...sheetOf('', sheet(2, 1)),
  ...sheetOf(`&equip=${enc(GREATSWORD)}`, {
    ...sheet(4.123456, 1.5),
    unequipped: [SWORD, SHIELD],
  }),
  ...sheetOf(`&equip=${enc(CAP)}`, { ...sheet(2, 1), unequipped: [] }),
  ...sheetOf(`&unequip=${enc(SWORD)}`, { ...sheet(1, 1), unequipped: [SWORD] }),
};

function page(list: unknown[]) {
  return json(200, { items: list, page: 0, size: 200, total: list.length });
}
function pageOf(parent: string, list: unknown[]) {
  return {
    [`GET /api/world/resources/${enc(parent)}/children?size=200&page=0`]: () => page(list),
  };
}
function byId(...ids: string[]) {
  return items.filter((candidate) => ids.includes(candidate.id));
}

/** What the server offers unless a test says otherwise. */
function offers(...pairs: [string, string][]) {
  return pairs.map(([type, id]) => ({ type, params: { item: id } }));
}
const everything = offers(
  ...([
    ['unequip', SWORD],
    ['drop', SWORD],
  ] as [string, string][]),
  ...([
    ['equip', CAP],
    ['drop', CAP],
  ] as [string, string][]),
  ...([
    ['unequip', CLUB],
    ['drop', CLUB],
  ] as [string, string][]),
  ...([
    ['pick-up', BUCKLER],
    ['drink', POTION],
  ] as [string, string][]),
);
const beyondReach = { type: 'pick-up', params: { item: AMULET }, distance: 1.5, reach: 1 };
let offered: unknown[] = [];
let lyingNear = [BUCKLER];

function accepted() {
  return json(200, { area: AREA, time: 11, logSeq: 9, version: 6 });
}

function mockWorld(own = spectator(), active: unknown = myTurn, intent = accepted, extra = {}) {
  const near = stash(NEAR, 21, lyingNear);
  const far = stash(FAR, 21.5, [AMULET]);
  return mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources?type=game`]: () => page([]),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'G' }),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area(active)),
    ...pageOf(AREA, [own, near, far]),
    ...pageOf(SPECTATOR, byId(...own.children)),
    ...pageOf(NEAR, byId(...lyingNear)),
    ...pageOf(FAR, byId(AMULET)),
    ...previews,
    [INTENTS]: intent,
    'GET /api/world/options': () => json(200, { time: 10, options: offered }),
    ...extra,
  });
}

beforeEach(() => {
  offered = [...everything, { ...beyondReach, refusal: 'too-far' }];
  lyingNear = [BUCKLER];
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

async function openPanel(name: 'Inventory' | 'Equipment') {
  renderAt(AREA_PATH);
  await screen.findByRole('region', { name: 'Your entity' });
  act(() => StubWebSocket.last.open());
  fireEvent.click(screen.getByRole('button', { name }));
  const panel = await screen.findByRole('region', { name });
  if (name === 'Inventory') await within(panel).findByText('buckler');
  else await within(panel).findAllByRole('button');
  return panel;
}

function button(panel: HTMLElement, name: string) {
  return within(panel).getByRole('button', { name });
}
function posts(api: ReturnType<typeof mockWorld>) {
  return api.requests.filter((request) => request.path === '/api/world/intents');
}

describe('a right click on a stash of several things', () => {
  it('opens a window with each of them to pick up', async () => {
    lyingNear = [BUCKLER, AMULET];
    offered = offers(['pick-up', BUCKLER], ['pick-up', AMULET]);
    const { requests } = mockWorld();
    renderAt(AREA_PATH);
    await screen.findByRole('region', { name: 'Your entity' });
    act(() => StubWebSocket.last.open());
    await waitFor(() => expect(screen.getByRole('button', { name: 'Pick up' })).toBeEnabled());
    // The map has no size here: a pixel is a metre, and (20, 20) is at 0.
    fireEvent.contextMenu(screen.getByRole('img', { name: 'Room' }), { clientX: 1, clientY: 0 });
    const ground = screen.getByRole('region', { name: 'On the ground' });
    expect(button(ground, 'Pick up buckler')).toBeEnabled();
    fireEvent.click(button(ground, 'Pick up amulet'));
    const intent = { actionSpec: { type: 'pick-up', params: { item: AMULET } } };
    await waitFor(() => expect(requests.at(-1)?.body).toMatchObject(intent));
  });
});

describe('the window of what lies on the ground', () => {
  it('is named after the only thing there, and picks it up', async () => {
    const api = mockWorld();
    await openPanel('Inventory');
    const nearby = screen.getByRole('region', { name: 'Nearby' });
    fireEvent.click(within(nearby).getByRole('button', { name: 'buckler' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Pick up: buckler' }));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type: 'pick-up', params: { item: BUCKLER } },
    });
  });
});

describe('the inventory panel', () => {
  it('offers Drop for what is carried, with the equipped slots, and no equipping', async () => {
    mockWorld();
    const panel = await openPanel('Inventory');
    expect(within(panel).getByText('equipped: Main hand')).toBeInTheDocument();
    expect(within(panel).getByText('equipped: Main hand, Off hand')).toBeInTheDocument();
    expect(within(panel).queryByRole('button', { name: /^(Equip|Unequip) / })).toBeNull();
    expect(button(panel, 'Drop leather cap')).toBeEnabled();
  });

  it('lists what can be picked up from here, and not what is too far', async () => {
    mockWorld();
    const panel = await openPanel('Inventory');
    expect(within(panel).getByRole('heading', { name: 'On the ground' })).toBeInTheDocument();
    expect(button(panel, 'Pick up buckler')).toBeEnabled();
    expect(within(panel).queryByText('amulet')).toBeNull();
  });

  it("has the exact value behind an item's mass", async () => {
    mockWorld();
    const panel = await openPanel('Inventory');
    expect(within(panel).getByText('1.235 kg')).toHaveAttribute('title', '1234.567 g');
  });

  it('posts each action with the item, on the entity version', async () => {
    const api = mockWorld();
    const panel = await openPanel('Inventory');
    fireEvent.click(button(panel, 'Pick up buckler'));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toEqual({
      entity: SPECTATOR,
      actionSpec: { type: 'pick-up', params: { item: BUCKLER } },
      ifVersion: 5,
    });
  });

  it('posts a drop', async () => {
    const api = mockWorld();
    const panel = await openPanel('Inventory');
    fireEvent.click(button(panel, 'Drop leather cap'));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type: 'drop', params: { item: CAP } },
    });
  });

  it('disables every button when it is not my turn', async () => {
    mockWorld(spectator(), { entity: NEAR, controller: { kind: 'service' }, since: 0 });
    const panel = await openPanel('Inventory');
    const body = panel.querySelector<HTMLElement>('.window-body')!;
    const buttons = within(body).getAllByRole('button', {
      name: /^(Pick up|Drink|Equip|Unequip|Drop) /,
    });
    for (const each of buttons) expect(each).toBeDisabled();
  });

  it('offers only what the server says can be done', async () => {
    offered = offers(['pick-up', BUCKLER], ['drop', CAP]);
    mockWorld();
    const panel = await openPanel('Inventory');
    expect(button(panel, 'Drop leather cap')).toBeEnabled();
    expect(within(panel).queryByRole('button', { name: 'Drop short sword' })).toBeNull();
  });

  it('shows the server refusal', async () => {
    mockWorld(spectator(), myTurn, () => json(422, { error: 'the item is not within reach' }));
    const panel = await openPanel('Inventory');
    fireEvent.click(button(panel, 'Drop leather cap'));
    expect(await within(panel).findByRole('alert')).toHaveTextContent(
      'the item is not within reach',
    );
  });
});

describe("an item's name", () => {
  it('opens its own window, from the inventory', async () => {
    mockWorld();
    const panel = await openPanel('Inventory');
    fireEvent.click(button(panel, 'leather cap'));
    const shown = await screen.findByRole('region', { name: 'leather cap' });
    expect(within(shown).getByText('Head')).toBeInTheDocument();
    expect(within(shown).getByText('1 kg')).toHaveAttribute('title', '1000 g');
  });

  it('opens its own window, from the equipment', async () => {
    mockWorld();
    const panel = await openPanel('Equipment');
    fireEvent.click(button(panel, 'short sword'));
    const shown = await screen.findByRole('region', { name: 'short sword' });
    expect(within(shown).getByText('equipped')).toBeInTheDocument();
  });

  it('is in the window of a stash of only it, with its numbers', async () => {
    mockWorld();
    await openPanel('Inventory');
    const nearby = screen.getByRole('region', { name: 'Nearby' });
    fireEvent.click(within(nearby).getByRole('button', { name: 'buckler' }));
    const selected = await screen.findByRole('region', { name: 'Selected' });
    expect(within(selected).getByText('Off hand')).toBeInTheDocument();
  });
});

describe('a potion', () => {
  const hasty = { name: 'haste', changes: { speed: 1.50001 }, span: { until: 48 } };
  const over = { name: 'accuracy', changes: { accuracy: 2 }, span: { until: 10 } };
  const uses = { use: 'absorb', left: 5.43219 };
  const shell = { name: 'stone-shell', level: 10, changes: {}, uses, span: { until: 60 } };

  it('says what it does and is drunk, by one stored before there was drinking too', async () => {
    const api = mockWorld(spectator({ children: [SWORD, POTION] }));
    const panel = await openPanel('Inventory');
    const does = within(panel).getByText(/^heals 10 hp or 20% of max hp/);
    expect(does).toHaveAttribute('title', expect.stringMatching(/^heals 10 hp or 0.2 of max hp/));
    expect(within(panel).queryByRole('button', { name: 'Drink short sword' })).toBeNull();
    fireEvent.click(button(panel, 'Drink potion of healing'));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type: 'drink', params: { item: POTION } },
    });
  });

  it('shows what works on the entity and for how long, and nothing that has ended', async () => {
    mockWorld(
      spectator({ damageable: true, hp: 7, maxHp: 10, timedEffects: [hasty, over, shell] }),
    );
    renderAt(AREA_PATH);
    const frame = await screen.findByRole('region', { name: 'Your entity' });
    const effects = within(within(frame).getByRole('list', { name: 'Working on it' }));
    expect(effects.getAllByRole('listitem').map((each) => each.textContent)).toEqual([
      'haste 38 s left',
      'stone shell 5.432 hp, 50 s left',
    ]);
    expect(effects.getByText('haste 38 s left')).toHaveAttribute(
      'title',
      expect.stringMatching(/^everything but waiting takes 0\.66.* of its time, 38 s left$/),
    );
    expect(within(frame).getByText('1.5 m/s')).toBeInTheDocument();
    expect(within(frame).getByRole('meter', { name: 'HP' })).toHaveAttribute(
      'aria-valuetext',
      expect.stringMatching(/ \+ 5\.432 shell$/),
    );
  });
});

describe('the equipment panel', () => {
  function rowsOf(panel: HTMLElement) {
    return [...panel.querySelectorAll('.equipment-slots > li')];
  }
  /** A sword and a shield worn, a greatsword and a cap carried. */
  const armed = spectator({ children: [SWORD, SHIELD, GREATSWORD, CAP] });
  beforeEach(() => {
    offered = offers(
      ['unequip', SWORD],
      ['unequip', SHIELD],
      ['equip', GREATSWORD],
      ['equip', CAP],
      ['pick-up', BUCKLER],
    );
  });

  it('has a row per slot in order, with what is worn and the carried items that fit', async () => {
    mockWorld(armed);
    const panel = await openPanel('Equipment');
    await within(panel).findAllByRole('button', { name: 'Compare with greatsword' });
    expect(rowsOf(panel).map((li) => li.textContent)).toEqual([
      'Main handshort swordComparegreatswordCompare',
      'Off handkite shieldComparegreatswordCompare',
      'Heademptyleather capCompare',
      'Neckempty',
      'Bodyempty',
    ]);
  });

  it('shows what a two-handed weapon would change and take off, posting nothing', async () => {
    const api = mockWorld(armed);
    const panel = await openPanel('Equipment');
    const [pick] = await within(panel).findAllByRole('button', { name: 'Compare with greatsword' });
    fireEvent.click(pick!);
    const preview = within(await within(panel).findByRole('group', { name: 'Equip greatsword' }));
    expect(await preview.findByText('Takes off: short sword, kite shield')).toBeInTheDocument();
    const rows = preview.getAllByRole('listitem').map((row) => row.textContent);
    expect(rows).toEqual([
      'Strike: damage2 hp → 4.123 hp▲ better',
      'Strike: time it takes1 s → 1.5 s▼ worse',
    ]);
    expect(preview.getByText('4.123 hp')).toHaveAttribute('title', '4.123456 hp');
    expect(preview.getByText('1.25 s')).toBeInTheDocument();
    expect(posts(api)).toHaveLength(0);
  });

  it.each([
    ['Compare with greatsword', 'Equip greatsword', 'equip', GREATSWORD],
    ['Compare without short sword', 'Unequip short sword', 'unequip', SWORD],
  ])('after %s, %s posts it', async (compare, act, type, target) => {
    const api = mockWorld(armed);
    const panel = await openPanel('Equipment');
    fireEvent.click((await within(panel).findAllByRole('button', { name: compare }))[0]!);
    fireEvent.click(await within(panel).findByRole('button', { name: act }));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type, params: { item: target } },
    });
  });

  it('says so when nothing differs', async () => {
    mockWorld(armed);
    const panel = await openPanel('Equipment');
    fireEvent.click(await within(panel).findByRole('button', { name: 'Compare with leather cap' }));
    expect(await within(panel).findByText('None of your numbers would change.')).toBeVisible();
  });

  it("is where an item's window leads, with the item picked", async () => {
    const api = mockWorld(armed);
    const inventory = await openPanel('Inventory');
    fireEvent.click(button(inventory, 'greatsword'));
    fireEvent.click(await screen.findByRole('button', { name: 'Equip… greatsword' }));
    const panel = await screen.findByRole('region', { name: 'Equipment' });
    expect(
      await within(panel).findByRole('group', { name: 'Equip greatsword' }),
    ).toBeInTheDocument();
    expect(posts(api)).toHaveLength(0);
  });
});

/** Items of earlier entries, which a take or a drop has since made anew. */
const [TAKEN, DROPPED, MERGED, DRUNK, THROWN] = [11, 12, 13, 14, 15].map((serial) =>
  itemUuid(serial),
);

function effect(seq: number, type: string, params: object, keys: object = {}) {
  return {
    ...{ seq, area: AREA, time: seq, kind: 'effect', cause: null, root: seq, result: {} },
    ...{ resource: null, draws: [], changes: [], loggedEffect: { type, params }, ...keys },
  };
}

/** What `you` do with items, as the server logs it: the ids of a taken or dropped item are gone. */
const itemLog = [
  {
    ...effect(1, 'snapshot', {}),
    changes: [
      [TAKEN, 'great club'],
      [DROPPED, 'amulet'],
      [MERGED, 'potion of healing'],
      [THROWN, 'dart'],
    ].map(([id, name]) => ({ id, type: 'item', op: 'snapshot', state: { name } })),
  },
  effect(2, 'take', { item: TAKEN, by: SPECTATOR }),
  effect(3, 'create-item', { parent: SPECTATOR }, { cause: 2, result: { item: CLUB } }),
  effect(4, 'drop', { item: DROPPED, by: SPECTATOR }),
  effect(5, 'settle', {}, { cause: 4 }),
  effect(6, 'create-item', { parent: FAR }, { cause: 5, result: { item: AMULET } }),
  effect(7, 'take', { item: MERGED, by: SPECTATOR }),
  effect(8, 'stack', { target: POTION }, { cause: 7 }),
  effect(9, 'equip', { item: CAP, by: SPECTATOR }),
  effect(10, 'drink', { item: DRUNK }, { result: { by: SPECTATOR, drunk: 'potion of speed' } }),
  effect(
    11,
    'line-attack',
    { source: SPECTATOR, target: FAR, item: DRUNK },
    { result: { thrown: 'dart' } },
  ),
  effect(12, 'settle', {}, { cause: 11 }),
  effect(13, 'create-item', { parent: NEAR }, { cause: 12, result: { item: BUCKLER } }),
  effect(14, 'drop', { item: THROWN, by: SPECTATOR }),
];

function logged() {
  return document.querySelector<HTMLElement>('.log-scroll')!;
}

function logRoutes() {
  function body() {
    return json(200, { entries: itemLog, first: 1, last: itemLog.length });
  }
  const path = `GET /api/world/log?area=${enc(AREA)}&after=0&limit=`;
  return { [`${path}1`]: body, [`${path}500`]: body };
}

describe('a click on an item’s name in the log', () => {
  async function openLog() {
    const own = spectator({ children: [SWORD, CAP, CLUB, POTION] });
    mockWorld(own, myTurn, accepted, logRoutes());
    renderAt(AREA_PATH);
    await screen.findByRole('region', { name: 'Your entity' });
    await waitFor(() => expect(logged()).toHaveTextContent('potion of speed'));
    return within(logged());
  }

  function selected() {
    return screen.queryByRole('region', { name: 'Selected' });
  }

  it.each([
    ['picked up and carried', 'great club', 'great club'],
    ['picked up into a stack', 'potion of healing', 'potion of healing'],
    ['put on', 'leather cap', 'leather cap'],
  ])('opens the window of one %s', async (_, name, window) => {
    const log = await openLog();
    fireEvent.click(log.getByRole('button', { name }));
    expect(screen.getByRole('region', { name: window })).toBeInTheDocument();
    expect(selected()).toBeNull();
  });

  it.each([
    ['dropped', 'amulet', 'amulet'],
    ['thrown', 'dart', 'buckler'],
  ])('opens one %s that lies in a stash, and selects the stash', async (_, name, window) => {
    const log = await openLog();
    fireEvent.click(log.getByRole('button', { name }));
    expect(screen.getByRole('region', { name: window })).toBeInTheDocument();
    expect(selected()).toBeInTheDocument();
  });

  it('has no button for one that is gone', async () => {
    const log = await openLog();
    expect(log.getByText('potion of speed')).not.toHaveRole('button');
    expect(log.queryByRole('button', { name: 'potion of speed' })).toBeNull();
  });
});
