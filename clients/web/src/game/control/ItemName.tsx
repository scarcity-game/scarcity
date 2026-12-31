import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';

/** An item's name in a list: it opens the item's own window. */
export function ItemName({ item, onOpen }: { item: Resource; onOpen: (id: string) => void }) {
  return (
    <button type="button" className="item-name" onClick={() => onOpen(item.id)}>
      {resourceName(item)}
    </button>
  );
}
