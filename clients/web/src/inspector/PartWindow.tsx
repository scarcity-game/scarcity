import type { ReactNode } from 'react';
import type { CreatureSheet, Mitigation, Stat, StatEffect } from '../api/sheet.ts';
import { formatNumber } from '../format/units.ts';
import type { Resource } from '../resources/cache.ts';
import { ActionBody } from './ActionBody.tsx';
import { CurveChart } from './Chart.tsx';
import { DamageChart, SpreadRows } from './DamageChart.tsx';
import { quantityOf } from './facts.ts';
import { percentOf, ShownText, signedPercent } from './sheetParts.tsx';
import { SheetLink, SheetOf } from './SheetLink.tsx';
import {
  actionOf,
  armourScale,
  curveOf,
  curveOfEffect,
  numberOf,
  partOfEffect,
  shareOfEffect,
  sourcesOfStat,
  statOf,
  type Curve,
} from './sheetNumbers.ts';
import { actionWords, effectWords, plain, statWords } from './sheetWords.ts';
import { StepList } from './StepList.tsx';
import { SumRow, SumTable } from './SumTable.tsx';
import { useSheet } from './useSheet.ts';

const DIMINISHING = 'https://en.wikipedia.org/wiki/Diminishing_returns';

interface BodyProps {
  sheet: CreatureSheet;
  part: string;
  source?: string;
}

function Formula({ children }: { children: ReactNode }) {
  return (
    <p className="sheet-formula">
      <span>{children}</span>
      <a href={DIMINISHING} target="_blank" rel="noreferrer">
        Wikipedia ↗
      </a>
    </p>
  );
}

function CurveBody({ curve: { of, input, scale } }: { curve: Curve }) {
  const name = plain(of);
  return (
    <>
      <CurveChart
        name={name}
        curve={(x) => Math.log1p(x / scale)}
        at={input}
        scale={4 * scale}
        slope={1 / scale}
      />
      <Formula>
        ln(1 + {name} / {formatNumber(scale)})
      </Formula>
    </>
  );
}

/** How much of a blow the armour stops, and how much more would. */
function MitigationChart({ mitigation: { armour, stopped } }: { mitigation: Mitigation }) {
  const scale = armourScale(stopped.steps);
  if (scale === undefined) return null;
  return (
    <>
      <CurveChart
        name="armour"
        curve={(x) => 1 - 1 / (1 + Math.log1p(x / scale))}
        at={armour.value}
        scale={5 * scale}
      />
      <Formula>1 − 1 / (1 + ln(1 + armour / {formatNumber(scale)}))</Formula>
    </>
  );
}

function ArmourExtra({ sheet, type }: { sheet: CreatureSheet; type?: string }) {
  const mitigation = sheet.defence.mitigation.find(({ damageType }) => damageType === type);
  return mitigation ? <MitigationChart mitigation={mitigation} /> : null;
}

/** The damage of a blow as it is drawn. */
function DamageExtra({ sheet, action = '' }: { sheet: CreatureSheet; action?: string }) {
  const draw = actionOf(sheet, action)?.description.blow?.damageDraw;
  if (!draw) return null;
  const curve = { ...draw, mean: draw.mean.value };
  return (
    <>
      <DamageChart
        label="The damage draw"
        mean={curve.mean}
        curves={[{ name: 'likeliest', curve, share: 1 }]}
      />
      <table className="sum">
        <tbody>
          <SpreadRows curve={curve} />
        </tbody>
      </table>
      <p className="sheet-note">
        Before armour. Strength shortens the spread below the likeliest, and dexterity lengthens the
        spread above it, each by the weapon’s share of it.
      </p>
    </>
  );
}

/** What comes of a number, under its sum. */
function Extra({ sheet, part }: BodyProps) {
  const [kind, of] = part.split(':');
  if (kind === 'armour') return <ArmourExtra {...{ sheet, type: of }} />;
  return kind === 'damage' ? <DamageExtra {...{ sheet, action: of }} /> : null;
}

