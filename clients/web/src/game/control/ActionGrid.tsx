import { useState } from 'react';
import { strikeOddsPath, throwOddsPath, type ThrowOdds } from '../../api/odds.ts';
import type { Option } from '../../api/options.ts';
import { CommandButton } from '../../keys/CommandButton.tsx';
import type { Resource } from '../../resources/cache.ts';
import { WaitAction } from '../WaitControl.tsx';
import { ActionSettings, DEFAULT_REST, type ItemChoice } from './ActionSettings.tsx';
import { ActionStatus } from './ActionStatus.tsx';
import { choicesOf, optionOf } from './choices.ts';
import { deedsOf, type Deed, type Situation } from './deeds.ts';
import { textList } from './itemRules.ts';
import { useActionPost, type ActionPost } from './useActionPost.ts';
import type { Navigation } from './useNavigation.ts';
import { useOdds } from './useOdds.ts';
import { useRestToFull } from './useRest.ts';

interface ActionGridProps {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  navigation: Navigation;
  /** Whom it is aimed at. */
  target: Resource | undefined;
}

/** The things carried that `type` could be done with, and the one chosen: the first until the user picks. */
function useItemChoice({ options, view }: ActionGridProps, type: string): ItemChoice {
  const [picked, setPicked] = useState<string | null>(null);
  const items = [...new Set(choicesOf(options, type, 'item', view).map(({ aim }) => aim))];
  const item = items.find(({ id }) => id === picked) ?? items[0];
  return { items, item, pick: setPicked };
}

/** What a strike of the target and a throw of `missile` at it would draw, as far as they can start now. */
function useTargetOdds(props: ActionGridProps, missile: Resource | undefined): Situation['odds'] {
  const { entity, myTurn, options, target } = props;
  const aim = { target: target?.id };
  function pathOf(option: Option | undefined, path: (params: Option['params']) => string) {
    return myTurn && option && !option.refusal ? path(option.params) : null;
  }
  const strike = pathOf(optionOf(options, 'strike', aim), (params) =>
    strikeOddsPath(entity.id, String(params.target)),
  );
  const missiles = optionOf(options, 'throw', { ...aim, item: missile?.id });
  const thrown = pathOf(missiles, (params) =>
    throwOddsPath(entity.id, String(params.target), String(params.item)),
  );
  const versions = `${entity.version} ${target?.version} ${missile?.version}`;
  return { strike: useOdds(strike, versions), throw: useOdds<ThrowOdds>(thrown, versions) };
}

/** What a press of the button does; null while it can't be. */
function actOf({ spec, run }: Deed, { ready, post }: ActionPost, held: boolean) {
  if (run) return run;
  return spec && ready && !held ? () => post(spec) : null;
}

function useActions(props: ActionGridProps) {
  const { entity, myTurn, view, options, navigation, target } = props;
  const action = useActionPost(entity, myTurn && !navigation.walking);
  const missiles = useItemChoice(props, 'throw');
  const draughts = useItemChoice(props, 'drink');
  const [restFor, setRestFor] = useState<number>(DEFAULT_REST);
  const resting = useRestToFull(action, view);
  const odds = useTargetOdds(props, missiles.item);
  const deeds = deedsOf({
    ...{ entity, view, options, target, odds, restFor, resting, go: navigation },
    ...{ missile: missiles.item, draught: draughts.item },
  });
  return {
    action,
    deeds,
    missiles,
    draughts,
    resting,
    rest: { duration: restFor, onChange: setRestFor },
  };
}

function Buttons(props: { deeds: Deed[]; action: ActionPost; held: boolean }) {
  const { deeds, action, held } = props;
  return (
    <div className="action-grid" role="toolbar" aria-label="Actions">
      {deeds.map((deed) => (
        <CommandButton
          key={deed.command}
          {...{ command: deed.command, label: deed.label, hint: deed.hint }}
          {...{ title: deed.title, pressed: deed.pressed }}
          onAct={actOf(deed, action, held)}
        />
      ))}
    </div>
  );
}

/**
 * What the entity can do. **Every action keeps its place:** one that can't be done now is dimmed and says why. What
 * can be done is the server's to say.
 */
export function ActionGrid(props: ActionGridProps) {
  const { entity, myTurn, navigation } = props;
  const { action, deeds, missiles, draughts, resting, rest } = useActions(props);
  const actions = textList(entity, 'actions');
  const fights = actions.includes('strike');
  const rests = actions.includes('rest');
  return (
    <>
      <Buttons {...{ deeds, action }} held={resting.resting} />
      {!rests && actions.includes('wait') && (
        <WaitAction {...{ entity, myTurn }} held={navigation.walking} />
      )}
      <ActionSettings
        missiles={fights ? missiles : null}
        draughts={fights ? draughts : null}
        rest={rests ? rest : null}
      />
      <ActionStatus
        {...{ entity, myTurn, navigation }}
        rested={resting.stopped}
        error={action.error}
      />
    </>
  );
}
