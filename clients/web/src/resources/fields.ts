import type { ListedResource, Resource } from './cache.ts';

/**
 * The area's `activeEntity`: which entity currently has the turn, and who controls it.
 * The active entity can act this turn; the controller is a service (`principal`) or a user (`sub`).
 */
export interface ActiveEntity {
  /** The entity id. */
  entity: string;
  /** Who picks its actions, or `undefined` if there is no active entity. */
  controller?: {
    kind: string;
    principal?: string;
    sub?: string;
  };
}

/** Read the `activeEntity` field from an area resource. */
export function activeEntityOf(area: Resource | ListedResource): ActiveEntity | undefined {
  const active = area.activeEntity as Record<string, unknown> | undefined;
  if (!active || typeof active !== 'object') return undefined;
  const entity = active.entity;
  if (typeof entity !== 'string') return undefined;
  const controller = active.controller as Record<string, unknown> | undefined;
  const controllerDetails =
    controller && typeof controller === 'object'
      ? {
          kind: String(controller.kind),
          principal: typeof controller.principal === 'string' ? controller.principal : undefined,
          sub: typeof controller.sub === 'string' ? controller.sub : undefined,
        }
      : undefined;
  return { entity, controller: controllerDetails };
}

/**
 * The child counts for a listed resource (a game or area in a paged listing).
 * These replace the `children` array with counts per `resourceKind`.
 */
export interface ChildCounts {
  /** The number of child resources for each kind. */
  [kind: string]: number | undefined;
}

/** Read the `childCounts` field from a listed resource. */
export function childCountsOf(resource: ListedResource): ChildCounts | undefined {
  return resource.childCounts;
}
