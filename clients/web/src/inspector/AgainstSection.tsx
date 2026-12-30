import { strikeOddsPath, type Odds } from '../api/odds.ts';
import { textList } from '../game/control/itemRules.ts';
import { OddsText } from '../game/control/OddsText.tsx';
import { ThreatLine } from '../game/ThreatText.tsx';
import { useOdds } from '../game/control/useOdds.ts';
import type { Resource } from '../resources/cache.ts';
import { useShowWindow } from '../windows/ShowWindow.ts';
import { Row, Section } from './sheetParts.tsx';
import { LinkButton } from './SheetLink.tsx';

/** The odds of `striker` striking `target`; none if it can't strike it at all, for which the server has none. */
function useStrikeOdds(striker: Resource, target: Resource): Odds | null {
  const strikes = textList(striker, 'actions').includes('strike') && striker.level !== undefined;
  const path = strikes && target.damageable === true ? strikeOddsPath(striker.id, target.id) : null;
  return useOdds(path, `${striker.version} ${target.version}`);
}

interface OddsRowProps {
  label: string;
  odds: Odds | null;
  striker: Resource;
  target: Resource;
}

function OddsRow({ label, odds, striker, target }: OddsRowProps) {
  const show = useShowWindow();
  if (odds === null) return null;
  return (
    <Row
      label={
        <LinkButton onOpen={() => show({ kind: 'odds', id: striker.id, target: target.id })}>
          {label}
        </LinkButton>
      }
    >
      <OddsText odds={odds} />
    </Row>
  );
}

/** What the user's own creature and another would do to each other, by the server's odds. */
export function AgainstSection({ own, other }: { own: Resource; other: Resource }) {
  const mine = useStrikeOdds(own, other);
  const its = useStrikeOdds(other, own);
  if (mine === null && its === null) return null;
  return (
    <Section title="Against each other">
      <ThreatLine id={other.id} />
      <OddsRow label="your strike" odds={mine} striker={own} target={other} />
      <OddsRow label="its strike" odds={its} striker={other} target={own} />
    </Section>
  );
}
