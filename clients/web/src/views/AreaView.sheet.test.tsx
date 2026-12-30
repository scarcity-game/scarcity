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
  return { value, steps: [{ label, operation: 'base' as const, value, result: value }] };
}
const strengthGain = 0.70507582;
const strengthFactor = {
  value: 1 + strengthGain,
  steps: [
    { label: 'one', operation: 'base' as const, value: 1, result: 1 },
    {
      ...{ label: 'strength', operation: 'add' as const, value: strengthGain },
      result: 1 + strengthGain,
      steps: [
        { label: 'strength', operation: 'base' as const, value: 4.1, result: 4.1 },
        { label: 'diminishing', operation: 'soft' as const, value: 4, result: strengthGain },
      ],
    },
  ],
};

function sheetOf(hp: number): CreatureSheet {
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
            damageTypes: { slashing: 0.5, piercing: 0.5, bludgeoning: 0 },
            damageDraw: {
              ...{ dist: 'gaussian', mean: given(4.21345), sd: given(0.421345) },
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

function oddsOf(chance: number) {
  return { hit: { mean: 0.1, sd: 0.7, chance }, damage: { mean: 2, sd: 0.2 }, duration: 1 };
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
    [MOUSE_SHEET]: () => json(200, sheetOf(2)),
    [odds(HERO, MOUSE)]: () => json(200, oddsOf(0.75)),
    [odds(MOUSE, HERO)]: () => json(200, oddsOf(0.25)),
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

function changed(version: number, hp: number) {
  act(() => {
    StubWebSocket.last.receive({ type: 'ready', user: ALICE.id, username: ALICE.username });
    StubWebSocket.last.receive({
      ...{ type: 'changes', area: AREA },
      changes: [{ id: HERO, resourceKind: 'entity', version, set: { hp } }],
    });
  });
}

beforeEach(() => {
  StubWebSocket.reset();
  vi.stubGlobal('WebSocket', StubWebSocket);
  vi.spyOn(console, 'debug').mockImplementation(() => {});
  storeTestSession({ token: 'jwt-alice' });
});
afterEach(() => vi.unstubAllGlobals());

describe('the sheet of my character', () => {
  it('opens from the picture in the unit frame, with exact numbers on hover', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3.21987)));
    fireEvent.click(picture);
    const health = within(await inspector().findByRole('region', { name: 'Health' }));
    expect(health.getByText('3.22')).toHaveAttribute('title', '3.21987');
    expect(health.getByText('3:43')).toHaveAttribute('title', '222.72 s');
    expect(health.getByText('Regeneration')).toBeInTheDocument();
    expect(health.getByText(/^In game time, from/)).toBeInTheDocument();
    const strike = within(inspector().getByRole('group', { name: 'Strike: short sword' }));
    expect(strike.getByText(/^gaussian, mean 4.213, sd 0.4213/)).toHaveAttribute(
      'title',
      'gaussian, mean 4.21345, sd 0.421345, truncated to [0, 1.7976931348623157e+308)',
    );
    expect(strike.getByText('50% slashing, 50% piercing')).toBeInTheDocument();
    expect(inspector().getByRole('region', { name: 'Level 2' })).toBeInTheDocument();
    expect(inspector().getByText('Stopped of 10 hp slashing')).toBeInTheDocument();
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

  it('lists every action, one the client has no words for too', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(picture);
    const actions = within(await inspector().findByRole('region', { name: 'Actions' }));
    const strike = actions.getByText('Strike').closest('details')!;
    expect(strike).toHaveTextContent('Needs a target in reach, no wall between them.');
    expect(within(strike).getByText('1.1 s')).toBeInTheDocument();
    const juggle = actions.getByText('Juggle fire').closest('details')!;
    expect(juggle).toHaveTextContent('Fire show.Needs three torches.Burning time2 s');
  });

  it('opens a number to its steps, and a step to its own', async () => {
    const { picture } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(picture);
    const strength = within(await inspector().findByRole('group', { name: 'Strength' }));
    const total = strength.getByText('×1.705');
    expect(total).toHaveAttribute('title', `×${1 + strengthGain}`);
    const row = total.closest('details')!;
    expect(row).not.toHaveAttribute('open');
    // A summary is focusable and opened by Enter and Space natively, which jsdom gives as the click.
    fireEvent.click(total.closest('summary')!);
    expect(row).toHaveAttribute('open');
    expect(within(row).getByText('ln(1 + it / 4)')).toBeInTheDocument();
    expect(within(row).getByText('+0.7051')).toHaveAttribute('title', `+${strengthGain}`);
  });

  it('reads the sheet again when the character changes, and shows the old one meanwhile', async () => {
    const second = deferred<Response>();
    const { picture, reads } = await openArea([() => json(200, sheetOf(3)), () => second.promise]);
    fireEvent.click(picture);
    const health = await inspector().findByRole('region', { name: 'Health' });
    expect(health).toHaveTextContent('Hp3');
    changed(6, 2);
    await waitFor(() => expect(reads()).toBe(2));
    expect(inspector().getByRole('region', { name: 'Health' })).toHaveTextContent('Hp3');
    act(() => second.resolve(json(200, sheetOf(2))));
    await waitFor(() =>
      expect(inspector().getByRole('region', { name: 'Health' })).toHaveTextContent('Hp2'),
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

describe('the sheet of another creature', () => {
  it('shows a mob in sight, and what it and mine would do to each other', async () => {
    const { container, requests } = await openArea(() => json(200, sheetOf(3)));
    fireEvent.click(container.querySelector(`[data-entity-id="${MOUSE}"]`)!);
    const against = await inspector('Selected').findByRole('region', {
      name: 'Against each other',
    });
    await waitFor(() => expect(against).toHaveTextContent('Your strike 75% to hit'));
    await waitFor(() => expect(against).toHaveTextContent('Its strike 25% to hit'));
    expect(inspector('Selected').getByRole('region', { name: 'Defence' })).toBeInTheDocument();
    expect(requests.map(({ path }) => `GET ${path}`)).toContain(MOUSE_SHEET);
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
