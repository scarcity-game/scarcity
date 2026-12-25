import { strikeOddsPath, type Odds } from '../api/odds.ts';
import { textList } from '../game/control/itemRules.ts';
import { OddsText } from '../game/control/OddsText.tsx';
import { useOdds } from '../game/control/useOdds.ts';
import type { Resource } from '../resources/cache.ts';
import { Section } from './sheetParts.tsx';

/** The odds of `striker` striking `target`; none if it can't strike it at all, for which the server has none. */
function useStrikeOdds(striker: Resource, target: Resource): Odds | null {
  const strikes = textList(striker, 'actions').includes('strike') && striker.level !== undefined;
  const path = strikes && target.damageable === true ? strikeOddsPath(striker.id, target.id) : null;
  return useOdds(path, `${striker.version} ${target.version}`);
}

function OddsRow({ label, odds }: { label: string; odds: Odds | null }) {
  if (odds === null) return null;
  return (
    <p className="sheet-draw">
      <span className="sheet-label">{label}</span> <OddsText odds={odds} />
    </p>
  );
}

/** What the user's own creature and another would do to each other, by the server's odds. */
export function AgainstSection({ own, other }: { own: Resource; other: Resource }) {
  const mine = useStrikeOdds(own, other);
  const its = useStrikeOdds(other, own);
  if (mine === null && its === null) return null;
  return (
    <Section title="Against each other">
      <OddsRow label="Your strike" odds={mine} />
      <OddsRow label="Its strike" odds={its} />
      <p className="sheet-note">After armour, whether or not it is in reach.</p>
    </Section>
  );
}
