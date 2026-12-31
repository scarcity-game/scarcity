import { describe, expect, it } from 'vitest';
import type { Resource } from '../resources/cache.ts';
import { narrate } from './narrative.ts';
import type { Part } from './narrativeText.ts';
import type { LogChange, LogEntry } from './types.ts';

const ME = 'entity:me';
const GOBLIN = 'entity:goblin';
const USER = 'user-1';

type Keys = Record<string, unknown>;

/** As the server marks what is out of sight. */
const UNSEEN = { remembered: true };

function creature(name: string, x: number, keys: Keys = {}): Keys {
  return {
    ...{ entityKind: 'mob', name, position: { x, y: 0 }, radius: 0.25 },
    ...{ damageable: true, hp: 5, vision: 10, ...keys },
  };
}
const me = creature('alice', 0, {
  entityKind: 'player',
  controller: { kind: 'user', sub: USER },
});

function change(id: string, op: string, state?: Keys): LogChange {
  return { id, type: id.split(':')[0]!, op, ...(state ? { state } : {}) };
}
function entry(seq: number, kind: string, extra: Partial<LogEntry> = {}): LogEntry {
  return {
    ...{ seq, area: 'area:a', time: seq, kind, cause: null, root: seq, resource: null },
    ...{ draws: [], changes: [], ...extra },
  };
}
function snapshot(entities: Record<string, Keys>): LogEntry {
  const changes = Object.entries(entities).map(([id, state]) => change(id, 'snapshot', state));
  return entry(1, 'snapshot', { changes });
}
function effect(seq: number, type: string, params: Keys, result?: unknown): LogEntry {
  return entry(seq, 'effect', { loggedEffect: { type, params }, result });
}
/** The narrative of `entries` for the user, a line each. */
function told(
  entries: LogEntry[],
  resources = new Map<string, Resource>(),
  userId: string | undefined = USER,
): string[] {
  return narrate(entries, { resources, userId }).map(({ parts }) =>
    parts.map((part) => textOf(part)).join(''),
  );
}
function textOf(part: Part): string {
  if (typeof part === 'string') return part;
  return 'entity' in part ? part.name : part.shown;
}
/** What `entries` tell once I and the goblin beside me have met. */
function after(...entries: LogEntry[]): string[] {
  return told([snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 1) }), ...entries]).slice(1);
}

describe('drinking', () => {
  it('is told with what the potion does', () => {
    const entity = { entity: ME };
    const haste = { name: 'haste', changes: { speed: 2.5 }, span: { until: 44 } };
    const regeneration = { name: 'regeneration', level: 1, changes: {}, span: { least: 34 } };
    expect(
      after(
        effect(2, 'drink', { item: 'item:p' }, { by: ME, drunk: 'potion of healing' }),
        effect(3, 'heal', entity, { hpBefore: 1, hpAfter: 8.5, maxHp: 10 }),
        effect(4, 'affect', entity, { timedEffect: haste, again: false }),
        effect(5, 'affect', entity, { timedEffect: regeneration, again: true }),
        effect(6, 'gain-strength', entity, { strengthBefore: 3, strengthAfter: 3.5 }),
        effect(7, 'gain-max-hp', entity, { maxHpBefore: 10, maxHpAfter: 11.5, hp: 5 }),
        effect(8, 'gain-experience', entity, { share: 5, levelBefore: 1, levelAfter: 1.5 }),
      ),
    ).toEqual([
      'you drink a potion of healing',
      'you gain 7.5 hp, now 8.5',
      'haste works on you for 40 s',
      'regeneration (1) works on you again until whole',
      'you gain 0.5 strength, now 3.5',
      'you gain 1.5 max hp, now 11.5',
      'you gain experience',
    ]);
  });
});

