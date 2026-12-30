import type { DamageCurve, Odds } from '../api/odds.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from './units.ts';

/** "62.9% · 3.7 hp": the chance to hit, and what a hit takes. */
export function oddsShort({ hit, damage }: Odds): string {
  return `${formatNumber(hit.chance * 100)}% · ${formatQuantity(damage.mean, 'hp')}`;
}

function curveExact({ mean, sd }: DamageCurve): string {
  return `a gaussian of mean ${exactNumber(mean)}, sd ${exactNumber(sd)} hp`;
}

/** The distributions in full. */
export function oddsExact({ hit, damage, duration }: Odds): string {
  return (
    `Hits when a gaussian of mean ${exactNumber(hit.mean)}, sd ${exactNumber(hit.sd)} is above 0: ` +
    `a chance of ${exactNumber(hit.chance)}. ` +
    `It is crushing above ${exactNumber(hit.crushing.above)}: a chance of ${exactNumber(hit.crushing.chance)}. ` +
    `A plain hit takes ${curveExact(damage.plain)}, a crushing one ${curveExact(damage.crushing)}, after armour: ` +
    `${exactNumber(damage.mean)} hp on average. ` +
    `It takes ${exactQuantity(duration, 'time')}.`
  );
}
