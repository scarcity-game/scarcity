import type { ReactNode } from 'react';
import type { CreatureSheet, Source } from '../api/sheet.ts';
import { exactNumber, formatNumber, type Quantity } from '../format/units.ts';
import type { Shown } from './facts.ts';
import { percentOf, signed, signedPercent } from './sheetParts.tsx';
import { SheetLink } from './SheetLink.tsx';
import { curveIn, shownIn, sourceKey, statOf } from './sheetNumbers.ts';
import { sourceWords } from './sheetWords.ts';
import { StepList } from './StepList.tsx';

const GROUPS = ['base', 'attributes', 'skills', 'items', 'effects'] as const;
type Group = (typeof GROUPS)[number];

const GROUP_WORDS: Record<Group, string> = {
  base: '',
  attributes: 'from attributes',
  skills: 'from skills',
  items: 'from what it wears and wields',
  effects: 'from what works on it for a while',
};

const GROUP_OF: Record<string, Group> = {
  strength: 'attributes',
  dexterity: 'attributes',
  intelligence: 'attributes',
  attributes: 'attributes',
  skill: 'skills',
  item: 'items',
  enchantment: 'items',
  shields: 'items',
  encumbrance: 'items',
  'weapon-load': 'items',
  'timed-effect': 'effects',
};

/** A row of a sum: what it is, and what it comes to. */
export function SumRow({ shown, children }: { shown: Shown; children: ReactNode }) {
  return (
    <tr>
      <th scope="row">{children}</th>
      <td title={shown.title}>{shown.value}</td>
    </tr>
  );
}

interface SourcesProps {
  /** The part of the sheet they add up to. */
  part: string;
  sheet: CreatureSheet;
  sources: readonly Source[];
  quantity?: Quantity;
}

/** "3 × 60% of the body": what a piece of armour protects, and how much of the body it covers. */
function Coverage({ source: { steps = [] } }: { source: Source }) {
  const [protection, coverage] = steps;
  if (coverage?.label !== 'coverage' || !protection) return null;
  const covers = percentOf(coverage.value);
  return (
    <span className="sum-detail" title={`${exactNumber(protection.value)} × ${covers.title}`}>
      {formatNumber(protection.value)} × {covers.value} of the body
    </span>
  );
}

/** "+42.44%", which opens the curve it is on, if it is on one. */
function Share({ part, source }: { part: string; source: Source }) {
  if (source.share === undefined) return <Coverage source={source} />;
  const { value, title } = signedPercent(source.share);
  const text = <span title={title}>{value}</span>;
  if (!curveIn(source.steps)) return text;
  return (
    <SheetLink part={part} source={sourceKey(source)}>
      {text}
    </SheetLink>
  );
}

/** What a source is: a stat opens its window, and what has none of its own opens to its steps here. */
function SourceName({ sheet, source }: { sheet: CreatureSheet; source: Source }) {
  const words = sourceWords(source);
  const stat = statOf(sheet, sourceKey(source));
  if (stat?.kind === (source.label === 'skill' ? 'skill' : 'attribute'))
    return <SheetLink part={`stat:${stat.stat}`}>{words}</SheetLink>;
  if (source.steps === undefined || source.label === 'item') return words;
  return (
    <details>
      <summary>{words}</summary>
      <StepList steps={source.steps} />
    </details>
  );
}

function GroupRows({ group, ...props }: SourcesProps & { group: Group }) {
  const { part, sheet, sources, quantity } = props;
  // Two items may share a name.
  const placed = sources
    .map((source, place) => ({ source, key: `${place} ${sourceKey(source)}` }))
    .filter(({ source }) => (GROUP_OF[source.label] ?? 'base') === group);
  if (placed.length === 0) return null;
  return (
    <tbody className="sum-group">
      {group !== 'base' && (
        <tr>
          <th colSpan={2} scope="rowgroup">
            {GROUP_WORDS[group]}
          </th>
        </tr>
      )}
      {placed.map(({ source, key }) => {
        const shown = shownIn(source.adds, quantity);
        return (
          <SumRow key={key} shown={key.startsWith('0 ') ? shown : signed(source.adds, shown)}>
            <SourceName {...{ sheet, source }} /> <Share {...{ part, source }} />
          </SumRow>
        );
      })}
    </tbody>
  );
}

interface SumTableProps extends SourcesProps {
  title: string;
  total: number;
  /** Rows under the total: what comes of it. */
  children?: ReactNode;
}

/** What each thing adds to a number, and the number. */
export function SumTable({ title, total, children, ...sources }: SumTableProps) {
  const shown = shownIn(total, sources.quantity);
  return (
    <table className="sum">
      {GROUPS.map((group) => (
        <GroupRows key={group} group={group} {...sources} />
      ))}
      <tfoot>
        <tr className="sum-total">
          <th scope="row">{title}</th>
          <td title={shown.title}>{shown.value}</td>
        </tr>
        {children}
      </tfoot>
    </table>
  );
}