/** Rows under the total. */
function Outcome({ sheet, part }: BodyProps) {
  const { health, defence } = sheet;
  if (part === 'regeneration' && health && health.hpPerSecond.value > 0)
    return (
      <>
        <SumRow shown={quantityOf(1 / health.hpPerSecond.value, 'time')}>1 hp every</SumRow>
        <SumRow shown={quantityOf(health.maxHp.value / health.hpPerSecond.value, 'time')}>
          from nothing to full in
        </SumRow>
      </>
    );
  const against = defence.mitigation.find(({ damageType }) => part === `armour:${damageType}`);
  if (!against) return null;
  return <SumRow shown={percentOf(against.stopped.value / against.blow)}>of a blow stopped</SumRow>;
}

function NumberBody({ sheet, part }: BodyProps) {
  const number = numberOf(sheet, part);
  if (!number) return <Nothing />;
  const { title, breakdown, quantity, stepwise } = number;
  if (stepwise) return <StepList steps={breakdown.steps} />;
  return (
    <>
      <SumTable {...{ title, part, sheet, quantity }} {...breakdown} total={breakdown.value}>
        <Outcome {...{ sheet, part }} />
      </SumTable>
      <Extra {...{ sheet, part }} />
    </>
  );
}

function EffectRow({
  sheet,
  stat,
  effect,
}: {
  sheet: CreatureSheet;
  stat: Stat;
  effect: StatEffect;
}) {
  const part = partOfEffect(sheet, stat, effect);
  const words = effectWords(effect, stat);
  const share = <ShownText shown={signedPercent(shareOfEffect(effect))} />;
  return (
    <tr>
      <th scope="row">{part ? <SheetLink part={part}>{words}</SheetLink> : words}</th>
      <td>
        {curveOfEffect(effect) ? (
          <SheetLink part={`stat:${stat.stat}`} source={effect.effect}>
            {share}
          </SheetLink>
        ) : (
          share
        )}
      </td>
    </tr>
  );
}

function StatBody({ sheet, part }: BodyProps) {
  const stat = statOf(sheet, part.slice('stat:'.length));
  if (!stat) return <Nothing />;
  const quantity = stat.kind === 'load' ? 'kilograms' : undefined;
  return (
    <>
      <SumTable
        {...{ part, sheet, quantity }}
        title={statWords(stat)}
        sources={sourcesOfStat(stat)}
        total={stat.value}
      />
      <table className="sum">
        <caption>what it does</caption>
        <tbody>
          {stat.effects.map((effect) => (
            <EffectRow key={effect.effect} {...{ sheet, stat, effect }} />
          ))}
        </tbody>
      </table>
    </>
  );
}

/** What was there when the window was opened, and isn't now: an item taken off, a potion worn out. */
function Nothing() {
  return <p>It has none now.</p>;
}

function PartBody(props: BodyProps) {
  const { sheet, part, source } = props;
  if (source !== undefined) {
    const curve = curveOf(sheet, part, source);
    return curve ? <CurveBody curve={curve} /> : <Nothing />;
  }
  if (part.startsWith('stat:')) return <StatBody {...props} />;
  if (!part.startsWith('action:')) return <NumberBody {...props} />;
  const action = actionOf(sheet, part.slice('action:'.length));
  return action ? <ActionBody {...action} /> : <Nothing />;
}

/** Titles of the parts of a kind that aren't of an action. */
const TITLES: Record<string, (of: string) => string> = {
  stat: (stat) => stat,
  armour: (type) => `armour against ${type}`,
  action: (action) => actionWords(action).toLowerCase(),
};

/** Those not called by their key. */
const NAMES: Record<string, string> = {
  left: 'experience to the next level',
  vision: 'sight',
};

/** What a part is called, as far as its name says it: "dexterity", "accuracy, strike". */
export function partTitle(part: string, source?: string): string {
  if (source !== undefined) return 'diminishing returns';
  const [kind = '', of, fact] = part.split(':');
  if (of === undefined) return NAMES[kind] ?? plain(kind);
  return TITLES[kind]?.(of) ?? `${plain(fact ?? kind)}, ${actionWords(of).toLowerCase()}`;
}

/** One part of the sheet of `entity`, which is in sight. */
export function PartWindow({
  entity,
  ...props
}: {
  entity: Resource;
  part: string;
  source?: string;
}) {
  const sheet = useSheet(entity);
  if (sheet === null) return <p>Nothing is known of it.</p>;
  return (
    <SheetOf.Provider value={{ id: entity.id, sheet }}>
      <PartBody sheet={sheet} {...props} />
    </SheetOf.Provider>
  );
}
