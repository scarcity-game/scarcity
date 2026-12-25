import type { StrikeOdds } from '../../api/odds.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../../format/units.ts';

/** "63% to hit, 4.2 ± 0.42 damage, 1.1 s"; the distributions in full on hover. */
export function OddsText({ odds }: { odds: StrikeOdds }) {
  const { hit, damage, duration } = odds;
  const exact =
    `Hits when a gaussian of mean ${exactNumber(hit.mean)}, sd ${exactNumber(hit.sd)} is above 0: ` +
    `a chance of ${exactNumber(hit.chance)}. ` +
    `A hit takes a gaussian of mean ${exactNumber(damage.mean)}, sd ${exactNumber(damage.sd)} hp, after armour. ` +
    `The strike takes ${exactQuantity(duration, 'time')}.`;
  return (
    <span className="strike-odds" title={exact}>
      {formatNumber(hit.chance * 100)}% to hit, {formatNumber(damage.mean)} ±{' '}
      {formatNumber(damage.sd)} damage, {formatQuantity(duration, 'time')}
    </span>
  );
}
