import { useState } from 'react';
import { createPortal } from 'react-dom';
import { useChat } from '../chat/chatStore.ts';
import { useUnread } from '../chat/seen.ts';
import { formatNumber } from '../format/units.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { WindowActions } from '../windows/WindowActions.tsx';
import type { Windows } from '../windows/useWindows.ts';
import { LogPanel, ShortLog, type LogPanelProps, type TabId } from './LogPanel.tsx';

/** Where the log is: under the actions, in a window, in a browser window of its own, or nowhere. */
export function useLogPlace(windows: Windows) {
  const [hidden, setHidden] = usePreference(PREFS.logHidden);
  const expanded = windows.isOpen({ kind: 'log' });
  const popup = windows.popupOf('log');
  const [initialTab, setInitialTab] = useState<TabId>();
  function expand(tab?: TabId) {
    setInitialTab(tab);
    windows.show({ kind: 'log' });
  }
  return {
    ...{ hidden, expanded, popup, initialTab },
    expand: () => expand(),
    expandChat: () => expand('ooc'),
    popOut: () => windows.popOut('log', 'Log'),
    hide() {
      windows.close('log');
      setHidden(true);
    },
    /** The Log button: closes the large one, else shows or hides the small one. */
    toggle() {
      if (windows.focus('log')) return;
      if (expanded) windows.close('log');
      else setHidden(!hidden);
    },
    isShown: popup !== null || expanded || !hidden,
  };
}

export type LogPlace = ReturnType<typeof useLogPlace>;

/** Its title, with what any window's has. */
function DockBar({ place }: { place: LogPlace }) {
  const unread = useUnread(useChat());
  return (
    <header className="log-dock-bar">
      <h2>Log</h2>
      {unread > 0 && (
        <button type="button" className="chat-new" onClick={place.expandChat}>
          {formatNumber(unread)} new in OOC
        </button>
      )}
      <WindowActions
        label="Log"
        onExpand={place.expand}
        onPopOut={place.popOut}
        onClose={place.hide}
      />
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
  if (popup) return createPortal(<LogPanel {...log} />, popup);
  if (hidden && !error) return null;
  return (
    <section className="log-dock" aria-label="Log">
      <DockBar place={place} />
      {error && <p className="form-error">Log: {error}</p>}
      {!hidden && <ShortLog {...log} />}
    </section>
  );
}
