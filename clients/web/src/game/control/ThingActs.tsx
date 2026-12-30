import { createContext, useContext } from 'react';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import type { Order } from './rightClick.ts';

export interface Acting {
  /** What the user's entity could do with a thing; nothing for itself, or while the user plays nobody. */
  actsFor: (thing: Resource) => Order[];
  /** It can act now; it can set out for somewhere at any time. */
  ready: boolean;
  give: (order: Order) => void;
}

/** What the windows offer; outside of a game that is played, nothing. */
export const ActingContext = createContext<Acting | null>(null);

/** The buttons of what can be done with `thing` from here: one that can't be done isn't there. */
export function ThingActs({ thing }: { thing: Resource }) {
  const acting = useContext(ActingContext);
  const orders = acting?.actsFor(thing) ?? [];
  if (acting === null || orders.length === 0) return null;
  return (
    <span className="item-buttons">
      {orders.map((order) => (
        <button
          key={order.words}
          type="button"
          disabled={'spec' in order && !acting.ready}
          aria-label={`${order.words}: ${resourceName(thing)}`}
          onClick={() => acting.give(order)}
        >
          {order.words}
        </button>
      ))}
    </span>
  );
}
