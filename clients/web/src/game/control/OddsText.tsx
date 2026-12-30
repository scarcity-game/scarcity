import type { Odds } from '../../api/odds.ts';
import { oddsExact } from '../../format/oddsWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';

/** "63% to hit (25% crushing), 3.1% of hits crit, 5.1 damage a hit, 1.1 s"; the distributions in full on hover. */
export function OddsText({ odds }: { odds: Odds }) {
  const { hit, damage, duration } = odds;
  return (
    <span className="attack-odds" title={oddsExact(odds)}>
      {formatNumber(hit.chance * 100)}% to hit ({formatNumber(hit.crushing.chance * 100)}%
      crushing),{' '}
      {damage.procs.map(({ name, chance }) => `${formatNumber(chance * 100)}% of hits ${name}, `)}
      {formatNumber(damage.mean)} damage a hit, {formatQuantity(duration, 'time')}
    </span>
  );
}
