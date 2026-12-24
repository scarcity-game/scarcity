import { useMemo, useState } from 'react';
import { MESSAGE_CATEGORIES, type MessageCategory } from '../prefs/messages.ts';
import type { Resource } from '../resources/cache.ts';
import { buildLogIndex } from './logIndex.ts';
import { ClientTab } from './ClientTab.tsx';
import { MessagesTab } from './MessagesTab.tsx';
import type { LogEntry } from './types.ts';

interface LogPanelProps {
  entries: readonly LogEntry[];
  resources: ReadonlyMap<string, Resource>;
  /** Called with the entity an entry is about while it is hovered or focused, null otherwise. */
  onHighlight?: (entityId: string | null) => void;
  /** The entry the replay is at; marked */
  currentSeq?: number | null;
  /** Called when an entry is clicked or activated with Enter or Space */
  onSelect?: (seq: number) => void;
  /** Called when an entity's name in an entry is clicked */
  onSelectEntity?: (entityId: string) => void;
}

function tabId(category: MessageCategory): string {
  return `messages-tab-${category}`;
}

function panelId(category: MessageCategory): string {
  return `messages-panel-${category}`;
}

function Tabs(props: { active: MessageCategory; onChange: (category: MessageCategory) => void }) {
  const { active, onChange } = props;
  return (
    <div role="tablist" aria-label="Message categories" className="messages-tabs">
      {MESSAGE_CATEGORIES.map(({ id, label }) => (
        <button
          key={id}
          type="button"
          role="tab"
          id={tabId(id)}
          aria-selected={id === active}
          aria-controls={panelId(id)}
          tabIndex={id === active ? 0 : -1}
          onClick={() => onChange(id)}
        >
          {label}
        </button>
      ))}
    </div>
  );
}

/** The entries whose details are open; kept here, as a row scrolled away is not rendered. */
function useExpanded() {
  const [expanded, setExpanded] = useState<ReadonlySet<number>>(new Set());
  function onToggle(seq: number) {
    setExpanded((before) => {
      const after = new Set(before);
      if (!after.delete(seq)) after.add(seq);
      return after;
    });
  }
  return { expanded, onToggle };
}

/** The Messages panel (#263): a tab per category, each with its own minimum level. */
export function LogPanel(props: LogPanelProps) {
  const { entries, ...given } = props;
  const rest = { ...given, ...useExpanded() };
  const [active, setActive] = useState<MessageCategory>('game');
  const full = useMemo(() => buildLogIndex(entries), [entries]);
  const label = MESSAGE_CATEGORIES.find((category) => category.id === active)?.label ?? '';
  return (
    <section className="log-panel" aria-label="Messages">
      <Tabs active={active} onChange={setActive} />
      <div
        role="tabpanel"
        id={panelId(active)}
        aria-labelledby={tabId(active)}
        className="messages-tabpanel"
      >
        {active === 'client' ? (
          <ClientTab {...rest} full={full} />
        ) : (
          <MessagesTab key={active} {...rest} category={active} label={label} full={full} />
        )}
      </div>
    </section>
  );
}
