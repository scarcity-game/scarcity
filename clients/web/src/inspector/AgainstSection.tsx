import type { StrikeOdds } from '../api/odds.ts';
import { textList } from '../game/control/itemRules.ts';
import { OddsText } from '../game/control/OddsText.tsx';
import { useStrikeOdds } from '../game/control/useStrikeOdds.ts';
import type { Resource } from '../resources/cache.ts';
import { Section } from './sheetParts.tsx';

/** `target`, if `striker` could strike it at all: the server has no odds otherwise. */
function strikable(striker: Resource, target: Resource): Resource | undefined {
  const strikes = textList(striker, 'actions').includes('strike') && striker.level !== undefined;
  return strikes && target.damageable === true ? target : undefined;
}

function OddsRow({ label, odds }: { label: string; odds: StrikeOdds | null }) {
  if (odds === null) return null;
  return (
    <p className="sheet-draw">
      <span className="sheet-label">{label}</span> <OddsText odds={odds} />
    </p>
  );
}

/** What the user's own creature and another would do to each other, by the server's odds. */
export function AgainstSection({ own, other }: { own: Resource; other: Resource }) {
  const mine = useStrikeOdds(own, strikable(own, other), true);
  const its = useStrikeOdds(other, strikable(other, own), true);
  if (mine === null && its === null) return null;
  return (
    <Section title="Against each other">
      <OddsRow label="Your strike" odds={mine} />
      <OddsRow label="Its strike" odds={its} />
      <p className="sheet-note">After armour, whether or not it is in reach.</p>
    </Section>
  );
}
