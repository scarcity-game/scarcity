import { describe, expect, it } from 'vitest';
import { summarise } from './summary.ts';
import type { LogEntry } from './types.ts';

function entry(kind: string, extra: Partial<LogEntry> = {}): LogEntry {
  return {
    ...{ seq: 1, area: 'area:a', time: 1, kind, cause: null, root: 1, resource: null },
    ...{ draws: [], changes: [], ...extra },
  };
}
function effect(type: string, params: Record<string, unknown>, result?: unknown): LogEntry {
  return entry('effect', { loggedEffect: { type, params }, result });
}
function action(kind: string, type: string, extra: Partial<LogEntry> = {}): LogEntry {
  return entry(kind, { resource: 'alice', actionInProgress: { type }, ...extra });
}
/** The sentence, each name in brackets. */
function text(logged: LogEntry, cause?: LogEntry): string {
  return summarise(logged, () => cause)
    .map((part) => (typeof part === 'string' ? part : `[${part.entity}]`))
    .join('');
}

describe('a fight', () => {
  const blow = { source: 'alice', target: 'goblin' };
  const wound = { hpBefore: 6, hpAfter: 2.79999, taken: 3.20001, types: {} };
  it.each([
    [effect('melee-attack', blow, { hit: true }), '[alice] hits [goblin]'],
    [effect('melee-attack', blow, { hit: false }), '[alice] misses [goblin]'],
    [
      effect('melee-attack', { ...blow, shield: 'item:s' }, { hit: true }),
      '[alice] hits [goblin] with a shield',
    ],
    [effect('line-attack', { source: 'giant' }, { hit: 'alice' }), '[giant] hits [alice]'],
    [effect('line-attack', { source: 'giant' }, { hit: null }), '[giant] hits nothing'],
    [effect('damage', { target: 'goblin' }, wound), '[goblin] takes 3.2 damage, 2.8 hp left'],
    [effect('damage', { target: 'goblin' }), '[goblin] is damaged'],
    [effect('damage', { target: 'goblin' }, { skipped: 'gone' }), '[goblin]: no damage (gone)'],
    [effect('bleed', { target: 'goblin' }, { blood: 'entity:b' }), '[goblin] bleeds'],
    [effect('die', { target: 'goblin' }, { corpse: 'entity:c' }), '[goblin] dies'],
  ])('reads as sentences: %#', (logged, sentence) => expect(text(logged)).toBe(sentence));
});

describe('growing', () => {
  const recipients = [
    { entity: 'alice', levelBefore: 1.25, levelAfter: 1.5 },
    { entity: 'bob', levelBefore: 3, levelAfter: 3.1 },
  ];
  it.each([
    [effect('experience', {}, { recipients }), '[alice] gains 0.25 levels, [bob] gains 0.1 levels'],
    [effect('experience', {}, { recipients: [] }), 'nobody gains experience'],
    [effect('level-up', { entity: 'alice', level: 3 }), '[alice] reaches level 3'],
    [effect('discover-skill', { entity: 'alice', skill: 'swords' }), '[alice] discovers swords'],
    [
      effect('raise-skill', { entity: 'alice', skill: 'swords' }, { level: 2.04 }),
      '[alice] raises swords to 2.04',
    ],
  ])('reads as sentences: %#', (logged, sentence) => expect(text(logged)).toBe(sentence));
});

describe('actions', () => {
  const strike = { actionInProgress: { type: 'strike', params: { target: 'goblin' } } };
  const contact = entry('contact', { result: { resources: ['alice', 'wall'] } });
  const edge = entry('contact', { result: { resources: ['alice', 'boundary'] } });
  it.each([
    [action('action-start', 'step'), undefined, '[alice] moves'],
    [action('action-start', 'strike', strike), undefined, '[alice] strikes at [goblin]'],
    [action('action-end', 'strike', strike), undefined, '[alice] finishes striking at [goblin]'],
    [action('action-progress', 'step'), undefined, '[alice] is still moving'],
    [action('action-start', 'tail-swipe'), undefined, '[alice] starts to tail swipe'],
    [
      action('action-interrupted', 'step', { cause: 9 }),
      contact,
      '[alice] is stopped while moving, bumping into [wall]',
    ],
    [
      action('action-interrupted', 'step', { cause: 9 }),
      edge,
      "[alice] is stopped while moving, at the area's edge",
    ],
    [
      action('action-interrupted', 'step', { cause: 9 }),
      effect('damage', {}),
      '[alice] is stopped while moving, by a blow',
    ],
  ])('read as sentences: %#', (logged, cause, sentence) =>
    expect(text(logged, cause)).toBe(sentence),
  );

  it('say what was decided', () => {
    const intent = { resource: 'alice', actionSpec: { type: 'pick-up', params: { item: 'cap' } } };
    expect(text(entry('intent', intent))).toBe('[alice] decides to pick up [cap]');
  });
});

describe('an entry it has no words for', () => {
  it('reads by its name and who it is about', () => {
    expect(text(effect('set-alight', { target: 'goblin' }))).toBe('[goblin]: set alight');
    expect(text(entry('other-kind'))).toBe('other kind');
  });
});
