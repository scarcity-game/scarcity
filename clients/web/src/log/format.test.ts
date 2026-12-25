import { describe, expect, it } from 'vitest';
import {
  fmtValue,
  drawText,
  shortId,
  entityOf,
  describe as describeFn,
  contactPartner,
  exactDetail,
  formatLogTime,
} from './format.ts';
import type { LogEntry } from './types.ts';

describe('fmtValue', () => {
  it('formats numbers to 4 significant figures', () => {
    expect(fmtValue(1)).toBe('1');
    expect(fmtValue(3.71)).toBe('3.71');
    expect(fmtValue(3.714159)).toBe('3.714');
  });

  it('formats booleans and null/undefined as strings', () => {
    expect(fmtValue(true)).toBe('true');
    expect(fmtValue(false)).toBe('false');
    expect(fmtValue(null)).toBe('null');
    expect(fmtValue(undefined)).toBe('undefined');
  });

  it('formats objects with min/max as interval notation', () => {
    expect(fmtValue({ min: 0.5, max: 4.0 })).toBe('[0.5, 4)');
  });

  it('formats arrays by mapping fmtValue to each element', () => {
    expect(fmtValue([1, 2, 3])).toBe('[1, 2, 3]');
  });

  it('formats other objects as JSON strings', () => {
    expect(fmtValue({ a: 1 })).toBe('{"a":1}');
  });
});

describe('drawText', () => {
  it('formats a draw with for, dist and other properties', () => {
    const draw = {
      for: 'damage',
      dist: 'gaussian',
      mean: 2.5,
      sd: 1.0,
      truncate: { min: 0.5, max: 4.0 },
      value: 2.5,
    };
    expect(drawText(draw)).toBe('damage: gaussian mean=2.5 sd=1 truncate=[0.5, 4) -> value=2.5');
  });

  it('formats a draw with different properties', () => {
    const draw = {
      for: 'break',
      dist: 'bernoulli',
      p: 0.5,
      u: 0.9,
      value: false,
    };
    expect(drawText(draw)).toBe('break: bernoulli p=0.5 u=0.9 -> value=false');
  });

  it('formats a draw with categorical distribution', () => {
    const draw = {
      for: 'behaviour',
      dist: 'categorical',
      weights: [2.0, 1.0, 1.0],
      u: 0.61,
      value: 1,
    };
    expect(drawText(draw)).toBe('behaviour: categorical weights=[2, 1, 1] u=0.61 -> value=1');
  });
});

describe('shortId', () => {
  it('formats an ID with prefix and suffix', () => {
    expect(shortId('entity:00000000-0000-4000-8000-000000000004')).toBe('entity:…0004');
  });
});

describe('entityOf', () => {
  it('returns resource when present', () => {
    const entry = { resource: 'entity:123' } as unknown as LogEntry;
    expect(entityOf(entry)).toBe('entity:123');
  });

  it('returns effect target when present and is a string', () => {
    const entry = { loggedEffect: { params: { target: 'entity:456' } } } as unknown as LogEntry;
    expect(entityOf(entry)).toBe('entity:456');
  });

  it('returns first entity change id when no resource or target', () => {
    const entry = { changes: [{ type: 'entity', id: 'entity:789' }] } as unknown as LogEntry;
    expect(entityOf(entry)).toBe('entity:789');
  });

  it('returns effect source when present and is a string (fallback)', () => {
    const entry = { loggedEffect: { params: { source: 'entity:abc' } } } as unknown as LogEntry;
    expect(entityOf(entry)).toBe('entity:abc');
  });

  it('returns null when no entity identifier found', () => {
    const entry = {} as unknown as LogEntry;
    expect(entityOf(entry)).toBeNull();
  });
});

