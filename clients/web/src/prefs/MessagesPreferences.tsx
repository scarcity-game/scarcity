import {
  COLOUR_MODES,
  MAX_LEVEL,
  MESSAGE_CATEGORIES,
  MESSAGE_TYPES,
  MIN_LEVEL,
  colourPreference,
  useMinLevel,
  type ColourMode,
  type MessageCategory,
  type MessageColours,
  type MessageType,
} from './messages.ts';
import { usePreference } from './store.ts';

function MinLevel({ category, label }: { category: MessageCategory; label: string }) {
  const [level, setLevel] = useMinLevel(category);
  const levels = Array.from({ length: MAX_LEVEL - MIN_LEVEL + 1 }, (_, i) => MIN_LEVEL + i);
  return (
    <label className="pref-level">
      Minimum level
      <select value={level} onChange={(event) => setLevel(Number(event.target.value))}>
        {levels.map((option) => (
          <option key={option} value={option}>
            {option}
          </option>
        ))}
      </select>
      <span className="pref-hint">{`Hides ${label} messages under level ${level}.`}</span>
    </label>
  );
}

function ColourInput({
  caption,
  label,
  value,
  onChange,
}: {
  caption: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
}) {
  return (
    <label>
      {caption}
      <input
        type="color"
        aria-label={label}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}

interface ModeProps {
  type: MessageType;
  mode: ColourMode;
}

function Sample({ type, mode, colours }: ModeProps & { colours: MessageColours }) {
  return (
    <span
      className="pref-sample"
      data-testid={`sample-${mode}-${type.category}-${type.id}`}
      style={{ color: colours.fg, backgroundColor: colours.bg }}
    >
      {`${type.label}: a sample`}
    </span>
  );
}

const PARTS = [
  { key: 'fg', caption: 'Text' },
  { key: 'bg', caption: 'Background' },
] as const;

/** A type's colours in one mode, shown as they are there whichever mode the page is in. */
function ModeColoursInput({ type, mode }: ModeProps) {
  const [colours, set] = usePreference(colourPreference(type, mode));
  const defaults = type.defaults[mode];
  function change(next: MessageColours) {
    set(next.fg === defaults.fg && next.bg === defaults.bg ? defaults : next);
  }
  return (
    <div className="pref-mode">
      {PARTS.map(({ key, caption }) => (
        <ColourInput
          key={key}
          caption={caption}
          label={`${type.label} ${caption.toLowerCase()} colour, ${mode}`}
          value={colours[key]}
          onChange={(value) => change({ ...colours, [key]: value })}
        />
      ))}
      <Sample {...{ type, mode, colours }} />
      <button
        type="button"
        disabled={colours === defaults}
        aria-label={`Reset ${type.label} colours, ${mode}`}
        onClick={() => set(defaults)}
      >
        Reset
      </button>
    </div>
  );
}

function TypeRow({ type }: { type: MessageType }) {
  return (
    <li className="pref-type">
      <span className="pref-type-name">{type.label}</span>
      {COLOUR_MODES.map((mode) => (
        <ModeColoursInput key={mode} {...{ type, mode }} />
      ))}
    </li>
  );
}

/** What the two columns of colours are for. */
function ModeHeadings() {
  return (
    <div className="pref-type pref-mode-headings" aria-hidden="true">
      <span />
      <span>In light mode</span>
      <span>In dark mode</span>
    </div>
  );
}

/** The Messages tab: a minimum level per category, and colours per message type under it, for light and dark mode. */
export function MessagesPreferences() {
  return (
    <>
      {MESSAGE_CATEGORIES.map(({ id, label }) => (
        <fieldset key={id} className="pref-section">
          <legend>{label}</legend>
          {/* Chat has no levels. */}
          {id !== 'ooc' && <MinLevel category={id} label={label} />}
          <ModeHeadings />
          <ul className="pref-types">
            {MESSAGE_TYPES.filter((messageType) => messageType.category === id).map(
              (messageType) => (
                <TypeRow key={messageType.id} type={messageType} />
              ),
            )}
          </ul>
        </fieldset>
      ))}
    </>
  );
}
