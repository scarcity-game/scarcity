import { useCallback, useState } from 'react';
import { strikeOddsPath, throwOddsPath, type ThrowOdds } from '../../api/odds.ts';
import type { Option } from '../../api/options.ts';
import { PREFS } from '../../prefs/catalogue.ts';
import { usePreference } from '../../prefs/store.ts';
import type { Resource } from '../../resources/cache.ts';
import type { Point } from '../../resources/fields.ts';
import type { OnSetOut } from '../../views/useSetOut.ts';
import type { OwnEntity } from '../turn.ts';
import { DEFAULT_REST, type ItemChoice, type Means } from './SettingsWindow.tsx';
import { thingAt } from './approach.ts';
import { choicesOf, optionOf } from './choices.ts';
import type { Situation } from './deeds.ts';
import { orderOn, type Order } from './rightClick.ts';
import { targetOf, targetsOf } from './target.ts';
import { actsOn } from './thingActs.ts';
import { useActionPost, type OnPosted } from './useActionPost.ts';
import { useNavigation, type NavigationScene } from './useNavigation.ts';
import { useOdds } from './useOdds.ts';
import { useRestToFull } from './useRest.ts';

export interface ActionScene extends Omit<NavigationScene, 'missile'> {
  /** What the user's entity could do now. */
  options: readonly Option[];
  /** The selection on the map: the target, when it can be one. */
  selectedId: string | null;
  /** Shows the things of a stash, to choose from. */
  onStash: (stash: Resource) => void;
  /** Told when the entity is sent to take stairs. */
  onSetOut: OnSetOut;
}

/** The things carried that `type` could be done with, and the one chosen: the first until the user picks. */
function useItemChoice({ options, view }: ActionScene, type: string): ItemChoice {
  const [picked, setPicked] = useState<string | null>(null);
  const items = [...new Set(choicesOf(options, type, 'item', view).map(({ aim }) => aim))];
  const item = items.find(({ id }) => id === picked) ?? items[0];
  return { items, item, pick: setPicked };
}

interface Aiming {
  own: OwnEntity | null;
  target: Resource | undefined;
  missile: Resource | undefined;
}

/** What a strike of the target and a throw of `missile` at it would draw, as far as they can start now. */
function useTargetOdds({ own, target, missile }: Aiming, options: readonly Option[]) {
  const aim = { target: target?.id };
  function pathOf(
    option: Option | undefined,
    path: (own: string, params: Option['params']) => string,
  ) {
    return own?.myTurn && option && !option.refusal ? path(own.entity.id, option.params) : null;
  }
  const strike = pathOf(optionOf(options, 'strike', aim), (id, params) =>
    strikeOddsPath(id, String(params.target)),
  );
  const missiles = optionOf(options, 'throw', { ...aim, item: missile?.id });
  const thrown = pathOf(missiles, (id, params) =>
    throwOddsPath(id, String(params.target), String(params.item)),
  );
  const versions = `${own?.entity.version} ${target?.version} ${missile?.version}`;
  return { strike: useOdds(strike, versions), throw: useOdds<ThrowOdds>(thrown, versions) };
}

/** What the user's entity does by a right click on the map, and what it is told that one would do. */
function useOrders(own: OwnEntity | null, scene: ActionScene, missile: Resource | undefined) {
  const [click] = usePreference(PREFS.creatureClick);
  const { view, options } = scene;
  function orderFor(thing: Resource): Order | null {
    return own && thing.id !== own.entity.id
      ? orderOn(thing, { view, options, missile, click })
      : null;
  }
  /** What the windows offer to do with it. */
  function actsFor(thing: Resource): Order[] {
    return own && thing.id !== own.entity.id ? actsOn(thing, { options, missile }) : [];
  }
  /** At a point of the map: on what is there, else to go there. */
  function orderAt(point: Point): Order | null {
    const thing = own && thingAt(own.entity, point, view);
    return thing ? orderFor(thing) : { words: 'go there', goal: { point } };
  }
  return { orderFor, orderAt, actsFor };
}

/** What the entity could throw, drink and rest, and what the user chose of it. */
function useMeans(scene: ActionScene): Means {
  const missiles = useItemChoice(scene, 'throw');
  const draughts = useItemChoice(scene, 'drink');
  const [duration, onChange] = useState<number>(DEFAULT_REST);
  return { missiles, draughts, rest: { duration, onChange } };
}

/** Posting what the entity does, on its turn while it doesn't walk; tells when that is to take stairs. */
function useDoing(own: OwnEntity | null, walking: boolean, { area, onSetOut }: ActionScene) {
  const from = area?.id;
  const onPosted = useCallback<OnPosted>(
    ({ type, params }, entity) =>
      type === 'traverse' && from !== undefined
        ? onSetOut(entity, from, String(params.stairs))
        : undefined,
    [from, onSetOut],
  );
  return useActionPost(own?.entity, own?.myTurn === true && !walking, onPosted);
}

/** All that the user's own entity does, by its buttons, their keys, or the map. */
export function useOwnActions(own: OwnEntity | null, scene: ActionScene) {
  const { view, options, selectedId, onStash } = scene;
  const means = useMeans(scene);
  const missile = means.missiles.item;
  const navigation = useNavigation(own, { ...scene, missile: missile?.id });
  const action = useDoing(own, navigation.walking, scene);
  const resting = useRestToFull(action, view);
  const [wanted] = usePreference(PREFS.pickUp);
  const target = own ? targetOf(targetsOf(own.entity, view), selectedId) : undefined;
  const odds: Situation['odds'] = useTargetOdds({ own, target, missile }, options);
  const orders = useOrders(own, scene, missile);
  function give(order: Order | null) {
    if (order === null) return;
    if ('goal' in order) return navigation.go(order.goal);
    // An order to do something first ends a walk; given again, it is done.
    if (navigation.walking) return navigation.go(null);
    if ('stash' in order) onStash(order.stash);
    else if (action.ready && !resting.resting) action.post(order.spec);
  }
  return { means, ...means, ...orders, navigation, action, resting, wanted, target, odds, give };
}

export type OwnActions = ReturnType<typeof useOwnActions>;