describe('an amulet that answers damage', () => {
  const theirs = { source: GOBLIN, target: ME };
  const mine = { source: ME, target: GOBLIN };
  /** The damage to me that sets my amulet off, and the blow it strikes. */
  function swung(result: Keys): LogEntry[] {
    const hurt = { hpBefore: 5, hpAfter: 4, taken: 1, answers: ['swing-back'] };
    const blow = effect(3, 'melee-attack', mine, result);
    return [effect(2, 'damage', { target: ME }, hurt), { ...blow, cause: 2 }];
  }

  it('saves your life, or a goblin its own', () => {
    const saved = { hpBefore: 2, hpAfter: 2, taken: 9, answers: ['save-soul'] };
    expect(after(effect(2, 'damage', { target: ME }, saved))).toEqual(['your amulet saves you!']);
    expect(after(effect(2, 'damage', { target: GOBLIN }, saved))).toEqual([
      "the goblin's amulet saves it!",
    ]);
  });

  it('swings back, whether the blow lands, misses or is dodged', () => {
    const lines = [{ hit: true }, { hit: false }, { dodged: true }].map(
      (result) => after(...swung(result))[1],
    );
    expect(lines).toEqual([
      'you swing back at the goblin and hit!',
      'you swing back at the goblin and miss!',
      'you swing back at the goblin: the goblin dodges your blow!',
    ]);
  });

  it('leaves a blow that damage did not set off as it is told', () => {
    expect(after(effect(2, 'melee-attack', theirs, { hit: true }))).toEqual([
      'the goblin hits you!',
    ]);
  });
});

describe('a fight', () => {
  const mine = { source: ME, target: GOBLIN };
  const its = { source: GOBLIN, target: ME };
  const wound = { hpBefore: 6, hpAfter: 2.79999, taken: 3.20001 };
  it.each([
    [effect(2, 'melee-attack', mine, { hit: true }), 'you hit the goblin!'],
    [effect(2, 'melee-attack', mine, { hit: false }), 'you miss the goblin!'],
    [effect(2, 'melee-attack', its, { hit: true }), 'the goblin hits you!'],
    [
      effect(2, 'melee-attack', its, { hit: true, crushing: true }),
      'the goblin hits you, a crushing blow!',
    ],
    [
      effect(2, 'line-attack', mine, { hit: GOBLIN, thrown: 'pebble', crushing: true }),
      'you throw a pebble at the goblin and hit, a crushing blow!',
    ],
    [
      effect(2, 'cleave', mine, {
        hit: true,
        struck: [{ target: GOBLIN, onTarget: true, crushing: true }],
      }),
      'you hit the goblin! the goblin takes a crushing blow!',
    ],
    [
      effect(2, 'melee-attack', mine, { hit: true, procs: ['crit'] }),
      'you hit the goblin, a crit!',
    ],
    [
      effect(2, 'melee-attack', mine, { hit: true, crushing: true, procs: ['crit'] }),
      'you hit the goblin, a crushing crit!',
    ],
    [
      effect(2, 'line-attack', mine, { hit: GOBLIN, thrown: 'dagger', procs: ['crit'] }),
      'you throw a dagger at the goblin and hit, a crit!',
    ],
    [
      effect(2, 'cleave', mine, {
        hit: true,
        struck: [{ target: GOBLIN, onTarget: true, procs: ['crit'] }],
      }),
      'you hit the goblin! the goblin takes a crit!',
    ],
    [effect(2, 'melee-attack', its, { hit: false }), 'the goblin misses!'],
    [
      effect(2, 'melee-attack', { ...mine, shield: 'item:s' }, { hit: true }),
      'you hit the goblin with a shield!',
    ],
    [
      effect(2, 'line-attack', its, { hit: ME, thrown: 'dagger' }),
      'the goblin throws a dagger at you and hits!',
    ],
    [
      effect(2, 'line-attack', mine, { hit: null, thrown: 'pebble' }),
      'you throw a pebble at the goblin and miss!',
    ],
    [effect(2, 'damage', { target: ME }, wound), 'you take 3.2 damage, 2.8 hp left'],
    [effect(2, 'damage', { target: GOBLIN }, wound), 'the goblin takes 3.2 damage, 2.8 hp left'],
    [effect(2, 'melee-attack', its, { hit: false, dodged: true }), "you dodge the goblin's blow!"],
    [effect(2, 'melee-attack', mine, { hit: false, dodged: true }), 'the goblin dodges your blow!'],
    [
      effect(2, 'damage', { target: ME }, { ...wound, taken: 3.2, absorbed: 3.2 }),
      'your shell takes 3.2 damage',
    ],
    [
      effect(2, 'damage', { target: ME }, { hpBefore: 6, hpAfter: 5, taken: 3.2, absorbed: 2.2 }),
      'your shell takes 2.2 damage and breaks; you take 1 damage, 5 hp left',
    ],
    [
      effect(2, 'cleave', mine, { hit: true, struck: [{ target: GOBLIN, onTarget: true }] }),
      'you hit the goblin!',
    ],
    [effect(2, 'bleed', { target: ME }, { blood: 'entity:b' }), 'you bleed'],
  ])('is told in the second person: %#', (logged, line) => expect(after(logged)).toEqual([line]));

  it('ends in a death, told of what is no longer there', () => {
    const goblinDies = effect(2, 'die', { target: GOBLIN }, { corpse: 'entity:c' });
    expect(after({ ...goblinDies, changes: [change(GOBLIN, 'destroyed')] })).toEqual([
      'the goblin dies!',
    ]);
    const iDie = effect(2, 'die', { target: ME }, { corpse: 'entity:c' });
    expect(after({ ...iDie, changes: [change(ME, 'destroyed')] })).toEqual(['you die!']);
  });
});

