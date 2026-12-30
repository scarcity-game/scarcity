import { useContext } from 'react';
import type { ActionSheet, Blow, DamageShares } from '../api/sheet.ts';
import { plainNumber, quantityOf } from './facts.ts';
import { percentOf, Row, ShownText } from './sheetParts.tsx';
import { SheetLink, SheetOf } from './SheetLink.tsx';
import { numberOf, shownIn } from './sheetNumbers.ts';
import { actionEffectWords, actionFactWords, needWords, plain } from './sheetWords.ts';

/** "50% slashing, 50% piercing"; a type with no share is left out. */
function sharesText(shares: DamageShares): string {
  return Object.entries(shares)
    .filter(([, share]) => share > 0)
    .map(([type, share]) => `${percentOf(share).value} ${type}`)
    .join(', ');
}

/** What a blow of `action` does, before the other's evasion and armour. */
export function BlowRows({ action, blow }: { action: string; blow: Blow }) {
  const { accuracy, crushing, damageDraw, damageTypes, procs } = blow;
  return (
    <>
      <Row label={<SheetLink part={`damage:${action}`}>damage</SheetLink>}>
        <ShownText shown={quantityOf(damageDraw.mean.value, 'hp')} /> for a plain hit on average
      </Row>
      <Row label="of which">{sharesText(damageTypes)}</Row>
      <Row label={<SheetLink part={`accuracy:${action}`}>accuracy</SheetLink>}>
        <ShownText shown={plainNumber(accuracy.value)} />
      </Row>
      <Row label="crushing blow">
        <ShownText shown={percentOf(crushing)} /> against an evasion of 1
      </Row>
      {procs.map(({ name, chance, damage }) => (
        <Row key={name} label={plain(name)}>
          <ShownText shown={percentOf(chance)} /> of hits, for{' '}
          <ShownText shown={plainNumber(damage)} /> times the damage
        </Row>
      ))}
    </>
  );
}

/** One number of an action, by its key; nothing for an action without it. */
export function FactRow({ action, fact }: { action: string; fact: string }) {
  const of = useContext(SheetOf);
  const part = `fact:${action}:${fact}`;
  const number = of && numberOf(of.sheet, part);
  if (!number) return null;
  return (
    <Row label={<SheetLink part={part}>{actionFactWords(fact).toLowerCase()}</SheetLink>}>
      <ShownText shown={shownIn(number.breakdown.value, number.quantity)} />
    </Row>
  );
}

/** What an action does, needs and comes to, as it describes itself. */
export function ActionBody({ action, description }: ActionSheet) {
  const { needs, effects, blow, facts } = description;
  return (
    <>
      <p>{effects.map((effect) => actionEffectWords(effect)).join(' ')}</p>
      {needs.length > 0 && <p>Needs {needs.map((need) => needWords(need)).join(', ')}.</p>}
      {blow && <BlowRows {...{ action, blow }} />}
      {facts.map(({ fact }) => (
        <FactRow key={fact} {...{ action, fact }} />
      ))}
    </>
  );
}
