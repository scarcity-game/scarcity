import type { ReactNode } from 'react';
import type {
  Attack,
  CreatureSheet as Sheet,
  DamageShares,
  Defence,
  Health,
  Level,
  Mitigation,
  Stat,
} from '../api/sheet.ts';
import { exactNumber, formatNumber } from '../format/units.ts';
import type { Resource } from '../resources/cache.ts';
import { BreakdownRow, operationShown } from './BreakdownRow.tsx';
import { EntityHead, EntityPanel, FactList } from './EntityPanel.tsx';
import { entityFacts, plainNumber, quantityOf, type Fact, type Surroundings } from './facts.ts';
import { attackWords, capital, effectWords, statWords } from './sheetWords.ts';
import { useSheet } from './useSheet.ts';

/** The panel's rows that the sheet says in full. */
const IN_THE_SHEET = new Set(['hp', 'level', 'strength', 'dexterity', 'intelligence']);

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="sheet-section" aria-label={title}>
      <h4>{title}</h4>
      {children}
    </section>
  );
}

function percentOf(share: number) {
  return { value: `${formatNumber(share * 100)}%`, title: exactNumber(share) };
}

function healthFacts({ hp, secondsUntilWhole, secondsUntilRecovered, heldBack }: Health): Fact[] {
  const facts: Fact[] = [{ label: 'Hp', ...plainNumber(hp) }];
  if (secondsUntilWhole === null) facts.push({ label: 'Whole', value: 'yes' });
  else facts.push({ label: 'Whole in', ...quantityOf(secondsUntilWhole, 'time') });
  if (secondsUntilRecovered !== null) {
    facts.push(
      { label: 'Regeneration a blow holds back', ...percentOf(heldBack) },
      { label: 'Back to 95% of it in', ...quantityOf(secondsUntilRecovered, 'time') },
    );
  }
  return facts;
}

function HealthSection({ health, time }: { health: Health; time: number }) {
  const { maxHp, hpPerSecond, fullHpPerSecond } = health;
  const asOf = quantityOf(time, 'time');
  return (
    <Section title="Health">
      <FactList facts={healthFacts(health)} />
      <BreakdownRow label="Max hp" shown={plainNumber(maxHp.value)} breakdown={maxHp} />
      <BreakdownRow
        label="Regained now"
        shown={quantityOf(hpPerSecond.value, 'regeneration')}
        breakdown={hpPerSecond}
      />
      <BreakdownRow
        label="Regained at the full rate"
        shown={quantityOf(fullHpPerSecond.value, 'regeneration')}
        breakdown={fullHpPerSecond}
      />
      <p className="sheet-note">
        Times are game time, from <span title={asOf.title}>{asOf.value}</span>, if nothing strikes
        again.
      </p>
    </Section>
  );
}

function LevelSection({ level }: { level: Level }) {
  return (
    <Section title={`Level ${level.level}`}>
      <BreakdownRow
        label="Experience to the next"
        shown={plainNumber(level.left.value)}
        breakdown={level.left}
      />
      <BreakdownRow
        label="The whole level takes"
        shown={plainNumber(level.toNext.value)}
        breakdown={level.toNext}
      />
    </Section>
  );
}

