import type { ActionSheet, Blow, Description, DamageShares, Unit } from '../api/sheet.ts';
import { exactNumber, formatNumber, type Quantity } from '../format/units.ts';
import { BreakdownRow } from './BreakdownRow.tsx';
import { FactList } from './EntityPanel.tsx';
import { plainNumber, quantityOf, type Fact, type Shown } from './facts.ts';
import { percentOf, Section } from './sheetParts.tsx';
import {
  actionEffectWords,
  actionFactWords,
  actionWords,
  blowWords,
  needWords,
} from './sheetWords.ts';

const QUANTITIES: Partial<Record<Unit, Quantity>> = {
  s: 'time',
  m: 'length',
  'm/s': 'speed',
  hp: 'hp',
};

function inUnit(value: number, unit: Unit): Shown {
  const quantity = QUANTITIES[unit];
  return quantity === undefined ? plainNumber(value) : quantityOf(value, quantity);
}

/** "50% slashing, 50% piercing"; a type with no share is left out. */
function sharesFact(shares: DamageShares): Fact {
  const parts = Object.entries(shares).filter(([, share]) => share > 0);
  return {
    label: 'Damage types',
    value: parts.map(([type, share]) => `${percentOf(share).value} ${type}`).join(', '),
    title: parts.map(([type, share]) => `${type} ${exactNumber(share)}`).join(', '),
  };
}

/** The damage draw in full, as the log gives it. */
function DrawText({ damageDraw }: Pick<Blow, 'damageDraw'>) {
  const { dist, mean, sd, min, max } = damageDraw;
  function text(show: (value: number) => string) {
    return `${dist}, mean ${show(mean.value)}, sd ${show(sd.value)}, truncated to [${show(min)}, ${show(max)})`;
  }
  return (
    <p className="sheet-draw">
      <span className="sheet-label">Damage of a hit before armour</span>
      <span title={text(exactNumber)}>{text(formatNumber)}</span>
    </p>
  );
}

function BlowRows({ blow }: { blow: Blow }) {
  const { accuracy, damageDraw, damageTypes } = blow;
  const { mean, sd } = damageDraw;
  return (
    <>
      <DrawText damageDraw={damageDraw} />
      <FactList facts={[sharesFact(damageTypes)]} />
      <BreakdownRow label="Mean damage" shown={quantityOf(mean.value, 'hp')} breakdown={mean} />
      <BreakdownRow label="Damage sd" shown={quantityOf(sd.value, 'hp')} breakdown={sd} />
      <BreakdownRow label="Accuracy" shown={plainNumber(accuracy.value)} breakdown={accuracy} />
    </>
  );
}

/** An action's numbers: its blow's, if it strikes one, then its own. */
function Numbers({ description }: { description: Description }) {
  const { blow, facts } = description;
  return (
    <>
      {blow && <BlowRows blow={blow} />}
      {facts.map(({ fact, unit, breakdown }) => (
        <BreakdownRow
          key={fact}
          label={actionFactWords(fact)}
          shown={inUnit(breakdown.value, unit)}
          breakdown={breakdown}
        />
      ))}
    </>
  );
}

function ActionItem({ action, description }: ActionSheet) {
  const { needs, effects } = description;
  return (
    <details className="sheet-action" data-action={action}>
      <summary>{actionWords(action)}</summary>
      <div className="sheet-steps">
        <p className="sheet-note">{effects.map((effect) => actionEffectWords(effect)).join(' ')}</p>
        {needs.length > 0 && (
          <p className="sheet-note">Needs {needs.map((need) => needWords(need)).join(', ')}.</p>
        )}
        <Numbers description={description} />
      </div>
    </details>
  );
}

/** Everything the creature can do, each opening to what it is and does as the action describes itself. */
export function ActionsSection({ actions }: { actions: readonly ActionSheet[] }) {
  if (actions.length === 0) return null;
  return (
    <Section title="Actions">
      {actions.map((each) => (
        <ActionItem key={each.action} {...each} />
      ))}
    </Section>
  );
}

/** The actions that strike a blow, open: one for each weapon in use. */
export function OffenceSection({ actions }: { actions: readonly ActionSheet[] }) {
  const blows = actions.filter((each) => each.description.blow !== undefined);
  if (blows.length === 0) return null;
  return (
    <Section title="Offence">
      {blows.map(({ action, description }) => {
        const words = blowWords(action, description.blow?.weapon);
        return (
          <div key={action} role="group" aria-label={words} className="sheet-group">
            <h5>{words}</h5>
            <Numbers description={description} />
          </div>
        );
      })}
    </Section>
  );
}
