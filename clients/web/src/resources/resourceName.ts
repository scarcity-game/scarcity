import type { ResourceBody } from './cache.ts';

/** What a resource is called: its name, else its id. */
export function resourceName(resource: ResourceBody): string {
  return typeof resource.name === 'string' ? resource.name : resource.id;
}
