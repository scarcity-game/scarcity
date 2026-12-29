import { formatQuantity } from '../../format/units.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import { STOP_DISTANCES, type StopAt } from './stopAt.ts';

const CHOICES: readonly { value: StopAt; label: string }[] = [
  { value: 'strike', label: 'striking reach' },
  { value: 'throw', label: 'throwing range' },
  ...STOP_DISTANCES.map((metres) => ({ value: metres, label: formatQuantity(metres, 'length') })),
];

/** How far from a creature a walk up to it ends. The browser keeps the choice. */
export function StopAtSelect() {
  const [stopAt, setStopAt] = usePreference(PREFS.stopAt);
  return (
    <label title="How far from a creature you click you stop, edge to edge">
      Stop at{' '}
      <select
        value={stopAt}
        onChange={(event) => {
          const picked = CHOICES.find(({ value }) => String(value) === event.target.value);
          if (picked) setStopAt(picked.value);
        }}
      >
        {CHOICES.map(({ value, label }) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
    </label>
  );
}
