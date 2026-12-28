import type {
  CreatureSheet as Sheet,
  Defence,
  Health,
  Level,
  Mitigation,
  Senses,
  Stat,
} from '../api/sheet.ts';
import type { Resource } from '../resources/cache.ts';
import { ActionsSection, OffenceSection } from './ActionSheets.tsx';
import { AgainstSection } from './AgainstSection.tsx';
import { BreakdownRow, operationShown } from './BreakdownRow.tsx';
import { EntityHead, EntityPanel, FactList } from './EntityPanel.tsx';
import { entityFacts, plainNumber, quantityOf, type Fact, type Surroundings } from './facts.ts';
import { percentOf, Section } from './sheetParts.tsx';
import { capital, effectWords, statWords } from './sheetWords.ts';
import { useSheet } from './useSheet.ts';

/** The panel's rows that the sheet says in full. */
const IN_THE_SHEET = new Set(['hp', 'level', 'strength', 'dexterity', 'intelligence']);

function healthFacts({ hp, secondsUntilWhole, secondsUntilRecovered, heldBack }: Health): Fact[] {
  const facts: Fact[] = [{ label: 'Hp', ...plainNumber(hp) }];
  if (secondsUntilWhole === null) facts.push({ label: 'Whole', value: 'yes' });
  else facts.push({ label: 'Whole in', ...quantityOf(secondsUntilWhole, 'time') });
  if (secondsUntilRecovered !== null) {
    facts.push(
      { label: 'Held back by a blow', ...percentOf(heldBack) },
      { label: 'Back to 95% in', ...quantityOf(secondsUntilRecovered, 'time') },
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
      {level.left && (
        <BreakdownRow
          label="Experience to the next"
          shown={plainNumber(level.left.value)}
          breakdown={level.left}
        />
      )}
      {level.toNext ? (
        <BreakdownRow
          label="The whole level takes"
          shown={plainNumber(level.toNext.value)}
          breakdown={level.toNext}
        />
      ) : (
        <p>The highest level there is.</p>
      )}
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

function SensesSection({ senses }: { senses: Senses }) {
  const { hearing, vision } = senses;
  return (
    <Section title="Senses">
      <BreakdownRow label="Hearing" shown={plainNumber(hearing.value)} breakdown={hearing} />
      {vision && (
        <BreakdownRow label="Sees" shown={quantityOf(vision.value, 'length')} breakdown={vision} />
      )}
    </Section>
  );
}

function SheetSections({ sheet, own, entity }: { sheet: Sheet; own?: Resource; entity: Resource }) {
  return (
    <>
      {sheet.health && <HealthSection health={sheet.health} time={sheet.time} />}
      {sheet.level && <LevelSection level={sheet.level} />}
      {own && own.id !== entity.id && <AgainstSection own={own} other={entity} />}
      <OffenceSection actions={sheet.actions} />
      <DefenceSection defence={sheet.defence} />
      <SensesSection senses={sheet.senses} />
      <ActionsSection actions={sheet.actions} />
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
  /** The user's own entity, which another creature is weighed against. */
  own?: Resource;
  stale?: boolean;
}

/**
 * What a creature's numbers are and do (`docs/actions.md` "Sheet"), each open to what it is made of. Every number is
 * the server's. Until there is a sheet, and when there is none to be had, the entity panel.
 */
export function CreatureSheet({ entity, own, stale, ...around }: CreatureSheetProps) {
  const sheet = useSheet(entity);
  if (sheet === null) return <EntityPanel resource={entity} stale={stale} {...around} />;
  const { main, more } = entityFacts(entity, around);
  return (
    <div className="entity-panel" data-resource-id={entity.id}>
      <EntityHead resource={entity} stale={stale} />
      <FactList facts={main.filter((fact) => !IN_THE_SHEET.has(fact.label))} />
      <SheetSections {...{ sheet, own, entity }} />
      <details className="entity-details">
        <summary>More</summary>
        <FactList facts={more} />
      </details>
    </div>
  );
}
