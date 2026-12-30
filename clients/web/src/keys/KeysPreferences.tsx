import { useState, type KeyboardEvent } from 'react';
import { usePreference } from '../prefs/store.ts';
import { KEYS, keyIn, keyOf, rebound, shownKey } from './bindings.ts';
import { COMMAND_GROUPS, COMMANDS, type Command } from './commands.ts';

/** One command's key; a click waits for the next key pressed, which becomes it. Esc or leaving keeps the old one. */
function KeyRow({ command, label }: { command: Command; label: string }) {
  const [changes, setChanges] = usePreference(KEYS);
  const [waiting, setWaiting] = useState(false);
  const key = keyIn(changes, command);
  function onKeyDown(event: KeyboardEvent) {
    if (!waiting) return;
    event.preventDefault();
    const pressed = keyOf(event.nativeEvent);
    if (event.key === 'Escape') return setWaiting(false);
    if (pressed === null) return;
    setChanges(rebound(changes, command, pressed));
    setWaiting(false);
  }
  const shown = key === null ? 'none' : shownKey(key);
  return (
    <div className="pref-key">
      <span>{label}</span>
      <button
        type="button"
        aria-label={`Key for ${label}: ${shown}`}
        aria-pressed={waiting}
        onClick={() => setWaiting(true)}
        onKeyDown={onKeyDown}
        onBlur={() => setWaiting(false)}
      >
        {waiting ? 'Press a key' : <kbd>{shown}</kbd>}
      </button>
    </div>
  );
}

/** The keys of the area page, each to change by pressing the one wanted. */
export function KeysPreferences() {
  const [changes, setChanges] = usePreference(KEYS);
  return (
    <>
      <p className="pref-hint">
        Click a key, then press the one you want. A command that had it is left without. The arrow
        keys always step, and Esc always stops.
      </p>
      {COMMAND_GROUPS.map((group) => (
        <fieldset key={group} className="pref-section">
          <legend>{group}</legend>
          {COMMANDS.filter((each) => each.group === group).map(({ id, label }) => (
            <KeyRow key={id} command={id} label={label} />
          ))}
        </fieldset>
      ))}
      <button
        type="button"
        disabled={Object.keys(changes).length === 0}
        onClick={() => setChanges(KEYS.fallback)}
      >
        Reset all keys
      </button>
    </>
  );
}
