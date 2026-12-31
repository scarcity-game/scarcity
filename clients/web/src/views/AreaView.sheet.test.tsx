import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { CreatureSheet } from '../api/sheet.ts';
import { ALICE, deferred, json, mockApi, storeTestSession } from '../test/mockApi.ts';
import { renderAt } from '../test/renderAt.tsx';
import { StubWebSocket } from '../test/stubWebSocket.ts';

const GAME = 'game:00000000-0000-4000-8000-000000000001';
const AREA = 'area:00000000-0000-4000-8000-000000000002';
const HERO = 'entity:00000000-0000-4000-8000-000000000006';
const MOUSE = 'entity:00000000-0000-4000-8000-000000000007';
const RAT = 'entity:00000000-0000-4000-8000-000000000008';
const enc = encodeURIComponent;
const AREA_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000002';
const SHEET = `GET /api/world/sheet?entity=${enc(HERO)}`;
const MOUSE_SHEET = `GET /api/world/sheet?entity=${enc(MOUSE)}`;
function rings() {
  return [...document.querySelectorAll('.range-rings circle')].map((circle) => ({
    range: circle.getAttribute('data-range'),
    r: Number(circle.getAttribute('r')),
    cx: Number(circle.getAttribute('cx')),
  }));
}
function centres() {
  return rings().map(({ cx }) => cx);
}
function odds(striker: string, target: string) {
  return `GET /api/world/odds/strike?striker=${enc(striker)}&target=${enc(target)}`;
}

const mine = { kind: 'user', sub: ALICE.id };
const area = {
  ...{ id: AREA, resourceKind: 'area', version: 3, children: [HERO, MOUSE, RAT], name: 'Arena' },
  ...{ time: 10, activeEntity: { entity: HERO, controller: mine, since: 0 } },
};
const hero = {
  ...{ id: HERO, resourceKind: 'entity', version: 5, children: [], entityKind: 'player' },
  ...{ prototype: 'human', name: 'alice', position: { x: 20, y: 20 }, radius: 0.3, vision: 10 },
  ...{ damageable: true, hp: 3, maxHp: 10, level: 2.5, strength: 4.1, dexterity: 3 },
  ...{ intelligence: 4, faction: 'heroes', actions: ['strike'], controller: mine },
};
const mouse = {
  ...{ id: MOUSE, resourceKind: 'entity', version: 1, children: [], entityKind: 'mob' },
  ...{ prototype: 'mouse', name: 'mouse', position: { x: 21, y: 20 }, radius: 0.1 },
  ...{ damageable: true, hp: 2, maxHp: 3, level: 1, actions: ['strike'] },
};
const rat = {
  ...{ ...mouse, id: RAT, name: 'rat', position: { x: 19, y: 20 }, remembered: true },
};

function given(value: number, label = 'body') {
  return {
    value,
    steps: [{ label, operation: 'base' as const, value, result: value }],
    sources: [{ label, adds: value }],
  };
}
const strengthGain = Math.log1p(4.1 / 4);
const strengthSteps = [
  { label: 'strength', operation: 'base' as const, value: 4.1, result: 4.1 },
  { label: 'diminishing', operation: 'soft' as const, value: 4, result: strengthGain },
];
const strengthFactor = {
  value: 1 + strengthGain,
  sources: [],
  steps: [
    { label: 'one', operation: 'base' as const, value: 1, result: 1 },
    {
      ...{ label: 'strength', operation: 'add' as const, value: strengthGain },
      result: 1 + strengthGain,
      steps: strengthSteps,
    },
  ],
};

/** 2.471 of a short sword, and 70.5% more by strength. */
const swordDamage = {
  value: 2.471 * (1 + strengthGain),
  steps: [],
  sources: [
    { label: 'weapon', name: 'short sword', adds: 2.471 },
    { label: 'strength', share: strengthGain, adds: 2.471 * strengthGain, steps: strengthSteps },
  ],
};

const CRIT = { name: 'crit', chance: 0.03125, damage: 2 };

