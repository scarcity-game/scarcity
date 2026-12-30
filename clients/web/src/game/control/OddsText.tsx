import type { Odds } from '../../api/odds.ts';
import { oddsExact } from '../../format/oddsWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';

/** "63% to hit, 4.2 ± 0.42 damage, 1.1 s"; the distributions in full on hover. */
export function OddsText({ odds }: { odds: Odds }) {
  const { hit, damage, duration } = odds;
  return (
    <span className="attack-odds" title={oddsExact(odds)}>
      {formatNumber(hit.chance * 100)}% to hit, {formatNumber(damage.mean)} ±{' '}
      {formatNumber(damage.sd)} damage, {formatQuantity(duration, 'time')}
    </span>
  );
}