describe('growing, and things', () => {
  const start = entry(2, 'action-start', { resource: ME });
  const sword = { 'item:s': { name: 'short sword' } };
  it.each([
    [effect(3, 'level-up', { entity: ME, level: 2 }), 'you gain a level'],
    [effect(3, 'level-up', { entity: GOBLIN, level: 2 }), 'the goblin gains a level'],
    [effect(3, 'experience', {}, { recipients: [{ entity: ME }] }), 'you gain experience'],
    [effect(3, 'discover-skill', { entity: ME, skill: 'swords' }), 'you discover a skill: swords'],
    [
      effect(3, 'raise-skill', { entity: ME, skill: 'swords' }, { level: 2.04 }),
      'you raise swords to 2.04',
    ],
    [effect(3, 'take', { by: ME, item: 'item:s' }), 'you pick up the short sword'],
    [{ ...effect(3, 'equip', { item: 'item:s' }), cause: 2 }, 'you put on the short sword'],
    [effect(3, 'depart', { entity: GOBLIN }), 'the goblin leaves by the stairs'],
  ])('are told: %#', (logged, line) => {
    const all = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 1), ...sword });
    expect(told([all, start, logged]).slice(1)).toEqual([line]);
  });
});

describe("a mob's skills", () => {
  const skills = [
    effect(2, 'discover-skill', { entity: GOBLIN, skill: 'swords' }),
    effect(3, 'raise-skill', { entity: GOBLIN, skill: 'swords' }, { level: 2.04 }),
  ];
  it('are not told to a player who sees it', () => expect(after(...skills)).toEqual([]));

  it('are told to a spectator', () => {
    const area = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 1) });
    expect(told([area, ...skills], new Map(), 'someone-else')).toEqual([
      'the goblin discovers a skill: swords',
      'the goblin raises swords to 2.04',
    ]);
  });
});

describe('being stopped', () => {
  function stopped(cause: LogEntry): string[] {
    return after(cause, entry(3, 'action-interrupted', { resource: ME, cause: 2 }));
  }
  it('names what I ran into, or the blow', () => {
    const contact = entry(2, 'contact', { resource: ME, result: { resources: [ME, GOBLIN] } });
    expect(stopped(contact)).toEqual(['you bump into the goblin']);
    expect(stopped(effect(2, 'damage', { target: ME }))).toEqual(['the blow interrupts you']);
  });

  it('at rest, says that it was a noise or who came into sight', () => {
    const heard = effect(2, 'hear', { listener: ME, kind: 'fight', loudness: 2, seen: false });
    expect(stopped(heard).at(-1)).toBe('the noise interrupts you');
    const seen = entry(3, 'action-interrupted', { resource: ME, result: { sees: GOBLIN } });
    expect(after(seen).at(-1)).toBe('you stop resting: a goblin comes into sight');
  });
});

