import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';

/** The server's refusal of the entity's last action, while it shows. */
export function ActionError({ entity, error }: { entity: Resource; error: string | null }) {
  if (error === null) return null;
  return (
    <span className="form-error" role="alert">
      {resourceName(entity)}: {error}
    </span>
  );
}
