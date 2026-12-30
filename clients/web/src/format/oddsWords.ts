import type { Odds } from '../api/odds.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from './units.ts';

/** "62.9% · 3.7 hp": the chance to hit, and what a hit takes. */
export function oddsShort({ hit, damage }: Odds): string {
  return `${formatNumber(hit.chance * 100)}% · ${formatQuantity(damage.mean, 'hp')}`;
}

/** The distributions in full. */
export function oddsExact({ hit, damage, duration }: Odds): string {
  return (
    `Hits when a gaussian of mean ${exactNumber(hit.mean)}, sd ${exactNumber(hit.sd)} is above 0: ` +
    `a chance of ${exactNumber(hit.chance)}. ` +
    `A hit takes a gaussian of mean ${exactNumber(damage.mean)}, sd ${exactNumber(damage.sd)} hp, after armour. ` +
    `It takes ${exactQuantity(duration, 'time')}.`
  );
}
