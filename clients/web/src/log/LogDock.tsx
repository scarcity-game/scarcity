import { createPortal } from 'react-dom';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { usePopup } from '../windows/usePopup.ts';
import type { Windows } from '../windows/useWindows.ts';
import { LogPanel, ShortLog, type LogPanelProps } from './LogPanel.tsx';

/** Where the log is: under the actions, in a window, in a browser window of its own, or nowhere. */
export function useLogPlace(windows: Windows) {
  const [hidden, setHidden] = usePreference(PREFS.logHidden);
  const popup = usePopup('scarcity-log', 'Scarcity: log');
  const expanded = windows.isOpen({ kind: 'log' });
  function setExpanded(on: boolean) {
    if (on !== expanded) windows.toggle({ kind: 'log' });
  }
  return {
    ...{ hidden, setHidden, expanded, setExpanded },
    popup: popup.body,
    openPopup() {
      setExpanded(false);
      popup.open();
    },
    /** The Log button: closes the large one, else shows or hides the small one. */
    toggle() {
      if (popup.body) popup.open();
      else if (expanded) setExpanded(false);
      else setHidden(!hidden);
    },
    isShown: popup.body !== null || expanded || !hidden,
  };
}

export type LogPlace = ReturnType<typeof useLogPlace>;

/** The ways to have more of the log, or less. */
function DockBar({ place }: { place: LogPlace }) {
  const { hidden, setHidden, setExpanded, openPopup } = place;
  return (
    <header className="log-dock-bar">
      <h2>Log</h2>
      <button type="button" onClick={() => setExpanded(true)}>
        Expand
      </button>
      <button type="button" title="A browser window of its own" onClick={openPopup}>
        Own window
      </button>
      <button type="button" onClick={() => setHidden(!hidden)}>
        {hidden ? 'Show' : 'Hide'}
      </button>
    </header>
  );
}

interface LogDockProps {
  place: LogPlace;
  log: LogPanelProps;
  /** Why the log can't be read. */
  error: string | null;
}

/** The log under the actions: what happened last. All of it, with its tabs and the search, is a window away. */
export function LogDock({ place, log, error }: LogDockProps) {
  const { hidden, expanded, popup } = place;
  // The window has it.
  if (expanded) return null;
  return (
    <section className="log-dock" aria-label="Log">
      {!popup && <DockBar place={place} />}
      {error && <p className="form-error">Log: {error}</p>}
      {!hidden && !popup && <ShortLog {...log} />}
      {popup && createPortal(<LogPanel {...log} />, popup)}
    </section>
  );
}