describe('interruption', () => {
  const interrupted: LogEntry = {
    seq: 1,
    area: 'a',
    time: 5,
    kind: 'action-interrupted',
    cause: null,
    root: 1,
    resource: 'entity:a',
    actionInProgress: { type: 'step' },
    result: { reached: false, stoppedAt: { x: 3, y: 2.5 } },
    draws: [],
    changes: [],
  };
  it('describes where an interrupted action stopped', () => {
    expect(describeFn(interrupted)).toBe('interrupted step at (3, 2.5) m');
    expect(describeFn({ ...interrupted, result: undefined })).toBe('interrupted step');
  });
  it('names what a contact touches besides the mover, or none for the boundary', () => {
    const contact = {
      ...interrupted,
      kind: 'contact',
      result: { resources: ['entity:a', 'entity:b'] },
    };
    expect(contactPartner(contact, 'entity:a')).toBe('entity:b');
    expect(
      contactPartner({ ...contact, result: { resources: ['entity:a', 'boundary'] } }, 'entity:a'),
    ).toBeNull();
    expect(describeFn(contact)).toContain('contact');
  });
});

describe('describe', () => {
  it('describes action-start entries', () => {
    const entry = {
      kind: 'action-start',
      actionInProgress: { type: 'move' },
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('start move');
  });

  it('describes action-progress entries by where the channel got to', () => {
    const entry = {
      kind: 'action-progress',
      actionInProgress: { type: 'step' },
      result: { from: { x: 8, y: 4 }, at: { x: 8, y: 4.5 }, distance: 0.5, blocked: false },
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('step at (8, 4.5) m');
    const stopped = {
      ...entry,
      result: { at: { x: 8, y: 5.5 }, blocked: true },
    } as unknown as LogEntry;
    expect(describeFn(stopped)).toBe('step at (8, 5.5) m, blocked');
  });

  it('describes action-end entries', () => {
    const entry = { kind: 'action-end', actionInProgress: { type: 'move' } } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('end move');
  });

  it('describes action-cancelled entries', () => {
    const entry = {
      kind: 'action-cancelled',
      actionInProgress: { type: 'move' },
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('cancelled move');
  });

  it('describes effect entries with result', () => {
    const entry = {
      kind: 'effect',
      loggedEffect: { type: 'damage' },
      result: 5,
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('damage -> 5');
  });

  it('describes effect entries without result', () => {
    const entry = { kind: 'effect', loggedEffect: { type: 'damage' } } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('damage');
  });

  it.each([
    ['die', { corpse: 'entity:c', lasts: 200 }, 'dies, leaving entity:…c'],
    [
      'bleed',
      { threshold: 0.2, gap: 0.1, blood: 'entity:b', on: null, at: { x: 1, y: 2 }, lasts: 100 },
      'bleeds: entity:…b on the floor at (1, 2) m',
    ],
    [
      'bleed',
      {
        threshold: 0.2,
        gap: 0.1,
        blood: 'entity:b',
        on: 'entity:w',
        at: { x: 1, y: 2 },
        lasts: 100,
      },
      'bleeds: entity:…b on the wall entity:…w at (1, 2) m',
    ],
    ['bleed', { threshold: 0.3 }, 'does not bleed'],
    ['bleed', { skipped: 'no blood' }, 'bleed -> skipped: no blood'],
    ['next-stage', { from: 'blood', into: 'dried-blood', lasts: 350 }, 'blood becomes dried-blood'],
  ])('describes a %s entry', (type, result, text) => {
    const entry = {
      kind: 'effect',
      loggedEffect: { type, params: { target: 'entity:t' } },
      result,
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe(text);
  });

  it('writes character levels as the whole level and the progress, and leaves a skill level a number', () => {
    function effect(type: string, result: unknown): LogEntry {
      return { kind: 'effect', loggedEffect: { type }, result } as unknown as LogEntry;
    }
    const gained = effect('experience', {
      recipients: [{ share: 0.25, levelBefore: 1.4000000004, levelAfter: 1.42512345 }],
    });
    expect(describeFn(gained)).toBe(
      'experience -> {"recipients":[{"share":0.25,"levelBefore":"1 (40% to 2)","levelAfter":"1 (43% to 2)"}]}',
    );
    expect(exactDetail(gained)).toBe(
      '{"recipients":[{"share":0.25,"levelBefore":1.4000000004,"levelAfter":1.42512345}]}',
    );
    expect(
      describeFn(effect('level-up', { level: 2, attributes: { level: 2.31, strength: 3 } })),
    ).toBe('level-up -> {"level":2,"attributes":{"level":"2 (31% to 3)","strength":3}}');
    expect(describeFn(effect('raise-skill', { skill: 'swords', level: 2.04 }))).toBe(
      'raise-skill -> {"skill":"swords","level":2.04}',
    );
  });

  it('describes line-attack effect entries with hit', () => {
    const entry = {
      kind: 'effect',
      loggedEffect: { type: 'line-attack', params: { source: 'entity:123', target: 'entity:456' } },
      result: { hit: 'entity:789' },
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('line-attack at entity:456 -> hit entity:789');
  });

  it('describes line-attack effect entries with miss and coordinates', () => {
    const entry = {
      kind: 'effect',
      loggedEffect: { type: 'line-attack', params: { source: 'entity:123', target: 'entity:456' } },
      result: { hit: null, point: { x: 1.234, y: 5.678 } },
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe(
      'line-attack at entity:456 -> missed, landed at (1.234, 5.678) m',
    );
  });

  it('describes line-attack effect entries with miss without coordinates', () => {
    const entry = {
      kind: 'effect',
      loggedEffect: { type: 'line-attack', params: { source: 'entity:123', target: 'entity:456' } },
      result: {},
    } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('line-attack at entity:456 -> missed');
  });
});

describe('describe: intents and the other kinds', () => {
  const intent = {
    kind: 'intent',
    controller: { kind: 'service', principal: 'orbital' },
    actionSpec: { type: 'throw', params: {} },
  };
  it('describes an intent as who chose what, whatever it reported', () => {
    expect(describeFn(intent as unknown as LogEntry)).toBe('orbital chose throw');
    expect(describeFn({ ...intent, reported: { choices: ['wait'] } } as unknown as LogEntry)).toBe(
      'orbital chose throw',
    );
    expect(describeFn({ ...intent, reported: 'x' } as unknown as LogEntry)).toBe(
      'orbital chose throw',
    );
    expect(
      describeFn({
        ...intent,
        reported: { draw: { dist: 'uniform', u: 0.5, value: 1 } },
      } as unknown as LogEntry),
    ).toBe('orbital chose throw');
  });
  it('names a user controller by the end of its id, and a missing one generically', () => {
    const user = { ...intent, controller: { kind: 'user', sub: '1111-2222-abcd' } };
    expect(describeFn(user as unknown as LogEntry)).toBe('user …abcd chose throw');
    expect(describeFn({ kind: 'intent' } as unknown as LogEntry)).toBe(
      'controller chose an action',
    );
  });
  it('describes snapshot entries', () => {
    const entry = { kind: 'snapshot', changes: [{ id: 'entity:123' }] } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('snapshot (1 resources)');
  });

  it('describes other kinds by their kind', () => {
    const entry = { kind: 'other-kind' } as unknown as LogEntry;
    expect(describeFn(entry)).toBe('other-kind');
  });
});

describe('formatLogTime', () => {
  it('formats time in a fitting unit', () => {
    expect(formatLogTime(123.456)).toBe('2:03');
    expect(formatLogTime(10.0)).toBe('10 s');
  });
});

describe('a noise heard, in the Game tab', () => {
  const params = {
    listener: 'entity:me',
    kind: 'fight',
    loudness: 2.345678,
    direction: 'north-east',
    seen: false,
  };
  const heard: LogEntry = {
    seq: 1,
    area: 'area:a',
    time: 1,
    kind: 'effect',
    cause: null,
    root: 1,
    resource: null,
    loggedEffect: { type: 'hear', params },
    draws: [],
    changes: [],
  };

  it('is about who heard it, with what it learnt, exact on hover', () => {
    expect(entityOf(heard)).toBe('entity:me');
    expect(describeFn(heard)).toBe('hears fighting to the north-east, loudness 2.346');
    expect(exactDetail(heard)).toContain('2.345678');
  });
});
