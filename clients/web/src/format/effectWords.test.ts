import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { draughtWords } from './effectWords.ts';

function potion(draught: unknown): Resource {
  return { id: 'item:p', resourceKind: 'item', version: 1, children: [], draught };
}

function affect(effectTemplate: object): object {
  return { effect: 'affect', effectTemplate: { name: 'x', changes: {}, ...effectTemplate } };
}

describe('draughtWords', () => {
  it.each([
    [
      {
        effect: 'heal',
        amount: { flat: 10, share: 0.2 },
        effectTemplate: {
          name: 'healing',
          changes: {},
          mending: { flat: 0.5, share: 0 },
          span: { until: 30 },
        },
      },
      'heals 10 hp or 20% of max hp, whichever is more, then each second gives back 0.5 hp, blows or not, for 30 s',
      'heals 10 hp or 0.2 of max hp, whichever is more, then each second gives back 0.5 hp, blows or not, for 30 s',
    ],
    [
      affect({ mending: { flat: 1, share: 0.01 }, span: { least: 30 } }),
      'each second gives back 1 hp or 1% of max hp, whichever is more, blows or not, until whole, at least 30 s',
      'each second gives back 1 hp or 0.01 of max hp, whichever is more, blows or not, until whole, at least 30 s',
    ],
    [
      affect({ supply: { use: 'dodge', amount: { flat: 10, share: 0 } }, span: { until: 90 } }),
      'the next 10 blows that would hit miss, at most 1:30',
      'the next 10 blows that would hit miss, at most 90 s',
    ],
    [
      affect({ supply: { use: 'absorb', amount: { flat: 0, share: 1.2 } }, span: { until: 60 } }),
      'takes damage of up to 120% of max hp for you, at most 1:00',
      'takes damage of up to 1.2 of max hp for you, at most 60 s',
    ],
    [
      affect({
        changes: { accuracy: 2 },
        supply: { use: 'land', amount: { flat: 5, share: 0 } },
        span: { until: 90, least: 20 },
      }),
      'accuracy ×2, until 5 attacks land, at least 20 s, at most 1:30',
      'accuracy ×2, until 5 attacks land, at least 20 s, at most 90 s',
    ],
    [
      affect({
        changes: { speed: 2.5, strength: 2 },
        span: { until: 30, renews: 30, most: 90 },
      }),
      'everything but waiting takes 40% of its time, strength ×2, until 30 s after the last blow struck or taken, at most 1:30',
      'everything but waiting takes 0.4 of its time, strength ×2, until 30 s after the last blow struck or taken, at most 90 s',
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