function StatBlock({ stat }: { stat: Stat }) {
  const words = statWords(stat);
  const shown =
    stat.kind === 'load' ? quantityOf(stat.value, 'kilograms') : plainNumber(stat.value);
  return (
    <div role="group" aria-label={words} className="sheet-group">
      <h5>
        {words} <span title={shown.title}>{shown.value}</span>
      </h5>
      {stat.effects.length === 0 && (
        <p className="sheet-note">Does nothing yet: no rule reads it.</p>
      )}
      {stat.effects.map((effect) => (
        <BreakdownRow
          key={effect.effect}
          label={effectWords(effect, stat)}
          shown={operationShown(effect.operation, effect.breakdown.value)}
          breakdown={effect.breakdown}
        />
      ))}
    </div>
  );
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
function DrawText({ damageDraw }: Pick<Attack, 'damageDraw'>) {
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

function DamageRows({ damageDraw }: Pick<Attack, 'damageDraw'>) {
  return (
    <>
      <BreakdownRow
        label="Mean damage"
        shown={quantityOf(damageDraw.mean.value, 'hp')}
        breakdown={damageDraw.mean}
      />
      <BreakdownRow
        label="Damage sd"
        shown={quantityOf(damageDraw.sd.value, 'hp')}
        breakdown={damageDraw.sd}
      />
    </>
  );
}

function AttackBlock({ attack }: { attack: Attack }) {
  const { accuracy, damageDraw, duration, damageTypes, reach } = attack;
  const words = attackWords(attack);
  return (
    <div role="group" aria-label={words} className="sheet-group">
      <h5>{words}</h5>
      <DrawText damageDraw={damageDraw} />
      <FactList
        facts={[sharesFact(damageTypes), { label: 'Reach', ...quantityOf(reach, 'length') }]}
      />
      <DamageRows damageDraw={damageDraw} />
      <BreakdownRow label="Accuracy" shown={plainNumber(accuracy.value)} breakdown={accuracy} />
      <BreakdownRow
        label="Time it takes"
        shown={quantityOf(duration.value, 'time')}
        breakdown={duration}
      />
    </div>
  );
}

function pieceFacts({ pieces }: Defence): Fact[] {
  return pieces.map(({ name, coverage }) => {
    const covers = percentOf(coverage);
    return {
      label: capital(name),
      value: `covers ${covers.value}`,
      title: covers.title,
    };
  });
}

function MitigationRows({ mitigation }: { mitigation: Mitigation }) {
  const { damageType, armour, blow, stopped } = mitigation;
  const type = capital(damageType);
  return (
    <>
      <BreakdownRow label={`${type} armour`} shown={plainNumber(armour.value)} breakdown={armour} />
      <BreakdownRow
        label={`Stopped of ${quantityOf(blow, 'hp').value} ${damageType}`}
        shown={quantityOf(stopped.value, 'hp')}
        breakdown={stopped}
      />
    </>
  );
}

function DefenceSection({ defence }: { defence: Defence }) {
  const { evasion, shield, mitigation } = defence;
  return (
    <Section title="Defence">
      <p className="sheet-note">
        A blow’s accuracy is weighed against evasion. Armour lessens a hit.
      </p>
      <BreakdownRow label="Evasion" shown={plainNumber(evasion.value)} breakdown={evasion} />
      {shield && (
        <BreakdownRow
          label="Shield’s part in it"
          shown={operationShown('multiply', shield.value)}
          breakdown={shield}
        />
      )}
      <FactList facts={pieceFacts(defence)} />
      {mitigation.map((each) => (
        <MitigationRows key={each.damageType} mitigation={each} />
      ))}
    </Section>
  );
}

function OffenceSection({ offence }: { offence: Attack[] }) {
  if (offence.length === 0) return null;
  return (
    <Section title="Offence">
      {offence.map((attack) => (
        <AttackBlock key={attack.action} attack={attack} />
      ))}
    </Section>
  );
}

function SheetSections({ sheet }: { sheet: Sheet }) {
  return (
    <>
      {sheet.health && <HealthSection health={sheet.health} time={sheet.time} />}
      {sheet.level && <LevelSection level={sheet.level} />}
      <OffenceSection offence={sheet.offence} />
      <DefenceSection defence={sheet.defence} />
      <Section title="What the stats do">
        {sheet.stats.map((stat) => (
          <StatBlock key={`${stat.kind} ${stat.stat}`} stat={stat} />
        ))}
      </Section>
    </>
  );
}

interface CreatureSheetProps extends Surroundings {
  entity: Resource;
  stale?: boolean;
}

/**
 * What a creature's numbers are and do (`docs/actions.md` "Sheet"), each open to what it is made of. Every number is
 * the server's. Until there is a sheet, and when there is none to be had, the entity panel.
 */
export function CreatureSheet({ entity, stale, ...around }: CreatureSheetProps) {
  const sheet = useSheet(entity);
  if (sheet === null) return <EntityPanel resource={entity} stale={stale} {...around} />;
  const { main, more } = entityFacts(entity, around);
  return (
    <div className="entity-panel" data-resource-id={entity.id}>
      <EntityHead resource={entity} stale={stale} />
      <FactList facts={main.filter((fact) => !IN_THE_SHEET.has(fact.label))} />
      <SheetSections sheet={sheet} />
      <details className="entity-details">
        <summary>More</summary>
        <FactList facts={more} />
      </details>
    </div>
  );
}
