import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { draughtWords } from './effectWords.ts';

function potion(draught: unknown): Resource {
  return { id: 'item:p', resourceKind: 'item', version: 1, children: [], draught };
}

describe('draughtWords', () => {
  it.each([
    [
      { effect: 'heal', share: 0.75 },
      'heals 75% of max hp at once',
      'heals 0.75 of max hp at once',
    ],
    [
      { effect: 'affect', name: 'stoneskin', seconds: 60, changes: { protection: 6 } },
      'armour +6, for 1:00',
      'armour +6, for 60 s',
    ],
    [
      { effect: 'affect', name: 'x', seconds: 20, changes: { damage: 1.23456, evasion: 0.7 } },
      'damage ×1.235, evasion ×0.7, for 20 s',
      'damage ×1.23456, evasion ×0.7, for 20 s',
    ],
    [
      { effect: 'gain-max-hp', share: 0.15 },
      'raises max hp by 15% of it, for good',
      'raises max hp by 0.15 of it, for good',
    ],
    [
      { effect: 'gain-strength', strength: 0.5 },
      'raises strength by 0.5, for good',
      'raises strength by 0.5, for good',
    ],
    [
      { effect: 'gain-experience', levels: 0.5 },
      'gives the experience of 0.5 of a level',
      'gives the experience of 0.5 of a level',
    ],
    [{ effect: 'see-the-future' }, 'see the future', 'see the future'],
  ])('says what %j does', (draught, value, title) => {
    expect(draughtWords(potion(draught))).toEqual({ value, title });
  });

  it('is nothing for an item that is no potion', () => {
    expect(draughtWords(potion(undefined))).toBeNull();
  });
});
