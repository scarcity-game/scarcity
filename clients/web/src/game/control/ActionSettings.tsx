import { draughtWords } from '../../format/effectWords.ts';
import { formatNumber, formatQuantity } from '../../format/units.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { STOP_DISTANCES, type StopAt } from './stopAt.ts';

/** The choice of how long to rest, in game seconds; the server takes at most the last. */
const REST_DURATIONS = [1, 5, 15, 60] as const;
export const DEFAULT_REST = 5;

const STOPS: readonly { value: StopAt; label: string }[] = [
  { value: 'strike', label: 'striking reach' },
  { value: 'throw', label: 'throwing range' },
  ...STOP_DISTANCES.map((metres) => ({ value: metres, label: formatQuantity(metres, 'length') })),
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

/** How far from a creature a walk up to it ends. The browser keeps the choice. */
function StopSetting() {
  const [stopAt, setStopAt] = usePreference(PREFS.stopAt);
  return (
    <label title="How far from a creature you go up to you stop, edge to edge">
      Stop at{' '}
      <select
        value={stopAt}
        onChange={(event) => {
          const picked = STOPS.find(({ value }) => String(value) === event.target.value);
          if (picked) setStopAt(picked.value);
        }}
      >
        {STOPS.map(({ value, label }) => (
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
      <StopSetting />
    </div>
  );
}