function sheetOf(hp: number, procs = [CRIT]): CreatureSheet {
  return {
    time: 10,
    health: {
      ...{ hp, maxHp: given(10), hpPerSecond: given(0.0351) },
      secondsUntilWhole: 222.72,
    },
    level: { level: 2, toNext: given(56.57), left: given(28.28) },
    stats: [
      {
        ...{ stat: 'strength', kind: 'attribute', value: 4.1 },
        effects: [{ effect: 'blow-damage', operation: 'multiply', breakdown: strengthFactor }],
      },
    ],
    actions: [
      {
        action: 'strike',
        description: {
          facts: [
            { fact: 'duration', unit: 's', breakdown: given(1.1) },
            { fact: 'loudness', unit: 'none', breakdown: strengthFactor },
          ],
          needs: ['target-in-reach', 'no-wall-between'],
          effects: ['melee-attack'],
          blow: {
            ...{ weapon: 'short sword', skill: 'swords', accuracy: given(1.7) },
            crushing: 0.2,
            procs,
            damageTypes: { slashing: 0.5, piercing: 0.5, bludgeoning: 0 },
            damageDraw: {
              ...{ dist: 'gaussian', mode: 4.1, left: 0.25, right: 0.55, mean: swordDamage },
              ...{ min: 0, max: Number.MAX_VALUE },
            },
          },
        },
      },
      {
        // One the client has no words for.
        action: 'juggle-fire',
        description: {
          facts: [{ fact: 'burning-time', unit: 's', breakdown: given(2) }],
          ...{ needs: ['three-torches'], effects: ['fire-show'] },
        },
      },
    ],
    skills: [],
    senses: { hearing: given(1.34), vision: given(15) },
    defence: {
      ...{ evasion: given(1.4), pieces: [] },
      mitigation: [
        { damageType: 'slashing', armour: given(2), blow: 10, stopped: given(2.88, 'blow') },
      ],
    },
  };
}

function oddsOf(chance: number, procs = [CRIT]) {
  return {
    hit: {
      mean: 0.1,
      sd: 0.7,
      chance,
      accuracy: 1.7,
      evasion: 1.5382,
      crushing: { above: 0.6931, chance: 0.2 },
    },
    damage: {
      mean: 2,
      plain: { mode: 1.6, left: 0.1, right: 0.2, mean: 1.68 },
      crushing: { mode: 2.4, left: 0.15, right: 0.3, mean: 2.52 },
      procs,
    },
    duration: 1,
  };
}

function page(items: unknown[]) {
  return json(200, { items, page: 0, size: 200, total: items.length });
}

type Handlers = Parameters<typeof mockApi>[0][string];
async function openArea(sheet: Handlers) {
  const mock = mockApi({
    'GET /api/auth/me': () => json(200, ALICE),
    [`GET /api/world/resources/${enc(GAME)}`]: () =>
      json(200, { id: GAME, resourceKind: 'game', version: 2, children: [AREA], name: 'G' }),
    [`GET /api/world/resources/${enc(AREA)}`]: () => json(200, area),
    [`GET /api/world/resources/${enc(AREA)}/children?size=200&page=0`]: () =>
      page([hero, mouse, rat]),
    [SHEET]: sheet,
    [MOUSE_SHEET]: () => json(200, sheetOf(2, [])),
    [odds(HERO, MOUSE)]: () => json(200, oddsOf(0.75)),
    [odds(MOUSE, HERO)]: () => json(200, oddsOf(0.25, [])),
  });
  const { container } = renderAt(AREA_PATH);
  const picture = await screen.findByRole('button', { name: 'Character sheet of alice' });
  act(() => StubWebSocket.last.open());
  function reads() {
    return mock.requests.filter((request) => `${request.method} ${request.path}` === SHEET).length;
  }
  return { container, picture, reads, requests: mock.requests };
}

function inspector(name = 'Character') {
  return within(screen.getByRole('region', { name }));
}

function evasion(of = 'mouse') {
  return screen.getByRole('region', { name: `${of}: evasion` });
}

function frame(changes: unknown[]) {
  act(() => {
    StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: ALICE.username });
    StubWebSocket.last.receive({ type: 'changes', area: AREA, changes });
  });
}

