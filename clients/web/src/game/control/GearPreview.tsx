import { useEffect, useRef } from 'react';
import type { CreatureSheet, GearChange } from '../../api/sheet.ts';
import { enchantmentWords } from '../../format/effectWords.ts';
import { quantityOf } from '../../inspector/facts.ts';
import { ShownText } from '../../inspector/sheetParts.tsx';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { differences, type Difference } from './sheetDiff.ts';
import { useGearPreview, type GearPreview as Preview } from './useGearPreview.ts';

const WORDS = { equip: 'Equip', unequip: 'Unequip' } as const;

const MARKS = { better: '▲ better', worse: '▼ worse', changed: '' } as const;

function Row({ label, now, then, verdict }: Difference) {
  return (
    <li className="gear-difference" data-verdict={verdict}>
      <span className="gear-label">{label}</span>
      <span className="gear-values">
        <ShownText shown={now} /> → <ShownText shown={then} />
      </span>
      <span className="gear-verdict">{MARKS[verdict]}</span>
    </li>
  );
}

function Differences({ now, then }: { now: CreatureSheet; then: CreatureSheet }) {
  const rows = differences(now, then);
  if (rows.length === 0) return <p>None of your numbers would change.</p>;
  return (
    <ul className="gear-differences" aria-label="What would change">
      {rows.map((row) => (
        <Row key={row.label} {...row} />
      ))}
    </ul>
  );
}

/** How long the action takes, as the sheet of now says. */
function Duration({ sheet, type }: { sheet: CreatureSheet; type: GearChange['type'] }) {
  const action = sheet.actions.find((each) => each.action === type);
  const seconds = action?.description.facts.find((each) => each.fact === 'duration');
  if (!seconds) return null;
  return (
    <p>
      Takes <ShownText shown={quantityOf(seconds.breakdown.value, 'time')} />.
    </p>
  );
}

function Read({
  preview,
  type,
  view,
}: {
  preview: NonNullable<Preview>;
  type: GearChange['type'];
  view: ReadonlyMap<string, Resource>;
}) {
  const names = preview.then.unequipped.map((id) => {
    const item = view.get(id);
    return item ? resourceName(item) : 'something';
  });
  return (
    <>
      <p>{names.length > 0 ? `Takes off: ${names.join(', ')}` : 'Takes nothing off.'}</p>
      <Differences now={preview.now} then={preview.then} />
      <Duration sheet={preview.now} type={type} />
    </>
  );
}

/** What the item's enchantment does while worn: not all of it is a number of the sheet. */
function Enchanted({ item }: { item: Resource }) {
  const words = enchantmentWords(item);
  if (!words) return null;
  return (
    <p className="item-draught" title={words.title}>
      While worn: {words.value}
    </p>
  );
}

interface Props {
  entity: Resource;
  item: Resource;
  type: GearChange['type'];
  view: ReadonlyMap<string, Resource>;
  ready: boolean;
  run: (type: GearChange['type'], item: string) => void;
}

/** What equipping or taking off `item` would change, and the button that does it. */
export function GearPreview({ entity, item, type, view, ready, run }: Props) {
  const preview = useGearPreview(entity, { type, item: item.id });
  const box = useRef<HTMLDivElement>(null);
  useEffect(() => {
    box.current?.scrollIntoView?.({ block: 'nearest' });
  }, [preview]);
  const name = resourceName(item);
  return (
    <div className="gear-preview" role="group" aria-label={`${WORDS[type]} ${name}`} ref={box}>
      {preview === undefined && <p className="items-empty">Working out what changes…</p>}
      {preview === null && <p className="items-empty">What would change can’t be said now.</p>}
      {preview && <Read {...{ preview, type, view }} />}
      <Enchanted item={item} />
      <button
        type="button"
        disabled={!ready}
        aria-label={`${WORDS[type]} ${name}`}
        onClick={() => run(type, item.id)}
      >
        {WORDS[type]}
      </button>
    </div>
  );
}
