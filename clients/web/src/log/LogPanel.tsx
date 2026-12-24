import { useMemo, useState } from 'react';
import { MESSAGE_CATEGORIES, type MessageCategory } from '../prefs/messages.ts';
import type { Resource } from '../resources/cache.ts';
import { buildLogIndex, type LogIndex } from './logIndex.ts';
import { ClientTab } from './ClientTab.tsx';
import { MessagesTab, type TabProps } from './MessagesTab.tsx';
import { NarrativeTab } from './NarrativeTab.tsx';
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
  /** The signed-in user (`sub`): their entity is "you" in the narrative. */
  userId?: string;
}

/** The tabs: the message categories, and the narrative, which is the Game category's log told as a story. */
type TabId = MessageCategory | 'narrative';

const TABS: { id: TabId; label: string }[] = MESSAGE_CATEGORIES.flatMap((category) =>
  category.id === 'game' ? [category, { id: 'narrative', label: 'Narrative' }] : [category],
);

function tabId(category: TabId): string {
  return `messages-tab-${category}`;
}

function panelId(category: TabId): string {
  return `messages-panel-${category}`;
}

function Tabs(props: { active: TabId; onChange: (tab: TabId) => void }) {
  const { active, onChange } = props;
  return (
    <div role="tablist" aria-label="Message categories" className="messages-tabs">
      {TABS.map(({ id, label }) => (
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

/** What the chosen tab shows. */
function TabBody({
  active,
  userId,
  ...props
}: TabProps & { active: TabId; userId?: string; full: LogIndex }) {
  if (active === 'client') return <ClientTab {...props} />;
  if (active === 'narrative') return <NarrativeTab {...props} userId={userId} />;
  const label = TABS.find((tab) => tab.id === active)?.label ?? '';
  return <MessagesTab key={active} {...props} category={active} label={label} />;
}

/** The Messages panel (#263): a tab per category, each with its own minimum level, and the narrative. */
export function LogPanel(props: LogPanelProps) {
  const { entries, ...rest } = props;
  const [active, setActive] = useState<TabId>('narrative');
  const full = useMemo(() => buildLogIndex(entries), [entries]);
  return (
    <section className="log-panel" aria-label="Messages">
      <Tabs active={active} onChange={setActive} />
      <div
        role="tabpanel"
        id={panelId(active)}
        aria-labelledby={tabId(active)}
        className="messages-tabpanel"
      >
        <TabBody {...rest} active={active} full={full} />
      </div>
    </section>
  );
}
