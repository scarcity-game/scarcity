import { describe, expect, it } from 'vitest';
import { effectState } from '../format/effectWords.ts';
import { leftOf, numberAt, workingOn } from './timedEffects.ts';

/** An enchantment at work, half full at game time 100. */
function worn(item: string, enchantment: { charges?: object } & Record<string, unknown>) {
  const charge = enchantment.charges && { share: 0.5, at: 100 };
  return { item, enchantment: { name: 'x', level: 1, changes: {}, ...enchantment }, charge };
}
function share(of: number) {
  return { flat: 0, share: of };
}
const cleaving = worn('sword', {
  name: 'cleaving',
  level: 3,
  charges: { use: 'cleave', amount: { flat: 3, share: 0 }, refill: 60 },
});

describe('the enchantments of what is worn', () => {
  it('fill up as game time passes, one whole use at a time and no more than there are', () => {
    const entity = { maxHp: 40, enchantments: [cleaving] };
    const times = [100, 109.9, 110, 129.9, 130, 500];
    expect(times.map((time) => leftOf(entity, 'cleave', time))).toEqual([1, 1, 2, 2, 3, 3]);
    expect(effectState(workingOn(entity, 110)[0]!, 110).value).toBe('2 of 3 cleaves');
  });

  it('say what an amulet does on its wearer, with its charge', () => {
    const charges = { use: 'save-soul', amount: { flat: 1, share: 0 }, refill: 600 };
    const entity = { maxHp: 40, enchantments: [worn('amulet', { charges })] };
    expect(effectState(workingOn(entity, 100)[0]!, 100).value).toBe(
      'saves its wearer from a deadly blow, once in 10 minutes, 0 of 1 soul saves',
    );
  });

  it('give a shell its hp bit by bit, a share of max hp', () => {
    const charges = { use: 'absorb', amount: share(0.2), refill: 100 };
    const entity = { maxHp: 40, enchantments: [worn('shield', { charges })] };
    expect(leftOf(entity, 'absorb', 100)).toBe(4);
    expect(leftOf(entity, 'absorb', 101)).toBeCloseTo(4.08);
  });

  it('count for a number beside what works for a while: only the strongest', () => {
    const boots = worn('boots', { name: 'speed', changes: { speed: 1.2 } });
    const haste = { name: 'haste', changes: { speed: 2.5 }, span: { until: 110 } };
    const entity = { speed: 1, enchantments: [boots], timedEffects: [haste] };
    expect(numberAt(entity, 'speed', 105)).toBe(2.5);
    expect(numberAt(entity, 'speed', 110)).toBe(1.2);
  });

  it('work on a mob whose own they are', () => {
    const quick = { name: 'quick', level: 1, changes: { speed: 1.35 } };
    const goblin = { speed: 1, enchantments: [{ enchantment: quick, worth: 1.3 }] };
    expect(numberAt(goblin, 'speed', 5)).toBe(1.35);
    expect(effectState(workingOn(goblin, 5)[0]!, 5).value).toBe(
      'everything but waiting takes 74.07% of its time',
    );
  });

  it('say the hp a ring gives back, for its wearer', () => {
    const entity = { maxHp: 50, enchantments: [worn('ring', { mending: share(0.002) })] };
    expect(effectState(workingOn(entity, 100)[0]!, 100).value).toBe('0.1 hp/s');
  });
});
