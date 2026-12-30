import type { DamageCurve, Odds, ProcOdds } from '../api/odds.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from './units.ts';

/** "62.9% · 3.7 hp": the chance to hit, and what a hit takes. */
export function oddsShort({ hit, damage }: Odds): string {
  return `${formatNumber(hit.chance * 100)}% · ${formatQuantity(damage.mean, 'hp')}`;
}

function curveExact({ mode, left, right }: DamageCurve): string {
  return `a split gaussian of mode ${exactNumber(mode)}, sd ${exactNumber(left)} below it and ${exactNumber(right)} above it, in hp`;
}

function procExact({ name, chance, damage }: ProcOdds): string {
  return `A hit has a chance of ${exactNumber(chance)} of a ${name}, for ${exactNumber(damage)} times the damage. `;
}

/** The distributions in full. */
export function oddsExact({ hit, damage, duration }: Odds): string {
  return (
    `Hits when a gaussian of mean ${exactNumber(hit.mean)}, sd ${exactNumber(hit.sd)} is above 0: ` +
    `a chance of ${exactNumber(hit.chance)}. ` +
    `It is crushing above ${exactNumber(hit.crushing.above)}: a chance of ${exactNumber(hit.crushing.chance)}. ` +
    `A plain hit takes ${curveExact(damage.plain)}; a crushing one ${curveExact(damage.crushing)}; after armour. ` +
    damage.procs.map((proc) => procExact(proc)).join('') +
    `A hit takes ${exactNumber(damage.mean)} hp on average. ` +
    `It takes ${exactQuantity(duration, 'time')}.`
  );
}
