// What a right click on the map does. A left click never acts: it only selects.
import type { ActionSpec } from '../../api/intents.ts';
import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import { resourceName } from '../../resources/resourceName.ts';
import { isStash } from '../../sprites/stashLook.ts';
import { goalOf, isCreature, isStairs, type Goal } from './approach.ts';
import { optionOf } from './choices.ts';
import type { CreatureClick } from './creatureClick.ts';

/** One order: something to post, somewhere to go, or a stash of several things to choose from. */
export type Order = { words: string } & (
  { spec: ActionSpec } | { goal: Goal } | { stash: Resource }
);

export interface Means {
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  /** What is chosen to throw. */
  missile: Resource | undefined;
  click: CreatureClick;
}

/** The order to post `option`, if it can start now. */
function doing(option: Option | undefined, words: string): Order | null {
  if (option === undefined || option.refusal !== undefined) return null;
  const { type, params } = option;
  return { words, spec: { type, params } };
}

function going(thing: Resource, words: string): Order | null {
  const goal = goalOf(thing);
  return goal && { words, goal };
}

function onCreature(creature: Resource, { options, missile, click }: Means): Order | null {
  const target = creature.id;
  const now =
    click === 'throw' && missile
      ? doing(
          optionOf(options, 'throw', { target, item: missile.id }),
          `throw ${resourceName(missile)}`,
        )
      : doing(
          click === 'strike' || click === 'throw'
            ? optionOf(options, 'strike', { target })
            : undefined,
          'strike',
        );
  return now ?? going(creature, 'go up to it');
}

function onStash(stash: Resource, { view, options }: Means): Order | null {
  const near = stash.children.filter((item) => optionOf(options, 'pick-up', { item }));
  const [first, ...others] = near;
  if (first === undefined) return going(stash, 'go there');
  if (others.length > 0) return { words: 'choose what to pick up', stash };
  const item = view.get(first);
  const words = item ? `pick up ${resourceName(item)}` : 'pick it up';
  return doing(optionOf(options, 'pick-up', { item: first }), words);
}

/** The order a right click on `thing` gives; null for what is only part of the place, or without one to give. */
export function orderOn(thing: Resource, means: Means): Order | null {
  if (isCreature(thing)) return onCreature(thing, means);
  if (isStash(thing)) return onStash(thing, means);
  if (!isStairs(thing)) return null;
  const option = optionOf(means.options, 'traverse', { stairs: thing.id });
  return doing(option, 'take the stairs') ?? going(thing, 'go there');
}
