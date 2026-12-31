import { useMemo, useState, type ReactNode } from 'react';
import { MAX_LEVEL, MIN_LEVEL, useMinLevel, type MessageCategory } from '../prefs/messages.ts';
import type { Resource } from '../resources/cache.ts';
import { shortId } from './format.ts';
import { LogEntryItem, type EntryView } from './LogEntryItem.tsx';
import { filterIndex, type FilteredIndex, type LogIndex, type RowIndex } from './logIndex.ts';
import { visibleWindow, type RowWindow } from './logWindow.ts';
import { useAverageHeight, useLogScroll, type LogScroll } from './useLogScroll.ts';

export interface TabProps {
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

/** What stands for `id` now: itself while it is there, else what it became. */
function presentId(id: string, resources: ReadonlyMap<string, Resource>, index: LogIndex): string {
  let now = id;
  for (let next = index.became.get(now); next !== undefined; next = index.became.get(now)) {
    if (resources.has(now)) break;
    now = next;
  }
  return now;
}

function entityName(id: string, resources: ReadonlyMap<string, Resource>, index: LogIndex): string {
  const cached = resources.get(id)?.name;
  if (typeof cached === 'string') return cached;
  return index.names.get(id) ?? shortId(id);
}

/** The rows of the window (`children`), between spacers as high as the rows not rendered. */
export function WindowedRows(props: {
  index: RowIndex;
  scroll: LogScroll;
  window: RowWindow;
  children: ReactNode;
}) {
  const { index, scroll, window, children } = props;
  const { start, end } = window;
  const avgPx = scroll.avgRef.current;
  return (
    <>
      <div aria-hidden="true" style={{ height: start * avgPx }} />
      <ul className="log-rows">{children}</ul>
      <div aria-hidden="true" style={{ height: (index.rows.length - end) * avgPx }} />
    </>
  );
}

// The window of rows to render; it always holds the current entry's row.
export function useLogWindow(
  index: RowIndex,
  scroll: LogScroll,
  currentSeq: number | null,
): RowWindow {
  const window = visibleWindow({
    rowCount: index.rows.length,
    scrollTop: scroll.scrollTop,
    avgPx: scroll.avgRef.current,
    stick: scroll.stickRef.current,
    currentSeq,
    currentRow: currentSeq === null ? undefined : index.rowOfSeq.get(currentSeq),
  });
  useAverageHeight(scroll, window.end - window.start);
  return window;
}

interface ViewInput {
  props: TabProps;
  /** Every entry, so a cause (or a name) in a hidden entry still reads. */
  full: LogIndex;
  onSelect: ((seq: number) => void) | undefined;
}

export function entryView({ props, full, onSelect }: ViewInput): EntryView {
  const { resources, onHighlight, currentSeq = null, onSelectEntity } = props;
  function nameOf(id: string): string {
    return entityName(id, resources, full);
  }
  function entryOf(seq: number) {
    const row = full.rowOfSeq.get(seq);
    return row === undefined ? undefined : full.rows[row];
  }
  return {
    currentSeq,
    nameOf,
    entryOf,
    onHighlight: (id) => onHighlight?.(id && presentId(id, resources, full)),
    onSelect,
    pick(id) {
      const now = presentId(id, resources, full);
      // What is not there has nothing to show, so its name is no button.
      return onSelectEntity && resources.has(now) ? () => onSelectEntity(now) : undefined;
    },
  };
}

export function MinLevelControl(props: {
  category: MessageCategory;
  label: string;
  hidden: number;
}) {
  const { category, label, hidden } = props;
  const [level, setLevel] = useMinLevel(category);
  const levels = Array.from({ length: MAX_LEVEL - MIN_LEVEL + 1 }, (_, i) => MIN_LEVEL + i);
  return (
    <div className="messages-toolbar">
      <label>
        Minimum level
        <select
          value={level}
          aria-label={`Minimum level, ${label}`}
          onChange={(event) => setLevel(Number(event.target.value))}
        >
          {levels.map((option) => (
            <option key={option} value={option}>
              {option}
            </option>
          ))}
        </select>
      </label>
      <span className="messages-hidden" aria-live="polite">
        {hidden === 0 ? 'None hidden' : `${hidden} hidden`}
      </span>
    </div>
  );
}

const NONE: ReadonlySet<number> = new Set();

export function emptyText(label: string, total: number): string {
  if (total === 0) {
    return label === 'Game' ? 'No log entries yet.' : `No ${label} messages yet.`;
  }
  return `Every ${label} message is under the minimum level.`;
}

export interface Filtered extends FilteredIndex {
  /** Selects through `onSelect`, showing the entry first if it is hidden. */
  select: ((seq: number) => void) | undefined;
}

// The tab's rows: its category from the minimum level up, plus what a cause link revealed.
export function useFiltered(category: MessageCategory, full: LogIndex, props: TabProps): Filtered {
  const { currentSeq = null, onSelect } = props;
  const [minLevel] = useMinLevel(category);
  const [reveal, setReveal] = useState<{ level: number; seqs: ReadonlySet<number> }>({
    level: minLevel,
    seqs: NONE,
  });
  // What was revealed at another minimum level is hidden again.
  const revealed = reveal.level === minLevel ? reveal.seqs : NONE;
  const filtered = useMemo(
    () => filterIndex(full, { category, minLevel, revealed, currentSeq }),
    [full, category, minLevel, revealed, currentSeq],
  );
  const select =
    onSelect &&
    ((seq: number) => {
      setReveal({ level: minLevel, seqs: new Set(revealed).add(seq) });
      onSelect(seq);
    });
  return { ...filtered, select };
}

/** The tab of one category: its minimum level, how many that hides, and the rows left, windowed. */
export function MessagesTab(
  props: TabProps & { category: MessageCategory; label: string; full: LogIndex },
) {
  const { category, label, full, currentSeq = null } = props;
  const { index, total, select } = useFiltered(category, full, props);
  const scroll = useLogScroll(index, index.rows, currentSeq);
  const window = useLogWindow(index, scroll, currentSeq);
  const view = entryView({ props, full, onSelect: select });
  return (
    <>
      <MinLevelControl category={category} label={label} hidden={total - index.rows.length} />
      <div className="log-scroll" ref={scroll.scrollRef} onScroll={scroll.onScroll}>
        {index.rows.length === 0 ? (
          <p className="log-empty">{emptyText(label, total)}</p>
        ) : (
          <WindowedRows index={index} scroll={scroll} window={window}>
            {index.rows.slice(window.start, window.end).map((entry) => (
              <LogEntryItem key={entry.seq} entry={entry} view={view} />
            ))}
          </WindowedRows>
        )}
      </div>
    </>
  );
}
