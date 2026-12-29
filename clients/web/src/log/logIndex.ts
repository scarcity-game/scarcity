import { textField } from '../resources/fields.ts';
import { dieResult } from './results.ts';
import type { LogEntry } from './types.ts';

/** What a tab's scrolling and windowing need of its rows. */
export interface RowIndex {
  rows: readonly unknown[];
  /** seq -> its (first) row */
  rowOfSeq: ReadonlyMap<number, number>;
}

/**
 * The log as the panel shows it: flat, one row per entry in log order (seq),
 * each one thing that happened at one game time. What caused an entry is a
 * link on its row, not a place in a tree.
 */
export interface LogIndex {
  rows: LogEntry[];
  /** seq -> its row */
  rowOfSeq: Map<number, number>;
  /** entity id -> the latest `name` seen in the entries' changes */
  names: Map<string, string>;
  /** dead creature's id -> the corpse it left */
  corpses: Map<string, string>;
}

/** The dead creature and its corpse, of a `die` that left one. */
function corpseOf(entry: LogEntry): [string, string] | null {
  if (entry.loggedEffect?.type !== 'die') return null;
  const dead = textField(entry.loggedEffect.params, 'target');
  const { corpse } = dieResult(entry);
  return dead !== undefined && corpse !== undefined ? [dead, corpse] : null;
}

export function buildLogIndex(entries: readonly LogEntry[]): LogIndex {
  const rows = [...entries].sort((entryA, entryB) => entryA.seq - entryB.seq);
  const rowOfSeq = new Map(rows.map((entry, row) => [entry.seq, row]));
  const names = new Map<string, string>();
  const corpses = new Map<string, string>();
  for (const entry of rows) {
    const corpse = corpseOf(entry);
    if (corpse) corpses.set(...corpse);
    for (const change of entry.changes ?? []) {
      const name = change.state?.name;
      if (typeof name === 'string') names.set(change.id, name);
    }
  }
  return { rows, rowOfSeq, names, corpses };
}

/** What an entry without `category`, `type` or `level` reads as (docs/log.md, "Messages"). */
export const DEFAULT_CATEGORY = 'game';
export const DEFAULT_TYPE = 'event';
export const DEFAULT_LEVEL = 2;

export function categoryOf(entry: LogEntry): string {
  return entry.category ?? DEFAULT_CATEGORY;
}
export function levelOf(entry: LogEntry): number {
  return entry.level ?? DEFAULT_LEVEL;
}

export interface MessageFilter {
  category: string;
  minLevel: number;
  /** Shown whatever their level: entries the player went to by a cause link. */
  revealed: ReadonlySet<number>;
  /** The replay's entry, shown whatever its level. */
  currentSeq: number | null;
}

/** The rows of one category at or above a minimum level, and how many the category has in all. */
export interface FilteredIndex {
  index: LogIndex;
  total: number;
}

/** The index of a tab: its category's rows from `minLevel` up (plus revealed ones); names are kept. */
export function filterIndex(full: LogIndex, filter: MessageFilter): FilteredIndex {
  const inCategory = full.rows.filter((entry) => categoryOf(entry) === filter.category);
  function shown(entry: LogEntry) {
    return (
      levelOf(entry) >= filter.minLevel ||
      filter.revealed.has(entry.seq) ||
      entry.seq === filter.currentSeq
    );
  }
  const rows = inCategory.filter((entry) => shown(entry));
  const rowOfSeq = new Map(rows.map((entry, row) => [entry.seq, row]));
  return {
    index: { rows, rowOfSeq, names: full.names, corpses: full.corpses },
    total: inCategory.length,
  };
}
