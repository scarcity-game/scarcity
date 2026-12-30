import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import {
  MISSING,
  actionOf,
  areaFacts,
  entityFacts,
  itemFacts,
  stairsFacts,
  plainNumber,
  type Fact,
} from './facts.ts';

function resource(state: Record<string, unknown>): Resource {
  return {
    id: 'entity:1',
    resourceKind: 'entity',
    version: 3,
    children: [],
    ...state,
  };
}

const hermit = resource({
  entityKind: 'npc',
  prototype: 'hermit',
  name: 'hermit',
  mass: 70000.0,
  radius: 0.3,
  overlap: false,
  damageable: true,
  hp: 10.0,
  speed: 0.5,
  position: { x: 3.25, y: 6.999999999999999 },
  controller: { kind: 'service', principal: 'hermit' },
  actionInProgress: {
    type: 'step',
    params: { to: { x: 7.6, y: 5.5 } },
    start: 1042.0,
    end: 1043.0,
    timing: 'end',
  },
});

function rowsOf(entity: Resource): Fact[] {
  const { main, more } = entityFacts(entity);
  return [...main, ...more];
}

function valuesOf(entity: Resource): Record<string, string> {
  return Object.fromEntries(rowsOf(entity).map((fact) => [fact.label, fact.value]));
}

describe('itemFacts', () => {
  const sword = { resourceKind: 'item', mass: 1200 };
  it('shows the chance of a crit on a weapon that has one, exact on hover', () => {
    const weapon = { skill: 'swords', procs: { crit: 0.0312345 } };
    expect(itemFacts(resource({ ...sword, weapon }))).toContainEqual({
      ...{ label: 'strikes', value: '3.123% of hits crit', title: '0.0312345 of hits crit' },
    });
  });

  it('shows nothing about crits on a weapon without, or on no weapon', () => {
    for (const weapon of [{ skill: 'swords' }, undefined])
      expect(itemFacts(resource({ ...sword, weapon })).map(({ label }) => label)).toEqual(['mass']);
  });
});

describe('entityFacts', () => {
  it('puts hp, level, speed and the action first, and folds the rest away', () => {
    const goblin = resource({
      ...{ ...hermit, hp: 8.25, maxHp: 10.5, level: 2.4, faction: 'goblins', strength: 3 },
    });
    const { main, more } = entityFacts(goblin, { now: 1042 });
    expect(main.map((fact) => [fact.label, fact.value])).toEqual([
      ['hp', '8.25 / 10.5'],
      ['level', '2 (40% to 3)'],
      ['speed', '500 mm/s'],
      ['action', 'moving, 1 s left'],
      ['faction', 'goblins'],
      ['strength', '3'],
    ]);
    expect(more.map((fact) => [fact.label, fact.value])).toEqual([
      ['kind', 'npc'],
      ['mass', '70 kg'],
      ['diameter', '60 cm'],
      ['collision', 'solid: others cannot overlap it'],
      ['position', '(3.25, 7) m'],
    ]);
  });

  it('keeps the exact values in each tooltip', () => {
    const titles = Object.fromEntries(rowsOf(hermit).map((fact) => [fact.label, fact.title]));
    expect(titles.mass).toBe('70000 g');
    expect(titles.diameter).toBe('0.6 m');
    expect(titles.speed).toBe('0.5 m/s');
    expect(titles.position).toBe('(3.25, 6.999999999999999) m');
    expect(titles.action).toBe(JSON.stringify(hermit.actionInProgress));
    expect(titles.kind).toBeUndefined();
  });

  it('cuts long numbers to 4 significant figures', () => {
    const values = valuesOf(resource({ mass: 5000000, radius: 0.123456, speed: 1.23456789 }));
    expect(values.mass).toBe('5 Mg');
    expect(values.diameter).toBe('24.69 cm');
    expect(values.speed).toBe('1.235 m/s');
  });

  it('shows "—" for missing values and never makes one up', () => {
    const values = valuesOf(resource({ damageable: true }));
    for (const label of ['kind', 'mass', 'diameter', 'hp', 'position'])
      expect(values[label]).toBe(MISSING);
    expect(values).not.toHaveProperty('speed');
    expect(values.action).toBe('idle');
  });

  it('shows hp only when the entity is damageable', () => {
    expect(valuesOf(resource({ hp: 5 }))).not.toHaveProperty('hp');
    expect(valuesOf(resource({ damageable: false }))).not.toHaveProperty('hp');
  });

  it('shows attributes as plain numbers like hp, and the faction', () => {
    const mouse = resource({
      level: 1.0123456,
      strength: 0.5,
      dexterity: 4.0,
      intelligence: 0.9999999,
      faction: 'vermin',
    });
    const facts = rowsOf(mouse);
    expect(facts.map((fact) => [fact.label, fact.value])).toEqual(
      expect.arrayContaining([
        ['level', '1 (1% to 2)'],
        ['strength', '0.5'],
        ['dexterity', '4'],
        ['intelligence', '1'],
        ['faction', 'vermin'],
      ]),
    );
    expect(facts.find((fact) => fact.label === 'level')?.title).toBe('1.0123456');
    expect(facts.find((fact) => fact.label === 'intelligence')?.title).toBe('0.9999999');
  });

  it('shows neither attributes nor faction when the entity has none', () => {
    const labels = rowsOf(hermit).map((fact) => fact.label);
    for (const key of ['level', 'strength', 'dexterity', 'intelligence', 'faction'])
      expect(labels).not.toContain(key);
  });

  it('reads overlap as false when absent, as the contract says', () => {
    expect(valuesOf(resource({})).collision).toBe('solid: others cannot overlap it');
    expect(valuesOf(resource({ overlap: true })).collision).toBe('others can overlap it');
  });

  it('never shows the prototype, the version or the controller', () => {
    for (const label of ['prototype', 'version', 'controller'])
      expect(valuesOf(hermit)).not.toHaveProperty(label);
  });

  it('gives a wall or a corpse no action', () => {
    expect(valuesOf(resource({ entityKind: 'fixed' }))).not.toHaveProperty('action');
  });
});

