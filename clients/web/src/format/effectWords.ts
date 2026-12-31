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
  if (capacity === 'mitigation') return `+${write.number(amount)} armour against everything`;
  return `${CAPACITIES[capacity] ?? plain(capacity)} ×${write.number(amount)}`;
}

/** "axes skill +2" */
function skillsWords(skills: readonly Change[], write: Numbers): string {
  return joined(
    skills.map(({ capacity, amount }) => `${plain(capacity)} skill +${write.number(amount)}`),
  );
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
  'swing-back': {
    gives: () => 'strikes back when struck',
    left: (count) => `${count} swing backs`,
  },
  'save-soul': {
    gives: () => 'saves its wearer from a deadly blow',
    left: (count) => `${count} soul saves`,
  },
};

/** The uses that answer damage, one at a time: what such a charge does is said with how often. */
const ANSWERS: readonly string[] = ['swing-back', 'save-soul'];

/** "strikes back when struck, once a minute"; nothing for a use that answers no damage. */
function answerWords(use: string, refill: number, write: Numbers): string {
  if (!ANSWERS.includes(use)) return '';
  const often = refill === 60 ? 'once a minute' : `once in ${write.number(refill / 60)} minutes`;
  return `${USES[use]!.gives('1')}, ${often}`;
}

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
  return `each second gives back ${amountWords(mending, 'hp', write)}`;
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

/** "7 dodges"; "1 of 3 cleaves" of one that comes back */
function usesLeft({ use, left, most }: NonNullable<TimedEffect['uses']>, write: Numbers): string {
  const count =
    most === undefined ? write.number(left) : `${write.number(left)} of ${write.number(most)}`;
  return USES[use]?.left(count) ?? count;
}

function timeLeft({ until, worn }: TimedEffect, now: number, write: Numbers): string {
  if (worn !== undefined) return '';
  return until === undefined ? 'until whole' : `${write.time(until - now)} left`;
}

function leftWords(effect: TimedEffect, now: number, write: Numbers): string {
  return joined([effect.uses ? usesLeft(effect.uses, write) : '', timeLeft(effect, now, write)]);
}

/** What is left of `effect` at game time `now`: "7 dodges, 58 s left" */
export function effectLeft(effect: TimedEffect, now: number): Worded {
  return worded((write) => leftWords(effect, now, write));
}

/** What `effect` changes, and what is left of it at `now`. */
export function effectState(effect: TimedEffect, now: number): Worded {
  return worded((write) =>
    joined([
      changesWords(effect.changes, write),
      skillsWords(effect.skills ?? [], write),
      answerWords(effect.uses?.use ?? '', effect.uses?.refill ?? 0, write),
      leftWords(effect, now, write),
    ]),
  );
}

/** What the charges of an enchantment do, and in how long they all come back. */
function chargesWords(enchantment: unknown, write: Numbers): string {
  const charges = field<unknown>(enchantment, 'charges');
  if (charges === undefined) return '';
  const seconds = numberField(charges, 'refill') ?? 0;
  const answer = answerWords(String(field(charges, 'use')), seconds, write);
  if (answer !== '') return `${answer}; fills up from empty when put on`;
  const refill = write.time(seconds);
  return `${supplyWords({ supply: charges }, write)}; fills up in ${refill}, from empty when put on`;
}

/** What `item` does for whoever wears or wields it; null for one that isn't enchanted. */
export function enchantmentWords(item: Resource): Worded | null {
  const enchantment = field<unknown>(item, 'enchantment');
  if (enchantment === undefined) return null;
  return worded((write) =>
    joined([
      changesWords(changesOf(enchantment), write),
      skillsWords(changesOf(enchantment, 'skills'), write),
      mendingWords(enchantment, write),
      chargesWords(enchantment, write),
    ]),
  );
}

type Tell = (draught: unknown, write: Numbers) => string;

/** By the first effect it sets off. */
const DRAUGHTS: Readonly<Record<string, Tell>> = {
  heal: (draught, write) =>
    `heals ${amountWords(field(draught, 'amount'), 'hp', write)}, then ${templateWords(field(draught, 'effectTemplate'), write)}`,
  affect: (draught, write) => templateWords(field(draught, 'effectTemplate'), write),
  'gain-max-hp': (draught, write) =>
    `raises max hp by ${write.shareOf(numberField(draught, 'share') ?? 0)} it, for good`,
  'gain-strength': (draught, write) =>
    `raises strength by ${write.number(numberField(draught, 'strength') ?? 0)} for good, and max hp with it`,
  'gain-experience': (draught, write) =>
    `gives the experience of ${write.number(numberField(draught, 'levels') ?? 0)} of a level`,
};

/** What drinking `item` does; null for one that is no potion. */
export function draughtWords(item: Resource): Worded | null {
  const draught = field<unknown>(item, 'draught');
  const effect = field<unknown>(draught, 'effect');
  if (typeof effect !== 'string') return null;
  return worded((write) => DRAUGHTS[effect]?.(draught, write) ?? plain(effect));
}

/** "3.1% of hits crit": what a weapon does on some of its hits; null for one that has nothing of the kind. */
export function procWords(item: Resource): Worded | null {
  const procs = Object.entries(field<Record<string, number>>(item.weapon, 'procs') ?? {});
  if (procs.length === 0) return null;
  return worded((write) =>
    joined(procs.map(([name, chance]) => `${write.shareOf(chance)} hits ${plain(name)}`)),
  );
}
