import type {
  ActionSheet,
  CreatureSheet as Sheet,
  Defence,
  Health,
  Level,
  Mitigation,
  Senses,
  Stat,
} from '../api/sheet.ts';
import { formatNumber } from '../format/units.ts';
import type { Resource } from '../resources/cache.ts';
import { BlowRows, FactRow } from './ActionBody.tsx';
import { AgainstSection } from './AgainstSection.tsx';
import { EntityPanel, FactList, StaleNote } from './EntityPanel.tsx';
import { entityFacts, plainNumber, quantityOf, type Surroundings } from './facts.ts';
import { percentOf, Row, Section, ShownText } from './sheetParts.tsx';
import { SheetLink, SheetOf } from './SheetLink.tsx';
import { actionWords, blowWords, statWords } from './sheetWords.ts';
import { useSheet } from './useSheet.ts';

/** The panel's rows that the sheet says in full. */
const IN_THE_SHEET = new Set(['hp', 'level', 'strength', 'dexterity', 'intelligence']);

function HealthRows({ health }: { health: Health }) {
  const { hp, maxHp, hpPerSecond, secondsUntilWhole } = health;
  return (
    <>
      <Row label={<SheetLink part="max-hp">hp</SheetLink>}>
        {formatNumber((hp / maxHp.value) * 100)}% (<ShownText shown={plainNumber(hp)} /> /{' '}
        <ShownText shown={plainNumber(maxHp.value)} />)
      </Row>
      <Row label={<SheetLink part="regeneration">regen</SheetLink>}>
        <ShownText shown={quantityOf(hpPerSecond.value, 'regeneration')} />
        {secondsUntilWhole !== null && (
          <>
            , whole in <ShownText shown={quantityOf(secondsUntilWhole, 'time')} />
          </>
        )}
      </Row>
    </>
  );
}

function LevelRow({ level: { level, left } }: { level: Level }) {
  return (
    <Row label="level">
      {level}
      {left && (
        <>
          ,{' '}
          <SheetLink part="left">
            <ShownText shown={plainNumber(left.value)} /> experience to the next
          </SheetLink>
        </>
      )}
    </Row>
  );
}

function StatRow({ stat }: { stat: Stat }) {
  const shown =
    stat.kind === 'load' ? quantityOf(stat.value, 'kilograms') : plainNumber(stat.value);
  return (
    <Row label={<SheetLink part={`stat:${stat.stat}`}>{statWords(stat)}</SheetLink>}>
      <ShownText shown={shown} />
    </Row>
  );
}

function StatSection({ title, stats }: { title: string; stats: readonly Stat[] }) {
  if (stats.length === 0) return null;
  return (
    <Section title={title}>
      {stats.map((stat) => (
        <StatRow key={stat.stat} stat={stat} />
      ))}
    </Section>
  );
}

/** The actions that strike a blow: one for each weapon in use. */
function OffenceSection({ actions }: { actions: readonly ActionSheet[] }) {
  return actions.map(({ action, description: { blow } }) => {
    if (!blow) return null;
    return (
      <Section key={action} title={blowWords(action, blow.weapon)}>
        <BlowRows {...{ action, blow }} />
        <FactRow action={action} fact="duration" />
        <FactRow action={action} fact="reach" />
      </Section>
    );
  });
}

function ArmourRow({ mitigation }: { mitigation: Mitigation }) {
  const { damageType, armour, blow, stopped } = mitigation;
  return (
    <Row label={<SheetLink part={`armour:${damageType}`}>armour against {damageType}</SheetLink>}>
      <ShownText shown={plainNumber(armour.value)} />, stops{' '}
      <ShownText shown={percentOf(stopped.value / blow)} />
    </Row>
  );
}

function DefenceSection({ defence }: { defence: Defence }) {
  return (
    <Section title="Defence">
      <Row label={<SheetLink part="evasion">evasion</SheetLink>}>
        <ShownText shown={plainNumber(defence.evasion.value)} />
      </Row>
      {defence.mitigation.map((each) => (
        <ArmourRow key={each.damageType} mitigation={each} />
      ))}
    </Section>
  );
}

function SensesSection({ senses: { hearing, vision } }: { senses: Senses }) {
  return (
    <Section title="Senses">
      <Row label={<SheetLink part="hearing">hearing</SheetLink>}>
        <ShownText shown={plainNumber(hearing.value)} />
      </Row>
      {vision && (
        <Row label={<SheetLink part="vision">sight</SheetLink>}>
          <ShownText shown={quantityOf(vision.value, 'length')} />
        </Row>
      )}
    </Section>
  );
}

function ActionsSection({ actions }: { actions: readonly ActionSheet[] }) {
  if (actions.length === 0) return null;
  return (
    <Section title="Actions">
      <ul className="sheet-actions">
        {actions.map(({ action }) => (
          <li key={action}>
            <SheetLink part={`action:${action}`}>{actionWords(action)}</SheetLink>
          </li>
        ))}
      </ul>
    </Section>
  );
}

function SheetSections({ sheet, own, entity }: { sheet: Sheet; own?: Resource; entity: Resource }) {
  const { health, level, stats, actions, defence, senses } = sheet;
  return (
    <>
      {own && own.id !== entity.id && <AgainstSection own={own} other={entity} />}
      <section className="sheet-section" aria-label="Health">
        {health && <HealthRows health={health} />}
        {level && <LevelRow level={level} />}
      </section>
      <StatSection title="Attributes" stats={stats.filter(({ kind }) => kind === 'attribute')} />
      <OffenceSection actions={actions} />
      <DefenceSection defence={defence} />
      <SensesSection senses={senses} />
      <StatSection title="Skills" stats={stats.filter(({ kind }) => kind === 'skill')} />
      <StatSection title="Load" stats={stats.filter(({ kind }) => kind === 'load')} />
      <ActionsSection actions={actions} />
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
 * What a creature's numbers are (`docs/actions.md` "Sheet"), a line for each; what one is made of and does is in a
 * window of its own (`PartWindow.tsx`). Every number is the server's. Until there is a sheet, and when there is none
 * to be had, the entity panel.
 */
export function CreatureSheet({ entity, own, stale, ...around }: CreatureSheetProps) {
  const sheet = useSheet(entity);
  if (sheet === null) return <EntityPanel resource={entity} stale={stale} {...around} />;
  const { main, more } = entityFacts(entity, around);
  return (
    <SheetOf.Provider value={{ id: entity.id, sheet }}>
      <div className="entity-panel" data-resource-id={entity.id}>
        <StaleNote stale={stale} />
        <FactList facts={main.filter((fact) => !IN_THE_SHEET.has(fact.label))} />
        <SheetSections {...{ sheet, own, entity }} />
        <details className="entity-details">
          <summary>More</summary>
          <FactList facts={more} />
        </details>
      </div>
    </SheetOf.Provider>
  );
}
