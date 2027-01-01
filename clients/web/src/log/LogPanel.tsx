import { useMemo, useState } from 'react';
import { useChat } from '../chat/chatStore.ts';
import { useUnread } from '../chat/seen.ts';
import { formatNumber } from '../format/units.ts';
import { MESSAGE_CATEGORIES, type MessageCategory } from '../prefs/messages.ts';
import type { Resource } from '../resources/cache.ts';
import { buildLogIndex, type LogIndex } from './logIndex.ts';
import { ChatTab } from './ChatTab.tsx';
import { ClientTab } from './ClientTab.tsx';
import { MessagesTab, type TabProps } from './MessagesTab.tsx';
import { NarrativeTab } from './NarrativeTab.tsx';
import type { LogEntry } from './types.ts';

export interface LogPanelProps {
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
  /** The tab it opens on; Narrative when not said. */
  initialTab?: TabId;
}

/** The tabs: the message categories, and the narrative, which is the Game category's log told as a story. */
export type TabId = MessageCategory | 'narrative';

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
  const unread = useUnread(useChat());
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
          {id === 'ooc' && unread > 0 && (
            <>
              {' '}
              <span className="tab-unread" aria-label={`${formatNumber(unread)} new`}>
                {formatNumber(unread)}
              </span>
            </>
          )}
        </button>
      ))}
    </div>
  );
}

type BodyProps = TabProps & { active: TabId; userId?: string; search: string; full: LogIndex };

/** What the chosen tab shows. */
function TabBody({ active, userId, search, ...props }: BodyProps) {
  if (active === 'client') return <ClientTab {...props} />;
  if (active === 'narrative') return <NarrativeTab {...props} {...{ userId, search }} />;
  if (active === 'ooc') return <ChatTab />;
  const label = TABS.find((tab) => tab.id === active)?.label ?? '';
  return <MessagesTab key={active} {...props} category={active} label={label} />;
}

function SearchField({ search, onChange }: { search: string; onChange: (search: string) => void }) {
  return (
    <input
      type="search"
      className="log-search"
      aria-label="Search the narrative"
      placeholder="Search"
      value={search}
      onChange={(event) => onChange(event.target.value)}
    />
  );
}

/**
 * The whole log (#263): a tab per category, each with its own minimum level, the narrative, which can be
 * searched, and in OOC the chat, which is no part of the log.
 */
export function LogPanel(props: LogPanelProps) {
  const { entries, initialTab = 'narrative', ...rest } = props;
  const [active, setActive] = useState(initialTab);
  const [search, setSearch] = useState('');
  const full = useMemo(() => buildLogIndex(entries), [entries]);
  return (
    <section className="log-panel" aria-label="Messages">
      <div className="log-panel-bar">
        <Tabs active={active} onChange={setActive} />
        {active === 'narrative' && <SearchField search={search} onChange={setSearch} />}
      </div>
      <div
        role="tabpanel"
        id={panelId(active)}
        aria-labelledby={tabId(active)}
        className="messages-tabpanel"
      >
        <TabBody {...rest} {...{ active, search, full }} />
      </div>
    </section>
  );
}

/** The narrative alone: the log where there is little room. */
export function ShortLog({ entries, ...rest }: LogPanelProps) {
  const full = useMemo(() => buildLogIndex(entries), [entries]);
  return <NarrativeTab {...rest} full={full} />;
}
