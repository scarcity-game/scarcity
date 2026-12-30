import { PICK_UP_KINDS, type PickUpKind } from '../../api/way.ts';
import { draughtWords } from '../../format/effectWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import type { ConfiguredCommand } from '../../keys/commands.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { STOP_DISTANCES, type CreatureClick } from './creatureClick.ts';

/** The choice of how long to rest, in game seconds; the server takes at most the last. */
const REST_DURATIONS = [1, 5, 15, 60] as const;
export const DEFAULT_REST = 5;

export interface ItemChoice {
  items: readonly Resource[];
  item: Resource | undefined;
  pick: (id: string) => void;
}

/** What the user chose for the actions that take a choice. */
export interface Means {
  missiles: ItemChoice;
  draughts: ItemChoice;
  rest: { duration: number; onChange: (duration: number) => void };
}

interface PickOneProps<T> {
  /** What is chosen, to a screen reader and above the list. */
  legend: string;
  options: readonly { value: T; label: string; note?: string }[];
  chosen: T | undefined;
  onPick: (value: T) => void;
}

function PickOne<T extends string | number>({ legend, options, chosen, onPick }: PickOneProps<T>) {
  return (
    <fieldset className="setting">
      <legend>{legend}</legend>
      {options.map(({ value, label, note }) => (
        <label key={value}>
          <input
            type="radio"
            name={legend}
            checked={value === chosen}
            onChange={() => onPick(value)}
          />
          <span>
            {label}
            {note && <small>{note}</small>}
          </span>
        </label>
      ))}
    </fieldset>
  );
}

/** "pebble (12)"; "dagger, equipped". */
function itemLabel(item: Resource): string {
  const count = typeof item.count === 'number' ? ` (${formatNumber(item.count)})` : '';
  return `${resourceName(item)}${count}${item.equipped === true ? ', equipped' : ''}`;
}

function PickItem({ legend, choice }: { legend: string; choice: ItemChoice }) {
  const { items, item, pick } = choice;
  if (items.length === 0) return <p>You carry nothing for it.</p>;
  const options = items.map((each) => ({
    ...{ value: each.id, label: itemLabel(each), note: draughtWords(each)?.value },
  }));
  return <PickOne {...{ legend, options }} chosen={item?.id} onPick={pick} />;
}

const CLICKS: readonly { value: CreatureClick; label: string }[] = [
  { value: 'strike', label: 'Near enough to strike; a right click strikes too' },
  { value: 'throw', label: 'Near enough to throw; a right click throws too' },
  ...STOP_DISTANCES.map((metres) => ({
    value: metres,
    label: formatQuantity(metres, 'length'),
  })),
];

/** How near it goes to a creature, by the button and by a right click. The browser keeps the choice. */
function GoSettings() {
  const [click, setClick] = usePreference(PREFS.creatureClick);
  return (
    <PickOne legend="How near to a creature" options={CLICKS} chosen={click} onPick={setClick} />
  );
}

const KINDS: Readonly<Record<PickUpKind, string>> = {
  throwable: 'What is made to be thrown',
  potion: 'Potions',
  jewellery: 'Jewellery',
  weapon: 'Other weapons',
  armour: 'Armour and shields',
  other: 'Everything else',
};

/** What Collect goes for, and any walk picks up in passing. The browser keeps the choice. */
function CollectSettings() {
  const [chosen, set] = usePreference(PREFS.pickUp);
  function turn(kind: PickUpKind, on: boolean) {
    set(PICK_UP_KINDS.filter((each) => (each === kind ? on : chosen.includes(each))));
  }
  return (
    <fieldset className="setting">
      <legend>What to pick up</legend>
      {PICK_UP_KINDS.map((kind) => (
        <label key={kind}>
          <input
            type="checkbox"
            checked={chosen.includes(kind)}
            onChange={(event) => turn(kind, event.target.checked)}
          />
          {KINDS[kind]}
        </label>
      ))}
      <p>
        Every walk stops for these on its way, a second each, while no creature is in sight. What
        you dropped yourself stays there.
      </p>
    </fieldset>
  );
}

function RestSettings({ duration, onChange }: Means['rest']) {
  const options = REST_DURATIONS.map((seconds) => ({
    value: seconds as number,
    label: formatQuantity(seconds, 'time'),
  }));
  return <PickOne legend="At most" options={options} chosen={duration} onPick={onChange} />;
}

/** With what, how long, how near: what a button goes by, in a window opened from it. */
export function SettingsWindow({ of, means }: { of: ConfiguredCommand; means: Means }) {
  switch (of) {
    case 'throw':
      return <PickItem legend="What to throw" choice={means.missiles} />;
    case 'drink':
      return <PickItem legend="What to drink" choice={means.draughts} />;
    case 'rest':
      return <RestSettings {...means.rest} />;
    case 'go':
      return <GoSettings />;
    case 'collect':
      return <CollectSettings />;
  }
}
