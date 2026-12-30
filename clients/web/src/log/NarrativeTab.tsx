import { createElement, useMemo, useRef } from 'react';
import type { Resource } from '../resources/cache.ts';
import { exactLogTime, formatLogTime } from './format.ts';
import { highlightHandlers, rowStyle, selectHandlers, type EntryView } from './LogEntryItem.tsx';
import type { LogIndex } from './logIndex.ts';
import { entryView, useLogWindow, WindowedRows, type TabProps } from './MessagesTab.tsx';
import { narrate, type Line } from './narrative.ts';
import type { Named, Part } from './narrativeText.ts';
import { useLogScroll } from './useLogScroll.ts';

interface NarrativeProps extends TabProps {
  full: LogIndex;
  /** The signed-in user (`sub`): their entity is "you". */
  userId?: string;
  /** Only the lines that say this; all of them when empty. */
  search?: string;
}

interface Surroundings {
  cells: number;
  resources: ReadonlyMap<string, Resource>;
}

function cellCount(resources: ReadonlyMap<string, Resource>): number {
  let count = 0;
  for (const resource of resources.values()) if (resource.resourceKind === 'cell') count += 1;
  return count;
}

/** The area as first loaded. What moves is in the log's entries, so it is read again only when more of the floor plan is there. */
function useSurroundings(resources: ReadonlyMap<string, Resource>): Surroundings {
  const cells = cellCount(resources);
  const known = useRef<Surroundings | null>(null);
  const stale =
    known.current === null || known.current.cells !== cells || known.current.resources.size === 0;
  if (stale && known.current?.resources !== resources) known.current = { cells, resources };
  return known.current!;
}

interface NarrativeIndex {
  rows: Line[];
  rowOfSeq: Map<number, number>;
}

function useNarrative({ full, resources, userId, search = '' }: NarrativeProps): NarrativeIndex {
  const surroundings = useSurroundings(resources);
  const lines = useMemo(
    () => narrate(full.rows, { ...surroundings, userId }),
    [full, surroundings, userId],
  );
  return useMemo(() => {
    const wanted = search.trim().toLowerCase();
    const rows = lines.filter(({ parts }) => textOf(parts).toLowerCase().includes(wanted));
    const rowOfSeq = new Map<number, number>();
    for (const [row, { entry }] of rows.entries())
      if (!rowOfSeq.has(entry.seq)) rowOfSeq.set(entry.seq, row);
    return { rows, rowOfSeq };
  }, [lines, search]);
}

/** A line as it reads. */
function textOf(parts: readonly Part[]): string {
  return parts
    .map((part) => {
      if (typeof part === 'string') return part;
      return 'entity' in part ? part.name : part.shown;
    })
    .join('');
}

function NameButton({ part, view }: { part: Named; view: EntryView }) {
  const { onSelectEntity } = view;
  if (!onSelectEntity) return <span className="log-name">{part.name}</span>;
  return (
    <button
      type="button"
      className="log-name"
      onClick={(event) => {
        event.stopPropagation();
        onSelectEntity(part.entity);
      }}
      onKeyDown={(event) => event.stopPropagation()}
    >
      {part.name}
    </button>
  );
}

function Phrase({ part, view }: { part: Part; view: EntryView }) {
  if (typeof part === 'string') return part;
  if ('entity' in part) return <NameButton part={part} view={view} />;
  return <span title={part.exact}>{part.shown}</span>;
}

function Sentence({ parts, view }: { parts: Part[]; view: EntryView }) {
  const shown = parts.map((part) => createElement(Phrase, { part, view }));
  return createElement('span', { className: 'log-text' }, ...shown);
}

/** Who a line is about, for the ring on the map: the first it names. */
function subjectOf(parts: Part[]): string | null {
  const named = parts.find((part) => typeof part !== 'string' && 'entity' in part);
  return named?.entity ?? null;
}

function NarrativeLine({ line, view }: { line: Line; view: EntryView }) {
  const { entry, parts } = line;
  const current = entry.seq === view.currentSeq;
  return (
    <li
      className={current ? 'log-entry log-current' : 'log-entry'}
      data-seq={entry.seq}
      style={rowStyle(entry)}
      tabIndex={0}
      aria-current={current ? 'true' : undefined}
      {...selectHandlers(entry.seq, view.onSelect)}
      {...highlightHandlers(subjectOf(parts), view.onHighlight)}
    >
      <span className="log-time" title={exactLogTime(entry.time)}>
        {formatLogTime(entry.time)}
      </span>{' '}
      <Sentence parts={parts} view={view} />
    </li>
  );
}

/** What happens, as the player lives it ("the goblin misses!"). The Game tab has the log in full. */
export function NarrativeTab(props: NarrativeProps) {
  const { full, currentSeq = null, onSelect } = props;
  const index = useNarrative(props);
  const scroll = useLogScroll(index, index.rows, currentSeq);
  const window = useLogWindow(index, scroll, currentSeq);
  const view = entryView({ props, full, onSelect });
  return (
    <div className="log-scroll" ref={scroll.scrollRef} onScroll={scroll.onScroll}>
      {index.rows.length === 0 ? (
        <p className="log-empty">
          {props.search ? 'Nothing says that.' : 'Nothing has happened yet.'}
        </p>
      ) : (
        <WindowedRows index={index} scroll={scroll} window={window}>
          {index.rows.slice(window.start, window.end).map((line) => (
            <NarrativeLine key={line.id} line={line} view={view} />
          ))}
        </WindowedRows>
      )}
    </div>
  );
}
