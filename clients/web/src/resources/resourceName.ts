import type { ResourceBody } from './cache.ts';

/** What a resource is called in lists and headings: its name, else its kind, else its id. */
export function resourceName(resource: ResourceBody): string {
  if (typeof resource.name === 'string' && resource.name !== '') return resource.name;
  if (typeof resource.prototype === 'string') return resource.prototype;
  if (resource.resourceKind === 'cell' && typeof resource.kind === 'string') {
    return `${resource.kind} cell`;
  }
  return resource.id;
}
