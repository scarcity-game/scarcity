import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { itemFacts } from './itemFacts.ts';

function item(keys: Record<string, unknown>): Resource {
  return { id: 'item:1', resourceKind: 'item', version: 1, children: [], mass: 1200, ...keys };
}

/** Each row as label, value and hover. */
function rows(keys: Record<string, unknown>) {
  return itemFacts(item(keys)).map(({ label, value, title }) => [label, value, title]);
}

describe('itemFacts', () => {
  it('shows all of a weapon, what it is for first and its mass last', () => {
    const weapon = {
      ...{ skill: 'daggers', damage: 1.234567, accuracy: 1.1, reach: 0.3, strikeTime: 0.6 },
      damageTypes: { slashing: 0.2, piercing: 0.8, bludgeoning: 0 },
      ...{ finesse: 0.8, procs: { crit: 0.0312345 } },
    };
    const worn = { slots: ['hand.main'], equipped: true, quality: 'fine', throwable: true };
    expect(rows({ weapon, ...worn })).toEqual([
      ['damage', '1.235 hp', '1.234567 hp'],
      ['damage split', '20% slashing, 80% piercing', '0.2 slashing, 0.8 piercing'],
      ['accuracy', '×1.1', '1.1'],
      ['reach', '30 cm', '0.3 m'],
      ['strike time', '600 ms', '0.6 s'],
      ['skill', 'daggers', undefined],
      ['attributes', '80% dexterity, 20% strength', 'finesse 0.8'],
      ['strikes', '3.123% of hits crit', '0.0312345 of hits crit'],
      ['thrown', 'can be thrown', undefined],
      ['quality', 'fine', undefined],
      ['slots', 'Main hand', undefined],
      ['equipped', 'yes', undefined],
      ['mass', '1.2 kg', '1200 g'],
    ]);
  });

  const protection = { slashing: 7.00001, piercing: 6, bludgeoning: 5 };
  const protectionRow = [
    'protection',
    '7 slashing, 6 piercing, 5 bludgeoning',
    '7.00001 slashing, 6 piercing, 5 bludgeoning',
  ];

  it('shows the protection and coverage of armour, in every slot it fills', () => {
    const armour = { protection, coverage: 0.65 };
    expect(rows({ armour, slots: ['body', 'legs'] })).toEqual([
      protectionRow,
      ['covers', '65% of the body', '0.65'],
      ['slots', 'Body and Legs', undefined],
      ['mass', '1.2 kg', '1200 g'],
    ]);
  });

  it('adds what a shield does for evasion', () => {
    const shield = { evasion: 0.3 };
    expect(rows({ armour: { protection, coverage: 0.15 }, shield })).toContainEqual([
      'evasion',
      '+30%, more with the shields skill',
      '0.3',
    ]);
  });

  it('shows what a potion does and how many there are', () => {
    const draught = { effect: 'gain-max-hp', share: 0.150001 };
    expect(rows({ draught, count: 2 })).toEqual([
      [
        'drunk',
        'raises max hp by 15% of it, for good',
        'raises max hp by 0.150001 of it, for good',
      ],
      ['count', '2', '2'],
      ['mass', '1.2 kg', '1200 g'],
    ]);
  });

  it('has no row for what the item does not carry', () => {
    expect(itemFacts(item({})).map(({ label }) => label)).toEqual(['mass']);
    const bare = itemFacts(item({ weapon: { skill: 'axes', damage: 3 } }));
    expect(bare.map(({ label }) => label)).toEqual(['damage', 'skill', 'attributes', 'mass']);
  });
});
