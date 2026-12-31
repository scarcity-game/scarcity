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
  item(POTION, 'potion of healing', {
    ...{ measure: 'count', count: 2, mass: 400 },
    draught: {
      effect: 'heal',
      amount: { flat: 10, share: 0.2 },
      effectTemplate: { name: 'healing', changes: {}, span: { until: 30 } },
    },
  }),
];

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

function mockWorld(own = spectator(), active: unknown = myTurn, intent = accepted) {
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
    [INTENTS]: intent,
    'GET /api/world/options': () => json(200, { time: 10, options: offered }),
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
  it('offers Equip, Unequip and Drop for what is carried, with the equipped slots', async () => {
    mockWorld();
    const panel = await openPanel('Inventory');
    expect(within(panel).getByText('equipped: Main hand')).toBeInTheDocument();
    expect(within(panel).getByText('equipped: Main hand, Off hand')).toBeInTheDocument();
    expect(button(panel, 'Unequip short sword')).toBeEnabled();
    expect(within(panel).queryByRole('button', { name: 'Equip short sword' })).toBeNull();
    expect(button(panel, 'Equip leather cap')).toBeEnabled();
    expect(within(panel).queryByRole('button', { name: 'Unequip leather cap' })).toBeNull();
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

  it.each([
    ['Equip leather cap', 'equip', CAP],
    ['Unequip short sword', 'unequip', SWORD],
    ['Drop leather cap', 'drop', CAP],
  ])('%s posts %s', async (label, type, target) => {
    const api = mockWorld();
    const panel = await openPanel('Inventory');
    fireEvent.click(button(panel, label));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type, params: { item: target } },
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
    expect(within(panel).queryByRole('button', { name: 'Equip leather cap' })).toBeNull();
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
  it('has a row per slot in order, a two-handed item in both hands, and empty slots', async () => {
    mockWorld(spectator({ children: [SWORD, CAP] }));
    const panel = await openPanel('Equipment');
    const rows = within(panel)
      .getAllByRole('listitem')
      .map((li) => li.textContent);
    expect(rows).toEqual([
      'Main hand short sword Unequip',
      'Off hand empty',
      'Head empty',
      'Neck empty',
      'Body empty',
    ]);
  });

  it('shows a two-handed item in both hand rows and Unequip posts it', async () => {
    const api = mockWorld(spectator({ children: [CLUB] }));
    const panel = await openPanel('Equipment');
    const rows = within(panel).getAllByRole('listitem');
    expect(rows[0]).toHaveTextContent('Main hand great club');
    expect(rows[1]).toHaveTextContent('Off hand great club');
    fireEvent.click(within(rows[1]!).getByRole('button', { name: 'Unequip great club' }));
    await waitFor(() => expect(posts(api)).toHaveLength(1));
    expect(posts(api)[0]!.body).toMatchObject({
      actionSpec: { type: 'unequip', params: { item: CLUB } },
    });
  });
});