describe('a noise', () => {
  const heard = { listener: ME, kind: 'fight', loudness: 2.345678, direction: 'north-east' };
  function hears(params: Keys): string[] {
    return after(effect(2, 'hear', { ...heard, seen: false, ...params }));
  }

  it.each([
    [{}, 'you hear fighting to the north-east (loudness 2.346)'],
    [{ kind: 'yell', direction: 'west' }, 'you hear a yell to the west (loudness 2.346)'],
    [
      { kind: 'yell', voice: 'howl', direction: 'west' },
      'you hear a howl to the west (loudness 2.346)',
    ],
    [{ kind: 'step', direction: 'south' }, 'you hear footsteps to the south (loudness 2.346)'],
    [{ direction: undefined }, 'you hear fighting right here (loudness 2.346)'],
    [{ kind: 'song' }, 'you hear a noise to the north-east (loudness 2.346)'],
  ])('from out of sight is told by what I learnt: %#', (params, line) =>
    expect(hears(params)).toEqual([line]),
  );

  it('names nobody, and has the exact loudness behind the rounded one', () => {
    const area = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 8, UNSEEN) });
    const scene = { resources: new Map(), userId: USER };
    const [line] = narrate([area, effect(2, 'hear', { ...heard, seen: false })], scene);
    expect(line!.parts.filter((part) => typeof part !== 'string')).toEqual([
      { shown: '2.346', exact: '2.345678' },
    ]);
  });

  it('is not told when I see what made it, nor when another hears it', () => {
    expect(hears({ seen: true })).toEqual([]);
    expect(hears({ listener: GOBLIN })).toEqual([]);
  });

  it('is told to a spectator by the name of who hears it', () => {
    const area = snapshot({ [ME]: me });
    const entries = [area, effect(2, 'hear', { ...heard, seen: false })];
    expect(told(entries, new Map(), 'someone-else')).toEqual([
      'alice hears fighting to the north-east (loudness 2.346)',
    ]);
  });

  it('of a yell names who yells in sight, and nobody out of sight', () => {
    const yell = { kind: 'yell', loudness: 495, from: { x: 8, y: 0 } };
    expect(after(effect(2, 'noise', { ...yell, by: ME }))).toEqual(['you yell!']);
    expect(after(effect(2, 'noise', { ...yell, by: GOBLIN }))).toEqual(['the goblin yells!']);
    const screech = { ...yell, by: GOBLIN, voice: 'screech' };
    expect(after(effect(2, 'noise', screech))).toEqual(['the goblin screeches!']);
    expect(after(effect(2, 'noise', { ...yell, by: GOBLIN, kind: 'fight' }))).toEqual([]);
    const hidden = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 8, UNSEEN) });
    expect(told([hidden, effect(2, 'noise', { ...yell, by: GOBLIN })])).toEqual([]);
  });

  it('that teaches me to listen interrupts me, not a blow', () => {
    const lines = after(
      effect(2, 'hear', { ...heard, seen: false }),
      { ...effect(3, 'discover-skill', { entity: ME, skill: 'listening' }), cause: 2 },
      entry(4, 'action-interrupted', { resource: ME, cause: 3 }),
    );
    expect(lines.slice(1)).toEqual(['you discover a skill: listening', 'the noise interrupts you']);
  });
});

describe('an attack from out of sight', () => {
  const from = { target: ME, direction: 'north-west' };
  function attacked(blow: LogEntry, params: Keys): string[] {
    return after(blow, { ...effect(3, 'feel', { ...from, ...params }), cause: blow.seq });
  }
  function strikes(hit: boolean): LogEntry {
    return effect(2, 'melee-attack', { source: 'entity:hidden', target: ME }, { hit });
  }
  function throws(hit: boolean): LogEntry {
    const result = { hit: hit ? ME : null, thrown: 'dart' };
    return effect(2, 'line-attack', { source: 'entity:hidden', target: ME }, result);
  }

  it.each([
    [strikes(true), true, 'something hits you from the north-west!'],
    [strikes(false), false, 'something misses you from the north-west!'],
    [throws(true), true, 'something throws a dart at you from the north-west and hits!'],
    [throws(false), false, 'something throws a dart at you from the north-west and misses!'],
  ])('is one line, with where it came from: %#', (blow, hit, line) => {
    expect(attacked(blow, { hit })).toEqual([line]);
  });

  it('is told by itself when the attack is not loaded', () => {
    expect(after({ ...effect(3, 'feel', { ...from, hit: false }), cause: 2 })).toEqual([
      'something misses you from the north-west!',
    ]);
  });
});

