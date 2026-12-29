/** `value[key]` if `value` is an object that has `key` itself, else undefined: the typed reader for a field of data no one has checked. */
export function field<T>(value: unknown, key: string): T | undefined {
  if (value && typeof value === 'object' && Object.hasOwn(value, key)) {
    return (value as Record<string, T>)[key];
  }
  return undefined;
}

/** `value[key]` when it is a number, else undefined. */
export function numberField(value: unknown, key: string): number | undefined {
  const found = field<unknown>(value, key);
  return typeof found === 'number' ? found : undefined;
}

/** `value[key]` when it is text, else undefined. */
export function textField(value: unknown, key: string): string | undefined {
  const found = field<unknown>(value, key);
  return typeof found === 'string' ? found : undefined;
}

/** `value[key]` when it is a list, else an empty one. */
export function listField(value: unknown, key: string): readonly unknown[] {
  const found = field<unknown>(value, key);
  return Array.isArray(found) ? found : [];
}

/** `value` when it is a number that can be drawn or shown, else undefined. */
export function finiteNumber(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}

/** A place in an area, in metres, y up. */
export interface Point {
  x: number;
  y: number;
}

/** `value` as a point, or null when it isn't one. */
export function pointOf(value: unknown): Point | null {
  const x = finiteNumber(field(value, 'x'));
  const y = finiteNumber(field(value, 'y'));
  return x === undefined || y === undefined ? null : { x, y };
}

/** Who decides what a resource does next (docs/actions.md, "Controllers"): a service (`principal`) or a user (`sub`). */
export interface Controller {
  kind: string;
  principal?: string;
  sub?: string;
}

/** The `controller` of an entity, or of an area's active one. */
export function controllerOf(holder: unknown): Controller | undefined {
  const controller = field<unknown>(holder, 'controller');
  const kind = textField(controller, 'kind');
  if (kind === undefined) return undefined;
  return {
    kind,
    principal: textField(controller, 'principal'),
    sub: textField(controller, 'sub'),
  };
}

/** What an entity is doing (docs/actions.md, "Actions"). */
export interface ActionInProgress {
  type?: string;
  timing?: string;
  params?: unknown;
  /** The game time it ends at. */
  end?: number;
}

/** The `actionInProgress` of an entity; undefined when it is idle. */
export function actionInProgressOf(entity: unknown): ActionInProgress | undefined {
  const action = field<unknown>(entity, 'actionInProgress');
  if (typeof action !== 'object' || action === null) return undefined;
  return {
    type: textField(action, 'type'),
    timing: textField(action, 'timing'),
    params: field(action, 'params'),
    end: finiteNumber(field(action, 'end')),
  };
}

/** The entity whose turn it is in an area (docs/actions.md, "Turns"). */
export interface ActiveEntity {
  entity: string;
  controller?: Controller;
}

/** The `activeEntity` of an area; undefined when nobody is active. */
export function activeEntityOf(area: unknown): ActiveEntity | undefined {
  const active = field<unknown>(area, 'activeEntity');
  const entity = textField(active, 'entity');
  return entity === undefined ? undefined : { entity, controller: controllerOf(active) };
}
