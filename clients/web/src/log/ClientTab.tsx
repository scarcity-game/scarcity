import { useLayoutEffect, useRef } from 'react';
import { messageColours, useMinLevel } from '../prefs/messages.ts';
import { useClientMessages, type ClientMessage } from './clientMessages.ts';
import { LogEntryItem, type EntryView } from './LogEntryItem.tsx';
import type { LogIndex } from './logIndex.ts';
import { identityKey } from './identityKey.ts';
import {
  MinLevelControl,
  emptyText,
  entryView,
  useFiltered,
  type TabProps,
} from './MessagesTab.tsx';
import type { LogEntry } from './types.ts';

type Row = { entry: LogEntry; wallTime: string } | { message: ClientMessage; wallTime: string };

const LABEL = 'Client';

/** Log entries of the category and the client's own messages, in order of `wallTime`. */
function compareWallTime(left: string, right: string): number {
  if (left < right) return -1;
  if (left > right) return 1;
  return 0;
}

export function mergeRows(entries: readonly LogEntry[], messages: readonly ClientMessage[]): Row[] {
  const rows: Row[] = [
    ...entries.map((entry) => ({ entry, wallTime: entry.wallTime ?? '' })),
    ...messages.map((message) => ({ message, wallTime: message.wallTime })),
  ];
  return rows.sort((left, right) => compareWallTime(left.wallTime, right.wallTime));
}

function ClientMessageItem({ message }: { message: ClientMessage }) {
  const { fg, bg } = messageColours('client', message.type);
  const time = new Date(message.wallTime);
  return (
    <li
      className="log-entry client-message"
      data-type={message.type}
      data-level={message.level}
      style={{ color: fg, backgroundColor: bg }}
    >
      <span className="log-level" title={`Level ${message.level} of 11`}>
        L{message.level}
      </span>{' '}
      <span className="log-time" title={message.wallTime}>
        {time.toLocaleTimeString([], { hour12: false })}
      </span>{' '}
      <span className="log-kind">{message.type}</span>{' '}
      <span className="log-what">{message.text}</span>
    </li>
  );
}

// Keeps the list at its bottom, where the newest message is, while the player is there.
function useStickToBottom(count: number) {
  const ref = useRef<HTMLDivElement>(null);
  const stuck = useRef(true);
  useLayoutEffect(() => {
    const el = ref.current;
    if (el && stuck.current) el.scrollTop = el.scrollHeight;
  }, [count]);
  function onScroll() {
    const el = ref.current;
    if (el) stuck.current = el.scrollHeight - el.scrollTop - el.clientHeight < 8;
  }
  return { ref, onScroll };
}

function ClientRows(props: { rows: Row[]; view: EntryView }) {
  return (
    <ul className="log-rows">
      {props.rows.map((row) =>
        'entry' in row ? (
          <LogEntryItem key={`s${row.entry.seq}`} entry={row.entry} view={props.view} />
        ) : (
          <ClientMessageItem key={`c${identityKey(row.message)}`} message={row.message} />
        ),
      )}
    </ul>
  );
}

/**
 * The Client tab (#264): the client's own messages from `clientMessages.ts`, merged by wall time
 * with any log entry of the category. Not windowed: the store is capped. They have no seq, so
 * they cannot be selected or replayed.
 */
export function ClientTab(props: TabProps & { full: LogIndex }) {
  const { full } = props;
  const messages = useClientMessages();
  const [minLevel] = useMinLevel('client');
  const { index, total, select } = useFiltered('client', full, props);
  const shown = messages.filter((message) => message.level >= minLevel);
  const rows = mergeRows(index.rows, shown);
  const view = entryView({ props, full, onSelect: select });
  const { ref, onScroll } = useStickToBottom(rows.length);
  const hidden = total + messages.length - rows.length;
  return (
    <>
      <MinLevelControl category="client" label={LABEL} hidden={hidden} />
      <div className="log-scroll" ref={ref} onScroll={onScroll}>
        {rows.length === 0 ? (
          <p className="log-empty">{emptyText(LABEL, total + messages.length)}</p>
        ) : (
          <ClientRows rows={rows} view={view} />
        )}
      </div>
    </>
  );
}
