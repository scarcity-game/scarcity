import type { CSSProperties, KeyboardEvent, MouseEvent } from 'react';
import {
  contactPartner,
  describe,
  drawText,
  exactDetail,
  exactDraw,
  exactLogTime,
  entityOf,
  formatLogTime,
} from './format.ts';
import { messageStyle, type MessageCategory } from '../prefs/messages.ts';
import { DEFAULT_TYPE, categoryOf, levelOf } from './logIndex.ts';
import type { LogEntry } from './types.ts';
import { identityKey } from './identityKey.ts';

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
  /** What a click on the name of `id` does: it shows it (#79). Undefined when there is nothing to show. */
  pick: (id: string) => (() => void) | undefined;
}

function isActivation(event: KeyboardEvent<HTMLElement>): boolean {
  return event.target === event.currentTarget && (event.key === 'Enter' || event.key === ' ');
}

export function selectHandlers(seq: number, onSelect: EntryView['onSelect']) {
  if (!onSelect) return {};
  return {
    onClick: (event: MouseEvent<HTMLElement>) => {
      event.stopPropagation();
      onSelect(seq);
    },
    onKeyDown: (event: KeyboardEvent<HTMLElement>) => {
      if (!isActivation(event)) return;
      event.preventDefault();
      event.stopPropagation();
      onSelect(seq);
    },
  };
}

// These events bubble from the row's buttons; the row handles them once.
export function highlightHandlers(entityId: string | null, onHighlight: EntryView['onHighlight']) {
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
      {entry.draws.map((draw) => (
        <li key={identityKey(draw)} className="log-draw" title={exactDraw(draw)}>
          {drawText(draw)}
        </li>
      ))}
    </ul>
  );
}

/** The name of an entity or an item: a button when there is something to show. */
export function LogName({ id, name, view }: { id: string; name: string; view: EntryView }) {
  const show = view.pick(id);
  if (!show) return <span className="log-name">{name}</span>;
  return (
    <button
      type="button"
      className="log-name"
      onClick={(event) => {
        event.stopPropagation();
        show();
      }}
      onKeyDown={(event) => event.stopPropagation()}
    >
      {name}
    </button>
  );
}

function LogEntryHead({ entry, view }: { entry: LogEntry; view: EntryView }) {
  const entityId = entityOf(entry);
  return (
    <>
      <span className="log-level" title={`Level ${levelOf(entry)} of 11`}>
        L{levelOf(entry)}
      </span>{' '}
      <span className="log-time" title={exactLogTime(entry.time)}>
        {formatLogTime(entry.time)}
      </span>{' '}
      <span className="log-kind">{entry.kind}</span>{' '}
      {entityId !== null && (
        <>
          <LogName id={entityId} name={view.nameOf(entityId)} view={view} />{' '}
        </>
      )}
      <span className="log-what" title={exactDetail(entry)}>
        {describe(entry)}
      </span>
    </>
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
  const exact = [exactLogTime(cause.time), exactDetail(cause)].filter(Boolean).join(' ');
  const { onSelect } = view;
  if (!onSelect) return <span className="log-cause" title={exact}>{` (${label})`}</span>;
  return (
    <>
      {' '}
      <button
        type="button"
        className="log-cause"
        title={exact}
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

/** What interrupted the action of an `action-interrupted` entry: an effect, or a contact with an entity or the boundary. */
function interruptedBy(entry: LogEntry, view: EntryView): string | null {
  const cause = entry.cause === null ? undefined : view.entryOf?.(entry.cause);
  if (cause === undefined) return null;
  if (cause.kind === 'effect') return `by the ${effectType(cause)} effect`;
  return cause.kind === 'contact' ? contactText(cause, entry.resource, view) : null;
}

function effectType(effect: LogEntry): string {
  return effect.loggedEffect?.type ?? '';
}

function contactText(contact: LogEntry, mover: string | null, view: EntryView): string {
  const partner = contactPartner(contact, mover);
  return partner === null
    ? "by contact with the area's boundary"
    : `by contact with ${view.nameOf(partner)}`;
}

function LogInterruption({ entry, view }: { entry: LogEntry; view: EntryView }) {
  if (entry.kind !== 'action-interrupted') return null;
  const by = interruptedBy(entry, view);
  return by === null ? null : <span className="log-interrupted-by"> {by}</span>;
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
export function rowStyle(entry: LogEntry): CSSProperties {
  return messageStyle(categoryOf(entry) as MessageCategory, entry.type ?? DEFAULT_TYPE);
}

export function LogEntryItem({ entry, view }: { entry: LogEntry; view: EntryView }) {
  const { currentSeq, onSelect, onHighlight } = view;
  return (
    <li
      className={entry.seq === currentSeq ? 'log-entry log-current' : 'log-entry'}
      data-seq={entry.seq}
      data-kind={entry.kind}
      data-level={levelOf(entry)}
      style={rowStyle(entry)}
      tabIndex={0}
      aria-current={entry.seq === currentSeq ? 'true' : undefined}
      {...selectHandlers(entry.seq, onSelect)}
      {...highlightHandlers(entityOf(entry), onHighlight)}
    >
      <LogEntryHead entry={entry} view={view} />
      <LogInterruption entry={entry} view={view} />
      <LogCause entry={entry} view={view} />
      <LogActedUpon entry={entry} view={view} />
      <LogDraws entry={entry} />
    </li>
  );
}
