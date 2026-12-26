// The words for what a potion does (`docs/items.md` "Potions") and for what works on a creature for a while
// (`docs/creatures.md` "Timed effects"). Without words for something new, its key is shown.
import type { Resource } from '../resources/cache.ts';
import { field, numberField } from '../resources/fields.ts';
import { changesOf, type Change, type TimedEffect } from '../resources/timedEffects.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from './units.ts';

/** Words, and the same with the exact numbers. */
export interface Worded {
  value: string;
  title: string;
}

/** How a sentence writes its numbers. */
interface Numbers {
  number: (value: number) => string;
  /** "20% of" */
  shareOf: (share: number) => string;
  time: (seconds: number) => string;
}

const ROUNDED: Numbers = {
  number: formatNumber,
  shareOf: (share) => `${formatNumber(share * 100)}% of`,
  time: (seconds) => formatQuantity(seconds, 'time'),
};

const EXACT: Numbers = {
  number: exactNumber,
  shareOf: (share) => `${exactNumber(share)} of`,
  time: (seconds) => exactQuantity(seconds, 'time'),
};

type Sentence = (write: Numbers) => string;

function worded(sentence: Sentence): Worded {
  return { value: sentence(ROUNDED), title: sentence(EXACT) };
}

/** The parts that say something, joined. */
function joined(parts: readonly string[], by = ', '): string {
  return parts.filter((part) => part !== '').join(by);
}

function plain(key: string): string {
  return key.replaceAll('-', ' ');
}

/** "berserk rage", "dodging (10)" */
export function effectName(name: string, level?: number): string {
  return level === undefined ? plain(name) : `${plain(name)} (${level})`;
}

const CAPACITIES: Readonly<Record<string, string>> = {
  'step-noise': 'loudness of steps',
  hearing: 'keenness of hearing',
};

/** "strength ×2", "everything but waiting takes 40% of its time" */
function changeWords({ capacity, amount }: Change, write: Numbers): string {
  if (capacity === 'speed')
    return `everything but waiting takes ${write.shareOf(1 / amount)} its time`;
  if (capacity === 'mending') return `${write.number(amount)} hp/s`;
  return `${CAPACITIES[capacity] ?? plain(capacity)} ×${write.number(amount)}`;
}

function changesWords(changes: readonly Change[], write: Numbers): string {
  return joined(changes.map((change) => changeWords(change, write)));
}

/** An `Amount`: "10 hp or 20% of max hp, whichever is more" */
function amountWords(amount: unknown, unit: string, write: Numbers): string {
  const flat = numberField(amount, 'flat') ?? 0;
  const share = numberField(amount, 'share') ?? 0;
  const parts = [
    flat > 0 ? `${write.number(flat)} ${unit}` : '',
    share > 0 ? `${write.shareOf(share)} max ${unit}` : '',
  ];
  return joined(parts, ' or ') + (flat > 0 && share > 0 ? ', whichever is more' : '');
}

interface UseWords {
  /** What so many of them do, before the effect is used. */
  gives: (count: string) => string;
  /** "7 dodges" */
  left: (count: string) => string;
}

const USES: Readonly<Record<string, UseWords>> = {
  dodge: {
    gives: (count) => `the next ${count} blows that would hit miss`,
    left: (count) => `${count} dodges`,
  },
  cleave: {
    gives: (count) =>
      `strikes roll against every enemy in reach, and one success hits them all, ${count} times`,
    left: (count) => `${count} cleaves`,
  },
  absorb: {
    gives: () => '',
    left: (count) => `${count} hp`,
  },
  land: {
    gives: (count) => `until ${count} attacks land`,
    left: (count) => `${count} hits`,
  },
};

function supplyWords(template: unknown, write: Numbers): string {
  const supply = field<unknown>(template, 'supply');
  const use = field<unknown>(supply, 'use');
  if (typeof use !== 'string') return '';
  const amount = field<unknown>(supply, 'amount');
  if (use === 'absorb') return `takes damage of up to ${amountWords(amount, 'hp', write)} for you`;
  const count = write.number(numberField(amount, 'flat') ?? 0);
  return USES[use]?.gives(count) ?? `${count} × ${plain(use)}`;
}

function mendingWords(template: unknown, write: Numbers): string {
  const mending = field<unknown>(template, 'mending');
  if (mending === undefined) return '';
  return `each second gives back ${amountWords(mending, 'hp', write)}, blows or not`;
}

/** How long a template works: "for 40 s", "at least 20 s, at most 90 s". */
function spanWords(template: unknown, write: Numbers): string {
  const span = field<unknown>(template, 'span');
  const [until, least, renews, most] = ['until', 'least', 'renews', 'most'].map((key) => {
    const seconds = numberField(span, key);
    return seconds === undefined ? undefined : write.time(seconds);
  });
  if (until === undefined) return `until whole, at least ${least ?? ''}`;
  if (renews !== undefined)
    return `until ${renews} after the last blow struck or taken, at most ${most ?? until}`;
  const usedUp = field<unknown>(template, 'supply') !== undefined;
  return joined([least ? `at least ${least}` : '', `${usedUp ? 'at most' : 'for'} ${until}`]);
}

/** What an `effectTemplate` will do. */
function templateWords(template: unknown, write: Numbers): string {
  return joined([
    changesWords(changesOf(template), write),
    mendingWords(template, write),
    supplyWords(template, write),
    spanWords(template, write),
  ]);
}

function leftWords({ uses, until }: TimedEffect, now: number, write: Numbers): string {
  return joined([
    uses ? (USES[uses.use]?.left(write.number(uses.left)) ?? write.number(uses.left)) : '',
    until === undefined ? 'until whole' : `${write.time(until - now)} left`,
  ]);
}

/** What is left of `effect` at game time `now`: "7 dodges, 58 s left" */
export function effectLeft(effect: TimedEffect, now: number): Worded {
  return worded((write) => leftWords(effect, now, write));
}

/** What `effect` changes, and what is left of it at `now`. */
export function effectState(effect: TimedEffect, now: number): Worded {
  return worded((write) =>
    joined([changesWords(effect.changes, write), leftWords(effect, now, write)]),
  );
}

type Tell = (draught: unknown, write: Numbers) => string;

function numberOf(draught: unknown, key: string): number {
  return numberField(draught, key) ?? 0;
}

/** By the first effect it sets off. */
const DRAUGHTS: Readonly<Record<string, Tell>> = {
  heal: (draught, write) =>
    `heals ${amountWords(field(draught, 'amount'), 'hp', write)}, then ${templateWords(field(draught, 'effectTemplate'), write)}`,
  affect: (draught, write) => templateWords(field(draught, 'effectTemplate'), write),
  'gain-max-hp': (draught, write) =>
    `raises max hp by ${write.shareOf(numberOf(draught, 'share'))} it, for good`,
  'gain-strength': (draught, write) =>
    `raises strength by ${write.number(numberOf(draught, 'strength'))}, for good`,
  'gain-experience': (draught, write) =>
    `gives the experience of ${write.number(numberOf(draught, 'levels'))} of a level`,
};

/** What drinking `item` does; null for one that is no potion. */
export function draughtWords(item: Resource): Worded | null {
  const draught = field<unknown>(item, 'draught');
  const effect = field<unknown>(draught, 'effect');
  if (typeof effect !== 'string') return null;
  return worded((write) => DRAUGHTS[effect]?.(draught, write) ?? plain(effect));
}
