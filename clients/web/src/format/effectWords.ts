// The words for what a potion does (`docs/items.md` "Potions") and for what works on a creature for a while
// (`docs/creatures.md` "Timed effects"). Without words for something new, its key is shown.
import type { Resource } from '../resources/cache.ts';
import { field, numberField } from '../resources/fields.ts';
import { changesOf, type Change } from '../resources/timedEffects.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from './units.ts';

/** Words, and the same with the exact numbers. */
export interface Worded {
  value: string;
  title: string;
}

const CAPACITIES: Readonly<Record<string, string>> = {
  speed: 'walking speed',
  'attack-speed': 'attack speed',
  protection: 'armour',
  'step-noise': 'loudness of steps',
  hearing: 'keenness of hearing',
};

/** What is added to; all the rest is multiplied. */
const ADDED: ReadonlySet<string> = new Set(['protection']);

function plain(key: string): string {
  return key.replaceAll('-', ' ');
}

/** "berserk rage" */
export function effectName(name: string): string {
  return plain(name);
}

/** "walking speed ×1.5", "armour +6" */
export function changeWords({ capacity, amount }: Change): Worded {
  const what = CAPACITIES[capacity] ?? plain(capacity);
  const sign = ADDED.has(capacity) ? '+' : '×';
  return {
    value: `${what} ${sign}${formatNumber(amount)}`,
    title: `${what} ${sign}${exactNumber(amount)}`,
  };
}

export function changesWords(changes: readonly Change[]): Worded {
  const each = changes.map((change) => changeWords(change));
  return {
    value: each.map(({ value }) => value).join(', '),
    title: each.map(({ title }) => title).join(', '),
  };
}

type Tell = (draught: unknown) => Worded;

/** A sentence about the number `key`. */
function about(key: string, write: (number: string) => string, shown = formatNumber): Tell {
  return (draught) => {
    const amount = numberField(draught, key) ?? 0;
    return { value: write(shown(amount)), title: write(exactNumber(amount)) };
  };
}

function percent(share: number): string {
  return `${formatNumber(share * 100)}%`;
}

function lasting(draught: unknown): Worded {
  const seconds = numberField(draught, 'seconds') ?? 0;
  const changes = changesWords(changesOf(draught));
  return {
    value: `${changes.value}, for ${formatQuantity(seconds, 'time')}`,
    title: `${changes.title}, for ${exactQuantity(seconds, 'time')}`,
  };
}

/** By the effect it sets off. */
const DRAUGHTS: Readonly<Record<string, Tell>> = {
  heal: about('share', (amount) => `heals ${amount} of max hp at once`, percent),
  affect: lasting,
  'gain-max-hp': about('share', (amount) => `raises max hp by ${amount} of it, for good`, percent),
  'gain-strength': about('strength', (amount) => `raises strength by ${amount}, for good`),
  'gain-experience': about('levels', (amount) => `gives the experience of ${amount} of a level`),
};

/** What drinking `item` does; null for one that is no potion. */
export function draughtWords(item: Resource): Worded | null {
  const draught = field<unknown>(item, 'draught');
  const effect = field<unknown>(draught, 'effect');
  if (typeof effect !== 'string') return null;
  return DRAUGHTS[effect]?.(draught) ?? { value: plain(effect), title: plain(effect) };
}