describe('what tells nothing', () => {
  it('is the bookkeeping, and what the rules skipped', () => {
    const quiet = [
      entry(2, 'intent', { resource: ME, actionSpec: { type: 'strike' } }),
      entry(3, 'action-start', { resource: ME, actionInProgress: { type: 'strike' } }),
      entry(4, 'action-end', { resource: ME, actionInProgress: { type: 'strike' } }),
      effect(5, 'next-stage', { target: GOBLIN }, { from: 'blood', into: 'dried-blood' }),
      effect(6, 'die', { target: GOBLIN }, { skipped: 'gone' }),
      effect(7, 'destroy', { target: GOBLIN }),
    ];
    expect(after(...quiet)).toEqual([]);
  });
});

function moves(seq: number, id: string, state: Keys): LogEntry {
  return entry(seq, 'action-progress', { resource: id, changes: [change(id, 'changed', state)] });
}

describe('seeing', () => {
  it('greets each creature in view once, with its article, and no pebble', () => {
    const area = snapshot({
      [ME]: me,
      [GOBLIN]: creature('jackal', 3),
      'entity:o': creature('ogre', 5),
      'entity:b': creature('bob', 2, { entityKind: 'player' }),
      'entity:p': creature('pebble', 1, { damageable: false }),
    });
    const lines = ['you see a jackal', 'you see an ogre', 'you see bob'];
    expect(told([area, moves(2, GOBLIN, creature('jackal', 2))])).toEqual(lines);
  });

  it('waits until the server says it is in sight, whoever moves', () => {
    const hidden = snapshot({ [ME]: me, [GOBLIN]: creature('jackal', 8, UNSEEN) });
    const round = moves(2, GOBLIN, creature('jackal', 3));
    const closer = moves(3, ME, { ...me, position: { x: 0, y: 2 } });
    closer.changes.push(change('entity:far', 'created', creature('ogre', 9)));
    expect(told([hidden])).toEqual([]);
    expect(told([hidden, round, closer])).toEqual(['you see a jackal', 'you see an ogre']);
  });

  it('tells only what was perceived once the whole log is served', () => {
    const area = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 3) });
    const unseen = { ...moves(2, 'entity:rat', creature('rat', 90)), perceived: false };
    const blow = effect(3, 'melee-attack', { source: GOBLIN, target: ME }, { hit: false });
    const mine = moves(4, ME, me);
    expect(told([area, unseen, blow, mine])).toEqual(['you see a goblin', 'the goblin misses!']);
  });

  it('leaves out what happens out of sight, and who does what from there', () => {
    const fight = { source: GOBLIN, target: 'entity:rat' };
    const area = snapshot({
      [ME]: me,
      [GOBLIN]: creature('goblin', 8, UNSEEN),
      'entity:rat': creature('rat', 7.4, UNSEEN),
    });
    const blows = [
      effect(2, 'melee-attack', fight, { hit: true }),
      effect(3, 'line-attack', { source: GOBLIN }, { hit: ME }),
    ];
    expect(told([area, ...blows])).toEqual(['something throws something at you and hits!']);
  });

  it('greets nobody again when the log starts in the middle, then only newcomers', () => {
    const goblin = moves(500, GOBLIN, creature('goblin', 3));
    const mine = moves(501, ME, me);
    const newcomer = moves(502, 'entity:o', creature('ogre', 4));
    expect(told([goblin, mine, newcomer])).toEqual(['you see an ogre']);
  });

  it('announces who arrives by the stairs instead', () => {
    const arrives = effect(2, 'appear', {}, { entity: 'entity:o' });
    const changes = [change('entity:o', 'created', creature('ogre', 4))];
    expect(after({ ...arrives, changes })).toEqual(['an ogre arrives by the stairs']);
  });
});

describe('a spectator', () => {
  it('is told of everyone by name, wherever they are, and sees no one in person', () => {
    const area = snapshot({ [ME]: me, [GOBLIN]: creature('goblin', 50) });
    const blow = effect(2, 'melee-attack', { source: ME, target: GOBLIN }, { hit: false });
    const gains = effect(3, 'experience', {}, { recipients: [{ entity: ME }] });
    expect(told([area, blow, gains], new Map(), 'someone-else')).toEqual([
      'alice misses the goblin!',
      'alice gains experience',
    ]);
  });
});
