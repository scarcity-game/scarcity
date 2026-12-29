import type { Controller } from '../resources/fields.ts';

export interface LogDraw {
  for?: string;
  dist: string;
  value: unknown;
  [key: string]: unknown;
}
export interface LogChange {
  id: string;
  type: string;
  op: string;
  version?: number | null;
  state?: Record<string, unknown>;
  parent?: string;
}
/** A resource an effect acted upon that had an action in progress; `interrupted` is false for one in recovery. */
export interface LogActedUpon {
  resource: string;
  interrupted: boolean;
}
export interface LogAction {
  type: string;
  params?: Record<string, unknown>;
  start?: number;
  end?: number;
  timing?: string;
  seq?: number;
}
/** The kinds of entry this client knows (docs/log.md, "Kinds"). */
export type LogKind =
  | 'snapshot'
  | 'intent'
  | 'action-start'
  | 'action-progress'
  | 'action-end'
  | 'action-interrupted'
  | 'action-cancelled'
  | 'effect'
  | 'contact'
  | 'queue'
  | 'catch-up';
/** `category`, `type` and `level`: how the entry reads among the messages (docs/log.md, "Messages"). */
export interface LogEntry {
  seq: number;
  area: string;
  time: number;
  wallTime?: string;
  /** A `LogKind`, or one that a newer server added. */
  kind: string;
  category?: string;
  type?: string;
  level?: number;
  cause: number | null;
  root: number;
  advance?: number;
  resource: string | null;
  actionInProgress?: LogAction;
  loggedEffect?: { type: string; params?: Record<string, unknown> };
  actedUpon?: LogActedUpon[];
  result?: unknown;
  /** Who sent an `intent`. */
  controller?: Controller;
  actionSpec?: { type: string; params?: Record<string, unknown> };
  reported?: unknown;
  draws: LogDraw[];
  changes: LogChange[];
  /** False for one the user's character did not perceive, in the whole log served once it is dead. */
  perceived?: boolean;
}
export interface LogPage {
  entries: LogEntry[];
  first: number | null;
  last: number | null;
}
