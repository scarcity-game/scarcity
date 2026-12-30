// What the user's entity could do with one thing: the buttons in its window, and beside it in a stash's.
import type { Option } from '../../api/options.ts';
import { isFixture } from '../../inspector/childOrder.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { goalOf, isCreature } from './approach.ts';
import { optionOf } from './choices.ts';
import type { Order } from './rightClick.ts';

/** The param that names the thing in the options of each action, in the order of the buttons. */
const ACTIONS: readonly { type: string; key: string; label: string }[] = [
  { type: 'strike', key: 'target', label: 'Strike' },
  { type: 'throw', key: 'target', label: 'Throw' },
  { type: 'bash', key: 'target', label: 'Bash' },
  { type: 'traverse', key: 'stairs', label: 'Take stairs' },
  { type: 'pick-up', key: 'item', label: 'Pick up' },
  { type: 'drink', key: 'item', label: 'Drink' },
  { type: 'equip', key: 'item', label: 'Equip' },
  { type: 'unequip', key: 'item', label: 'Unequip' },
  { type: 'drop', key: 'item', label: 'Drop' },
];

interface Around {
  options: readonly Option[];
  /** What is chosen to throw. */
  missile: Resource | undefined;
}

/** What can be done with `thing` from here, as the server says. */
function doable(thing: Resource, { options, missile }: Around): Order[] {
  return ACTIONS.flatMap(({ type, key, label }) => {
    const thrown = type === 'throw';
    const params = { [key]: thing.id, ...(thrown && { item: missile?.id }) };
    const option = optionOf(options, type, params);
    if (option === undefined || option.refusal !== undefined) return [];
    const words = thrown && missile ? `${label} ${resourceName(missile)}` : label;
    return [{ words, spec: { type, params: option.params } }];
  });
}

/** Up to a creature, as near as the user chose; to where anything else lies, unless it is in reach. */
function goingTo(thing: Resource, near: boolean): Order[] {
  if (thing.resourceKind !== 'entity' || near) return [];
  const goal = goalOf(thing);
  return goal ? [{ words: isCreature(thing) ? 'Approach' : 'Go there', goal }] : [];
}

/** Whether what lies in `stash` can be taken from here. */
function inReach(stash: Resource, options: readonly Option[]): boolean {
  return stash.children.some((item) => {
    const option = optionOf(options, 'pick-up', { item });
    return option !== undefined && option.refusal === undefined;
  });
}

/** What a click on each button of `thing` orders; nothing for what is only part of the place. */
export function actsOn(thing: Resource, around: Around): Order[] {
  if (isFixture(thing)) return [];
  const acts = doable(thing, around);
  const near = !isCreature(thing) && (acts.length > 0 || inReach(thing, around.options));
  return [...acts, ...goingTo(thing, near)];
}
