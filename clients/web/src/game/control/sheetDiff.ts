// What differs between two sheets of a creature, as a player weighs it. Every number is the server's.
import type { ActionSheet, Blow, CreatureSheet, Stat } from '../../api/sheet.ts';
import { MISSING, type Shown } from '../../inspector/facts.ts';
import { percentOf } from '../../inspector/sheetParts.tsx';
import { QUANTITIES, shownIn } from '../../inspector/sheetNumbers.ts';
import { actionFactWords, actionWords, statWords } from '../../inspector/sheetWords.ts';
import type { Quantity } from '../../format/units.ts';

/** Which way is good for a number; none for what is only different. */
type Wish = 'more' | 'less' | 'none';

interface Entry {
  key: string;
  label: string;
  value: number | string;
  shown: Shown;
  wish: Wish;
}

export interface Difference {
  label: string;
  now: Shown;
  then: Shown;
  verdict: 'better' | 'worse' | 'changed';
}

/** A number; its key is its label. */
function entry(label: string, value: number, wish: Wish = 'more', quantity?: Quantity): Entry {
  return { key: label, label, value, shown: shownIn(value, quantity), wish };
}

function share(label: string, value: number, wish: Wish = 'more'): Entry {
  return { key: label, label, value, shown: percentOf(value), wish };
}

function blowEntries(name: string, blow: Blow): Entry[] {
  const weapon = blow.weapon ?? 'none';
  return [
    {
      ...{ key: `${name}: weapon`, label: `${name}: weapon`, value: weapon },
      ...{ shown: { value: weapon }, wish: 'none' },
    },
    entry(`${name}: damage`, blow.damageDraw.mean.value, 'more', 'hp'),
    entry(`${name}: accuracy`, blow.accuracy.value),
    share(`${name}: crushing hit`, blow.crushing),
    ...blow.procs.map(({ name: proc, chance }) => share(`${name}: ${proc} on a hit`, chance)),
    ...Object.entries(blow.damageTypes).map(([type, part]) =>
      share(`${name}: ${type} share`, part as number, 'none'),
    ),
  ];
}

/** The numbers of an action that are weighed, and which way is good. */
const FACT_WISHES: Readonly<Record<string, Wish>> = {
  duration: 'less',
  loudness: 'less',
  reach: 'more',
};

function actionEntries({ action, description: { blow, facts } }: ActionSheet): Entry[] {
  const name = actionWords(action);
  const weighed = facts.flatMap(({ fact, unit, breakdown }) => {
    const wish = FACT_WISHES[fact];
    const label = `${name}: ${actionFactWords(fact).toLowerCase()}`;
    return wish ? [entry(label, breakdown.value, wish, QUANTITIES[unit])] : [];
  });
  return [...(blow ? blowEntries(name, blow) : []), ...weighed];
}

function statEntry(stat: Stat): Entry {
  return stat.kind === 'load'
    ? entry(statWords(stat), stat.value, 'less', 'kilograms')
    : entry(statWords(stat), stat.value);
}

function healthEntries({ health }: CreatureSheet): Entry[] {
  if (!health) return [];
  return [
    entry('max hp', health.maxHp.value, 'more', 'hp'),
    entry('regeneration', health.hpPerSecond.value, 'more', 'regeneration'),
  ];
}

function entries(sheet: CreatureSheet): Entry[] {
  const { actions, defence, senses, stats } = sheet;
  const { vision } = senses;
  return [
    ...actions.flatMap((action) => actionEntries(action)),
    entry('evasion', defence.evasion.value),
    ...defence.mitigation.map(({ damageType, armour }) =>
      entry(`armour against ${damageType}`, armour.value),
    ),
    ...healthEntries(sheet),
    ...stats.map((stat) => statEntry(stat)),
    entry('hearing', senses.hearing.value),
    ...(vision ? [entry('sight', vision.value, 'more', 'length')] : []),
  ];
}

function verdictOf(now: Entry | undefined, then: Entry | undefined): Difference['verdict'] {
  if (typeof now?.value !== 'number' || typeof then?.value !== 'number') return 'changed';
  if (then.wish === 'none') return 'changed';
  return then.value > now.value === (then.wish === 'more') ? 'better' : 'worse';
}

function shownOf(entry: Entry | undefined): Shown {
  return entry?.shown ?? { value: MISSING };
}

/** The row of one number; none when it stays. */
function difference(was: Entry | undefined, is: Entry | undefined): Difference[] {
  if (was?.value === is?.value) return [];
  return [
    {
      label: (is ?? was)!.label,
      now: shownOf(was),
      then: shownOf(is),
      verdict: verdictOf(was, is),
    },
  ];
}

/** The rows of `then` that differ from `now`, then those only `now` has. */
export function differences(now: CreatureSheet, then: CreatureSheet): Difference[] {
  const before = new Map(entries(now).map((each) => [each.key, each]));
  const after = new Map(entries(then).map((each) => [each.key, each]));
  const keys = new Set([...after.keys(), ...before.keys()]);
  return [...keys].flatMap((key) => difference(before.get(key), after.get(key)));
}