function changed(version: number, hp: number) {
  frame([{ id: HERO, resourceKind: 'entity', version, set: { hp } }]);
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

describe('the sheet of my character', () => {
  it('opens from the picture in the unit frame, a line for each number, exact on hover', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3.21987)));
    fireEvent.click(picture);
    const health = within(await inspector().findByRole('region', { name: 'Health' }));
    expect(health.getByText(/^32.2% \(/)).toHaveTextContent('32.2% (3.22 / 10)');
    expect(health.getByText('3.22')).toHaveAttribute('title', '3.21987');
    expect(health.getByText('3:43')).toHaveAttribute('title', '222.72 s');
    const strike = within(inspector().getByRole('region', { name: 'Strike: short sword' }));
    expect(strike.getByText('4.214 hp')).toBeInTheDocument();
    expect(strike.getByText('50% slashing, 50% piercing')).toBeInTheDocument();
    expect(strike.getByText('3.125%')).toHaveAttribute('title', '0.03125');
    expect(inspector().getByRole('region', { name: 'Defence' })).toHaveTextContent('stops 28.8%');
    expect(inspector().getByText('heroes')).toBeInTheDocument();
  });

  it('opens from the map too', async () => {
    const { container } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(container.querySelector(`[data-entity-id="${HERO}"]`)!);
    expect(
      await inspector('Selected').findByRole('region', { name: 'Health' }),
    ).toBeInTheDocument();
    expect(inspector('Selected').queryByRole('region', { name: 'Against each other' })).toBeNull();
  });

  it('opens every action, one the client has no words for too', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(picture);
    const actions = within(await inspector().findByRole('region', { name: 'Actions' }));
    fireEvent.click(actions.getByRole('button', { name: 'Strike' }));
    const strike = await screen.findByRole('region', { name: 'alice: strike' });
    await waitFor(() =>
      expect(strike).toHaveTextContent('Needs a target in reach, no wall between them.'),
    );
    expect(within(strike).getByText('1.1 s')).toBeInTheDocument();
    fireEvent.click(actions.getByRole('button', { name: 'Juggle fire' }));
    const juggle = await screen.findByRole('region', { name: 'alice: juggle fire' });
    await waitFor(() =>
      expect(juggle).toHaveTextContent('Fire show.Needs three torches.burning time2 s'),
    );
  });

  it('opens a number to its sum, a share to its curve, and a stat to what it does', async () => {
    const { picture, reads } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(picture);
    await inspector().findByRole('region', { name: 'Health' });
    fireEvent.click(inspector().getByRole('button', { name: 'damage' }));
    const damage = await screen.findByRole('region', { name: 'alice: damage, strike' });
    await waitFor(() =>
      expect(damage).toHaveTextContent('from attributesstrength +70.56%+1.743 hp'),
    );
    expect(within(damage).getByText('4.214 hp')).toBeInTheDocument();

    fireEvent.click(within(damage).getByRole('button', { name: '+70.56%' }));
    const curve = await screen.findByRole('region', { name: 'alice: diminishing returns' });
    await waitFor(() => expect(curve).toHaveTextContent('ln(1 + strength / 4)'));
    expect(within(curve).getByRole('img', { name: 'strength 4.1: 70.56%' })).toBeInTheDocument();

    fireEvent.click(within(damage).getByRole('button', { name: 'strength' }));
    const strength = await screen.findByRole('region', { name: 'alice: strength' });
    await waitFor(() => expect(strength).toHaveTextContent('damage of a blow+70.56%'));
    expect(reads()).toBe(1);
  });

  it('reads the sheet again when the character changes, and shows the old one meanwhile', async () => {
    const second = deferred<Response>();
    const { picture, reads } = await openArea([() => json(200, sheetOf(3)), () => second.promise]);
    fireEvent.click(picture);
    const health = await inspector().findByRole('region', { name: 'Health' });
    expect(health).toHaveTextContent('30% (3 / 10)');
    changed(6, 2);
    await waitFor(() => expect(reads()).toBe(2));
    expect(inspector().getByRole('region', { name: 'Health' })).toHaveTextContent('30% (3 / 10)');
    act(() => second.resolve(json(200, sheetOf(2))));
    await waitFor(() =>
      expect(inspector().getByRole('region', { name: 'Health' })).toHaveTextContent('20% (2 / 10)'),
    );
  });

  it('shows the entity panel when the sheet can’t be read', async () => {
    const { picture, reads } = await openArea(() => json(500, { error: 'no' }));
    fireEvent.click(picture);
    await waitFor(() => expect(reads()).toBe(1));
    expect(inspector().getByText('3 / 10')).toBeInTheDocument();
  });

  it('the picture is a button in the tab order', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3)));
    picture.focus();
    expect(picture).toHaveFocus();
    expect(picture).toHaveAttribute('type', 'button');
  });
});

/** `sheetOf` with a sword that reaches 0.8 m, a shield 0.5 m and something to throw 6 m. */
function armedSheet(): CreatureSheet {
  const sheet = sheetOf(3);
  const strike = sheet.actions[0]!.description;
  function armed(action: string, reach: number, needs: string[] = strike.needs) {
    const facts = [{ fact: 'reach', unit: 'm' as const, breakdown: given(reach) }];
    return { action, description: { ...strike, needs, facts } };
  }
  const actions = [armed('strike', 0.8), armed('bash', 0.5), armed('throw', 6, ['throwable-item'])];
  return { ...sheet, actions };
}

