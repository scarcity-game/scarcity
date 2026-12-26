// The descent's player with potions drunk: what the log tells of them, and what works on it then.
import { DESCENT, descentLog, DESCENT_GOBLIN, DESCENT_PLAYER } from './fixtures.ts';

const NOW = 3725;

/** What works on the player at the end; `busySheet` was worked out with the same. */
const EFFECTS = [
  {
    name: 'berserk-rage',
    changes: { speed: 2.5, strength: 2 },
    span: { until: 3752.4, renews: 30, most: 3811 },
  },
  {
    name: 'accuracy',
    level: 5,
    changes: { accuracy: 2 },
    uses: { use: 'land', left: 3 },
    span: { until: 3812, least: 3742 },
  },
  {
    name: 'dodging',
    level: 10,
    changes: {},
    uses: { use: 'dodge', left: 7 },
    span: { until: 3783.4 },
  },
  {
    name: 'stone-shell',
    level: 10,
    changes: {},
    uses: { use: 'absorb', left: 5.4321 },
    span: { until: 3781.6 },
  },
];

const player = { entity: DESCENT_PLAYER };
const itsBlow = { source: DESCENT_GOBLIN, target: DESCENT_PLAYER };

/** Each effect logged: its type, its params and its result. */
const EVENTS: [type: string, params: object, result: object][] = [
  ['drink', {}, { by: DESCENT_PLAYER, drunk: 'potion of healing (2)' }],
  ['heal', player, { hpBefore: 1.9142, hpAfter: 7.3, maxHp: 10.5 }],
  ['drink', {}, { by: DESCENT_PLAYER, drunk: 'potion of accuracy (5)' }],
  ['affect', player, { timedEffect: EFFECTS[1], again: false }],
  ['melee-attack', itsBlow, { hit: false, dodged: true }],
  ['melee-attack', itsBlow, { hit: true }],
  [
    'damage',
    { target: DESCENT_PLAYER },
    { hpBefore: 7.3, hpAfter: 7.3, taken: 2.1879, absorbed: 2.1879 },
  ],
];

/** The messages' types; the rest are of items. */
const TYPES: Readonly<Record<string, string>> = { 'melee-attack': 'attack', damage: 'damage' };

const LAST = descentLog[descentLog.length - 1]!.seq;

const entries = [
  ...descentLog,
  ...EVENTS.map(([type, params, result], i) => ({
    seq: LAST + 1 + i,
    area: DESCENT,
    time: NOW,
    kind: 'effect',
    cause: null,
    root: LAST + 1,
    resource: null,
    draws: [],
    changes: [],
    category: 'game',
    type: TYPES[type] ?? 'item',
    level: 5,
    loggedEffect: { type, params },
    result,
  })),
];

/** The log's reply for what is after `seq`. */
export function drunkLog(seq: number): object {
  return {
    entries: entries.filter((entry) => entry.seq > seq),
    first: 1,
    last: LAST + EVENTS.length,
  };
}

/** What the socket sends when the player has drunk them. */
export const drunkFrame = {
  type: 'changes',
  area: DESCENT,
  fromLogSeq: LAST,
  logSeq: LAST + EVENTS.length,
  changes: [
    { id: DESCENT_PLAYER, resourceKind: 'entity', version: 6, set: { timedEffects: EFFECTS } },
  ],
};
