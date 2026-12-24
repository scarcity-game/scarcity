import { createElement, type CSSProperties, type KeyboardEvent, type MouseEvent } from 'react';
import {
  describe,
  drawText,
  exactDetail,
  exactDraw,
  exactLogTime,
  entityOf,
  formatLogTime,
} from './format.ts';
import { messageColours, type MessageCategory } from '../prefs/messages.ts';
import { DEFAULT_TYPE, categoryOf, levelOf } from './logIndex.ts';
import { summarise, type Part } from './summary.ts';
import type { LogEntry } from './types.ts';

/** What every entry of the log needs to render and react. */
export interface EntryView {
  /** The entry the replay is at; marked. */
  currentSeq: number | null;
  nameOf: (entityId: string) => string;
  /** The loaded entry with this seq, if any: an entry's cause, shown as a link. */
  entryOf?: (seq: number) => LogEntry | undefined;
  /** Called with the entity an entry is about while it is hovered or focused, null otherwise. */
  onHighlight?: (entityId: string | null) => void;
  /** Called when an entry is clicked or activated with Enter or Space. */
  onSelect?: (seq: number) => void;
  /** Called when the entity's name in an entry is clicked: it selects the entity (#79). */
  onSelectEntity?: (entityId: string) => void;
  /** The entries whose details are open. */
  expanded: ReadonlySet<number>;
  onToggle: (seq: number) => void;
}

function isActivation(event: KeyboardEvent<HTMLElement>): boolean {
  return event.target === event.currentTarget && (event.key === 'Enter' || event.key === ' ');
}

/** A click on the row, or Enter or Space on it, opens or closes its details, and selects it (in a replay). */
function activateHandlers(seq: number, { onSelect, onToggle }: EntryView) {
  function activate() {
    onToggle(seq);
    onSelect?.(seq);
  }
  return {
    onClick: activate,
    onKeyDown: (event: KeyboardEvent<HTMLElement>) => {
      if (!isActivation(event)) return;
      event.preventDefault();
      activate();
    },
  };
}

// These events bubble from the row's buttons; the row handles them once.
function highlightHandlers(entityId: string | null, onHighlight: EntryView['onHighlight']) {
  function handler(id: string | null) {
    return (event: { stopPropagation(): void }) => {
      event.stopPropagation();
      onHighlight?.(id);
    };
  }
  return {
    onMouseOver: handler(entityId),
    onMouseOut: handler(null),
    onFocus: handler(entityId),
    onBlur: handler(null),
  };
}

/** The draws behind an effect: a strike's hit and damage (docs/log.md), each in full on hover. */
function LogDraws({ entry }: { entry: LogEntry }) {
  if (entry.draws.length === 0) return null;
  return (
    <ul className="log-draws">
      {entry.draws.map((draw, i) => (
        <li key={i} className="log-draw" title={exactDraw(draw)}>
          {drawText(draw)}
        </li>
      ))}
    </ul>
  );
}

function LogName({ entityId, view }: { entityId: string; view: EntryView }) {
  const { nameOf, onSelectEntity } = view;
  if (!onSelectEntity) return <span className="log-name">{nameOf(entityId)}</span>;
  return (
    <button
      type="button"
      className="log-name"
      onClick={(event) => {
        event.stopPropagation();
        onSelectEntity(entityId);
      }}
      onKeyDown={(event) => event.stopPropagation()}
    >
      {nameOf(entityId)}
    </button>
  );
}

/** What happened, in a sentence; the names in it select who they name. */
function LogText({ entry, view }: { entry: LogEntry; view: EntryView }) {
  function shown(part: Part) {
    if (typeof part === 'string') return part;
    return createElement(LogName, { entityId: part.entity, view });
  }
  const parts = summarise(entry, view.entryOf).map((part) => shown(part));
  return createElement('span', { className: 'log-text' }, ...parts);
}

/** The entry as it was logged: its level and kind, its result, whom it acted upon, its draws in full and its cause. */
function LogDetails({ entry, view }: { entry: LogEntry; view: EntryView }) {
  function keepOpen(event: MouseEvent) {
    event.stopPropagation(); // so its text can be selected
  }
  return (
    <div className="log-details" onClick={keepOpen}>
      <span className="log-level" title={`Level ${levelOf(entry)} of 11`}>
        L{levelOf(entry)}
      </span>{' '}
      <span className="log-kind">{entry.kind}</span>{' '}
      <span className="log-what" title={exactDetail(entry)}>
        {describe(entry)}
      </span>
      <LogCause entry={entry} view={view} />
      <LogActedUpon entry={entry} view={view} />
      <LogDraws entry={entry} />
    </div>
  );
}

/**
 * What set this entry off, when that happened at an earlier game time (a
 * rubble's decay, set off by the throw twenty seconds before): a link to it.
 * A cause at the same time is the entry just above, so it gets none.
 */
function LogCause({ entry, view }: { entry: LogEntry; view: EntryView }) {
  const cause = entry.cause === null ? undefined : view.entryOf?.(entry.cause);
  if (cause === undefined || cause.time === entry.time) return null;
  const label = `from ${formatLogTime(cause.time)} ${describe(cause)}`;
  const { onSelect } = view;
  if (!onSelect) return <span className="log-cause"> ({label})</span>;
  return (
    <>
      {' '}
      <button
        type="button"
        className="log-cause"
        aria-label={`Go to its cause: ${label}`}
        onClick={(event) => {
          event.stopPropagation();
          onSelect(cause.seq);
        }}
        onKeyDown={(event) => event.stopPropagation()}
      >
        ← {label}
      </button>
    </>
  );
}

/** The resources an effect acted upon that had an action in progress, and whether it was interrupted. */
function LogActedUpon({ entry, view }: { entry: LogEntry; view: EntryView }) {
  const acted = entry.actedUpon ?? [];
  if (acted.length === 0) return null;
  return (
    <ul className="log-acted-upon">
      {acted.map(({ resource, interrupted }) => (
        <li key={resource}>
          acted upon: {view.nameOf(resource)},{' '}
          {interrupted ? 'action interrupted' : 'in recovery, not interrupted'}
        </li>
      ))}
    </ul>
  );
}

/** The row's colours: its type's, from the preferences (the level is also written out, never colour alone). */
function rowStyle(entry: LogEntry): CSSProperties {
  const { fg, bg } = messageColours(
    categoryOf(entry) as MessageCategory,
    entry.type ?? DEFAULT_TYPE,
  );
  return { color: fg, backgroundColor: bg };
}

/** One entry: when, and what happened in a sentence; its details once opened. */
export function LogEntryItem({ entry, view }: { entry: LogEntry; view: EntryView }) {
  const { currentSeq, onHighlight, expanded } = view;
  const open = expanded.has(entry.seq);
  return (
    <li
      className={entry.seq === currentSeq ? 'log-entry log-current' : 'log-entry'}
      data-seq={entry.seq}
      data-kind={entry.kind}
      data-level={levelOf(entry)}
      style={rowStyle(entry)}
      tabIndex={0}
      aria-current={entry.seq === currentSeq ? 'true' : undefined}
      {...activateHandlers(entry.seq, view)}
      {...highlightHandlers(entityOf(entry), onHighlight)}
    >
      <button type="button" className="log-toggle" aria-expanded={open} aria-label="Details">
        {open ? '▾' : '▸'}
      </button>{' '}
      <span className="log-time" title={exactLogTime(entry.time)}>
        {formatLogTime(entry.time)}
      </span>{' '}
      <LogText entry={entry} view={view} />
      {open && <LogDetails entry={entry} view={view} />}
    </li>
  );
}