describe('the ranges on the map', () => {
  it('rings the selected creature: sight from its centre, a blow and a throw from its edge', async () => {
    const { container, reads } = await openArea(() => json(200, armedSheet()));
    expect(rings()).toEqual([]);
    expect(reads()).toBe(0);

    fireEvent.click(container.querySelector(`[data-entity-id="${HERO}"]`)!);
    await waitFor(() => expect(rings()).toHaveLength(3));
    expect(rings()).toEqual([
      { range: 'sight', r: 15, cx: 20 },
      { range: 'attack', r: 0.8 + 0.3, cx: 20 },
      { range: 'throw', r: 6 + 0.3, cx: 20 },
    ]);
    expect(screen.getByRole('list', { name: 'Circles on the map' })).toHaveTextContent(
      'SightAttack reachThrow range',
    );
    // The panel and the map share the reading.
    expect(reads()).toBe(1);

    frame([{ id: HERO, resourceKind: 'entity', version: 6, set: { position: { x: 23, y: 20 } } }]);
    await waitFor(() => expect(centres()).toEqual([23, 23, 23]));

    fireEvent.click(screen.getByRole('img', { name: 'Room' }));
    expect(rings()).toEqual([]);
    expect(screen.queryByRole('list', { name: 'Circles on the map' })).toBeNull();
  });

  it('rings nothing round one out of sight', async () => {
    const { container } = await openArea(() => json(200, armedSheet()));
    fireEvent.click(container.querySelector(`[data-entity-id="${RAT}"]`)!);
    await inspector('Selected').findByText('Last seen here; out of sight now');
    expect(rings()).toEqual([]);
  });
});

describe('the sheet of another creature', () => {
  it('shows a mob in sight, and what it and mine would do to each other', async () => {
    const { container, requests } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(container.querySelector(`[data-entity-id="${MOUSE}"]`)!);
    const against = await inspector('Selected').findByRole('region', {
      name: 'Against each other',
    });
    await waitFor(() => expect(against).toHaveTextContent('your strike75% to hit'));
    await waitFor(() => expect(against).toHaveTextContent('its strike25% to hit'));
    expect(inspector('Selected').getByRole('region', { name: 'Defence' })).toBeInTheDocument();
    expect(requests.map(({ path }) => `GET ${path}`)).toContain(MOUSE_SHEET);
    fireEvent.click(within(against).getByRole('button', { name: 'your strike' }));
    const draw = await screen.findByRole('region', { name: 'alice strikes mouse' });
    await waitFor(() => expect(draw).toHaveTextContent('mean: ln(accuracy / evasion)+0.1'));
    fireEvent.click(within(draw).getByRole('button', { name: 'evasion' }));
    expect(await screen.findByRole('region', { name: 'mouse: evasion' })).toBeInTheDocument();
    await waitFor(() => expect(evasion()).toHaveTextContent('1.4'));
    frame([{ id: MOUSE, resourceKind: 'entity', deleted: true }]);
    await waitFor(() => expect(evasion('Gone')).toHaveTextContent('It is not in sight any more.'));
  });

  it('tells of crits for mine, and nothing of them for a mob that has none', async () => {
    const { container } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(container.querySelector(`[data-entity-id="${MOUSE}"]`)!);
    const against = await inspector('Selected').findByRole('region', {
      name: 'Against each other',
    });
    await waitFor(() =>
      expect(against).toHaveTextContent('(20% crushing), 3.125% of hits crit, 2 damage a hit'),
    );
    await waitFor(() => expect(against).toHaveTextContent('(20% crushing), 2 damage a hit'));
    expect(
      inspector('Selected').getByRole('region', { name: 'Strike: short sword' }),
    ).toBeVisible();
    expect(inspector('Selected').queryByText('crit')).toBeNull();
    fireEvent.click(within(against).getByRole('button', { name: 'your strike' }));
    const draw = await screen.findByRole('region', { name: 'alice strikes mouse' });
    await waitFor(() =>
      expect(draw).toHaveTextContent('chance that a hit is a crit, for 2 times the damage3.125%'),
    );
  });

  it('shows only what is remembered of one out of sight, and asks for nothing', async () => {
    const { container, requests } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(container.querySelector(`[data-entity-id="${RAT}"]`)!);
    expect(
      await inspector('Selected').findByText('Last seen here; out of sight now'),
    ).toBeInTheDocument();
    expect(inspector('Selected').getByText('2 / 3')).toBeInTheDocument();
    expect(inspector('Selected').queryByRole('region', { name: 'Health' })).toBeNull();
    expect(requests.filter(({ path }) => path.includes(enc(RAT)))).toEqual([]);
  });
});