describe('actionOf', () => {
  function acting(type: string, params: unknown) {
    return resource({ actionInProgress: { type, params, start: 10, end: 11.5 } });
  }
  const rat = { ...resource({ name: 'giant rat' }), id: 'entity:rat' };
  const resources = new Map([[rat.id, rat]]);

  it('says what is done, to whom, and for how long still', () => {
    const strike = acting('strike', { target: rat.id });
    expect(actionOf(strike, { resources, now: 11 }).value).toBe(
      'striking at giant rat, 500 ms left',
    );
    expect(actionOf(acting('train', { skill: 'swords' })).value).toBe('training swords');
  });

  it('leaves the time out when it is not known or already over', () => {
    expect(actionOf(acting('wait', {})).value).toBe('waiting');
    expect(actionOf(acting('wait', {}), { now: 12 }).value).toBe('waiting');
  });

  it('says that a dormant creature is asleep, and not for how long', () => {
    const asleep = {
      ...rat,
      actionInProgress: { type: 'sleep', params: {}, start: 10, end: 1e12 + 10, timing: 'none' },
    };
    expect(actionOf(asleep, { now: 11 }).value).toBe('asleep');
  });

  it('says of a remembered creature only what it was doing then, not that it still does', () => {
    const sleep = { type: 'sleep', params: {}, start: 10, end: 1e12 + 10, timing: 'none' };
    const remembered = { ...rat, remembered: true };
    expect(actionOf({ ...remembered, actionInProgress: sleep }).value).toBe(
      'asleep when last seen',
    );
    const moving = { ...acting('step', {}), remembered: true };
    expect(actionOf(moving, { now: 11 }).value).toBe('moving when last seen');
    expect(actionOf(remembered).value).toBe('idle when last seen');
  });

  it('names an action it has no words for', () => {
    expect(actionOf(acting('tail-swipe', {})).value).toBe('busy with tail swipe');
  });
});

describe('areaFacts', () => {
  it('shows name, depth (absent reads as 0) and game time, and no size in s', () => {
    const area = {
      ...resource({ name: 'Dungeon 2', time: 6.999999999999999 }),
      resourceKind: 'area',
    };
    expect(areaFacts(area)).toEqual([
      { label: 'name', value: 'Dungeon 2' },
      { label: 'depth', value: '0' },
      { label: 'game time', value: '7 s', title: '6.999999999999999 s' },
    ]);
  });
});

describe('plainNumber and resourceName', () => {
  it('shows 4 significant figures and the exact number as the tooltip', () => {
    expect(plainNumber(0.1 + 0.2)).toEqual({ value: '0.3', title: '0.30000000000000004' });
    expect(plainNumber(3.71).value).toBe('3.71');
    expect(plainNumber(0.015).value).toBe('0.015');
    expect(plainNumber('x')).toEqual({ value: MISSING });
  });

  it('names by name, else prototype, else id', () => {
    expect(resourceName(resource({ name: 'pillar', prototype: 'p' }))).toBe('pillar');
    expect(resourceName(resource({ prototype: 'mouse' }))).toBe('mouse');
    expect(resourceName(resource({}))).toBe('entity:1');
  });

  it('shows the direction of stairs, and nothing for other entities', () => {
    expect(stairsFacts(hermit)).toEqual([]);
    const down = resource({ prototype: 'stairs-down', to: null });
    expect(stairsFacts(down)).toEqual([{ label: 'leads', value: 'down (to another area)' }]);
  });

  it('names the area the stairs lead to when it is known', () => {
    const up = resource({ prototype: 'stairs-up', to: 'entity:9' });
    expect(stairsFacts(up, 'Dungeon 2')[0]).toEqual({ label: 'leads', value: 'up to Dungeon 2' });
    const saying = resource({ prototype: 'stairs-down', leadsTo: 'Dungeon 3' });
    expect(stairsFacts(saying)[0]).toEqual({ label: 'leads', value: 'down to Dungeon 3' });
  });
});

describe('a polygon entity', () => {
  const wall = resource({
    entityKind: 'fixed',
    prototype: 'stone-wall',
    material: 'stone',
    polygon: [
      { x: 0, y: 0 },
      { x: 2, y: 0 },
      { x: 2, y: 0.5 },
      { x: 0, y: 0.5 },
    ],
    position: { x: 1, y: 0.25 },
  });

  it('shows material, vertex count and bounding size instead of a diameter', () => {
    const facts = rowsOf(wall);
    expect(facts.map((fact) => fact.label)).not.toContain('diameter');
    expect(facts).toContainEqual({ label: 'material', value: 'stone' });
    expect(facts).toContainEqual({ label: 'vertices', value: '4' });
    expect(facts).toContainEqual({
      label: 'size',
      value: '2 m × 50 cm (bounding box)',
      title: '2 m × 0.5 m',
    });
  });
});
