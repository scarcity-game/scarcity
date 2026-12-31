// The descent's player handling items: a pick-up and a drop, each of which made the item anew, and a potion drunk to
// the last (nothing left of it to show).
import { DESCENT, DESCENT_PLAYER, descentLog } from './fixtures.ts';

const PICKED = 'item:00000000-0000-4000-8000-0000000009a1';
const DROPPED = 'item:00000000-0000-4000-8000-0000000009a2';
const DRUNK = 'item:00000000-0000-4000-8000-0000000009a3';
const SWORD = 'item:00000000-0000-4000-8000-000000000808';
const AXE = 'item:00000000-0000-4000-8000-000000000823';

const LAST = descentLog[descentLog.length - 1]!.seq;

/** Each with the number of the line that caused it, counted from 1. */
const EVENTS: [type: string, params: object, result: object, cause?: number][] = [
  ['take', { item: PICKED, by: DESCENT_PLAYER }, {}],
  ['create-item', {}, { item: SWORD }, 1],
  ['drop', { item: DROPPED, by: DESCENT_PLAYER }, {}],
  ['settle', {}, {}, 3],
  ['create-item', {}, { item: AXE }, 4],
  ['drink', { item: DRUNK }, { by: DESCENT_PLAYER, drunk: 'potion of speed' }],
];

const NAMES = [
  [PICKED, 'short sword'],
  [DROPPED, 'hand axe'],
];

const entries = EVENTS.map(([type, params, result, cause], i) => ({
  seq: LAST + 1 + i,
  area: DESCENT,
  time: 3725,
  kind: 'effect',
  cause: cause === undefined ? null : LAST + cause,
  root: LAST + 1,
  resource: null,
  draws: [],
  changes:
    i === 0
      ? NAMES.map(([id, name]) => ({ id, type: 'item', op: 'snapshot', state: { name } }))
      : [],
  category: 'game',
  type: 'item',
  level: 5,
  loggedEffect: { type, params },
  result,
}));

const all = [...descentLog, ...entries];

/** The log's reply for what is after `seq`. */
export function itemLog(seq: number): object {
  return {
    entries: all.filter((entry) => entry.seq > seq),
    first: 1,
    last: LAST + entries.length,
  };
}

/** What makes the page read them. */
export const itemFrame = {
  type: 'changes',
  area: DESCENT,
  fromLogSeq: LAST,
  logSeq: LAST + entries.length,
  changes: [],
};
