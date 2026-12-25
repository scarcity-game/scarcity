import type { LogChange, LogEntry } from '../log/types.ts';
import type { Resource } from '../resources/cache.ts';
import { field } from '../resources/fields.ts';

export const AREA = 'area:00000000-0000-4000-8000-000000000002';
export const ORBITER = 'entity:00000000-0000-4000-8000-000000000004';
export const RAT = 'entity:00000000-0000-4000-8000-000000000009';
export const PEBBLE = 'entity:00000000-0000-4000-8000-000000000005';

export function at(x: number, y: number) {
  return { x, y };
}

export function entity(
  id: string,
  x: number,
  y: number,
  extra: Record<string, unknown> = {},
): Resource {
  return {
    id,
    resourceKind: 'entity',
    version: 1,
    children: [],
    entityKind: 'mob',
    name: id.slice(-4),
    position: at(x, y),
    ...extra,
  };
}

export function world(...entities: Resource[]): Map<string, Resource> {
  return new Map<string, Resource>([
    [
      AREA,
      {
        id: AREA,
        resourceKind: 'area',
        version: 1,
        children: entities.map((entity) => entity.id),
        time: 0,
      },
    ],
    ...entities.map((entity) => [entity.id, entity] as [string, Resource]),
  ]);
}

/** The position an entity has in a set of resources, or null. */
export function positionIn(resources: ReadonlyMap<string, Resource>, id: string) {
  return field<{ x: number; y: number }>(resources.get(id), 'position') ?? null;
}

let nextSeq = 1;
export function resetSeq(start = 1) {
  nextSeq = start;
}

export function logEntry(kind: string, time: number, extra: Partial<LogEntry> = {}): LogEntry {
  const seq = nextSeq++;
  return {
    seq,
    area: AREA,
    time,
    kind,
    cause: null,
    root: seq,
    resource: null,
    draws: [],
    changes: [],
    ...extra,
  };
}

export function intent(time: number, resource = ORBITER, type = 'step') {
  return logEntry('intent', time, {
    resource,
    controller: { kind: 'service', principal: 'orbital' },
    actionSpec: { type },
  });
}

export function changed(id: string, x: number, y: number, version = 2): LogChange {
  return {
    id,
    type: 'entity',
    op: 'changed',
    version,
    state: { entityKind: 'mob', name: id.slice(-4), position: at(x, y) },
  };
}

interface StepEndSpec {
  time: number;
  id: string;
  to: { x: number; y: number };
  result: Record<string, unknown>;
  /** Where the entity's state is after the step; `to` by default. */
  state?: { x: number; y: number };
}

/** The end of a step: the entity's state is where the step stopped (`state`, by default `to`). */
export function stepEndWith({ time, id, to, result, state = to }: StepEndSpec) {
  return logEntry('action-end', time, {
    resource: id,
    actionInProgress: { type: 'step', params: { to }, start: time - 1, end: time },
    result,
    changes: [changed(id, state.x, state.y)],
  });
}

/** The end of a step that reached `to`. */
export function stepEnd(
  time: number,
  id: string,
  to: { x: number; y: number },
  result: Record<string, unknown>,
) {
  return stepEndWith({ time, id, to, result });
}

/** The end of a wait: the entity is where it was. */
export function waitEnd(time: number, id: string, x: number, y: number) {
  return logEntry('action-end', time, {
    resource: id,
    actionInProgress: { type: 'wait', params: { duration: 1 } },
    changes: [changed(id, x, y)],
  });
}
