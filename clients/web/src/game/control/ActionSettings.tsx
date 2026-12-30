import { draughtWords } from '../../format/effectWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { STOP_DISTANCES, type CreatureClick } from './creatureClick.ts';

/** The choice of how long to rest, in game seconds; the server takes at most the last. */
const REST_DURATIONS = [1, 5, 15, 60] as const;
export const DEFAULT_REST = 5;

const CLICKS: readonly { value: CreatureClick; label: string }[] = [
  { value: 'strike', label: 'strike' },
  { value: 'throw', label: 'throw' },
  ...STOP_DISTANCES.map((metres) => ({
    value: metres,
    label: `go to ${formatQuantity(metres, 'length')}`,
  })),
];

/** "pebble (12)"; "dagger, equipped". */
function itemLabel(item: Resource): string {
  const count = typeof item.count === 'number' ? ` (${formatNumber(item.count)})` : '';
  return `${resourceName(item)}${count}${item.equipped === true ? ', equipped' : ''}`;
}

export interface ItemChoice {
  items: readonly Resource[];
  item: Resource | undefined;
  pick: (id: string) => void;
}

/** One of the things carried; it keeps its place with nothing to choose from. */
function ItemSetting({ label, choice }: { label: string; choice: ItemChoice }) {
  const { items, item, pick } = choice;
  return (
    <label>
      {label}{' '}
      <select
        value={item?.id ?? ''}
        disabled={items.length === 0}
        title={item && draughtWords(item)?.value}
        onChange={(event) => pick(event.target.value)}
      >
        {items.length === 0 && <option value="">nothing</option>}
        {items.map((each) => (
          <option key={each.id} value={each.id}>
            {itemLabel(each)}
          </option>
        ))}
      </select>
    </label>
  );
}

function RestSetting(props: { duration: number; onChange: (duration: number) => void }) {
  return (
    <label>
      Rest for{' '}
      <select
        value={props.duration}
        onChange={(event) => props.onChange(Number(event.target.value))}
      >
        {REST_DURATIONS.map((seconds) => (
          <option key={seconds} value={seconds}>
            {formatQuantity(seconds, 'time')}
          </option>
        ))}
      </select>
    </label>
  );
}

/** What a right click on a creature does. The browser keeps the choice. */
function ClickSetting() {
  const [click, setClick] = usePreference(PREFS.creatureClick);
  return (
    <label title="What a right click on a creature does. One that is too far is gone up to first.">
      Right click{' '}
      <select
        value={click}
        onChange={(event) => {
          const picked = CLICKS.find(({ value }) => String(value) === event.target.value);
          if (picked) setClick(picked.value);
        }}
      >
        {CLICKS.map(({ value, label }) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
    </label>
  );
}

interface ActionSettingsProps {
  /** Null for an entity that can't. */
  missiles: ItemChoice | null;
  draughts: ItemChoice | null;
  rest: { duration: number; onChange: (duration: number) => void } | null;
}

/** With what, how long and how far: what the buttons go by. */
export function ActionSettings({ missiles, draughts, rest }: ActionSettingsProps) {
  return (
    <div className="action-settings" role="group" aria-label="Action settings">
      {missiles && <ItemSetting label="Throw" choice={missiles} />}
      {draughts && <ItemSetting label="Drink" choice={draughts} />}
      {rest && <RestSetting {...rest} />}
      <ClickSetting />
    </div>
  );
}
