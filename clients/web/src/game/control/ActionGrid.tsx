import type { ReactNode } from 'react';
import type { Option } from '../../api/options.ts';
import { CommandButton } from '../../keys/CommandButton.tsx';
import type { Resource } from '../../resources/cache.ts';
import { WaitAction } from '../WaitControl.tsx';
import { ActionSettings } from './ActionSettings.tsx';
import { ActionStatus } from './ActionStatus.tsx';
import { deedsOf, type Deed } from './deeds.ts';
import { textList } from './itemRules.ts';
import { useShowWindow } from '../../windows/ShowWindow.ts';
import type { ActionPost } from './useActionPost.ts';
import type { OwnActions } from './useOwnActions.ts';

interface ActionGridProps {
  entity: Resource;
  myTurn: boolean;
  view: ReadonlyMap<string, Resource>;
  options: readonly Option[];
  actions: OwnActions;
  selected: Resource | undefined;
}

/** What a press of the button does; null while it can't be. */
function actOf({ spec, run }: Deed, { ready, post }: ActionPost, held: boolean) {
  if (run) return run;
  return spec && ready && !held ? () => post(spec) : null;
}

interface ButtonsProps {
  entity: Resource;
  deeds: Deed[];
  action: ActionPost;
  held: boolean;
  /** What they have to tell, in the room the last row leaves. */
  children: ReactNode;
}

function Buttons({ entity, deeds, action, held, children }: ButtonsProps) {
  const show = useShowWindow();
  return (
    <div className="action-grid" role="toolbar" aria-label="Actions">
      {deeds.map(({ aim, ...deed }) => (
        <CommandButton
          key={deed.command}
          {...{ command: deed.command, label: deed.label, hint: deed.hint }}
          {...{ title: deed.title, pressed: deed.pressed }}
          onAct={actOf(deed, action, held)}
          onExplain={aim && (() => show({ kind: 'odds', id: entity.id, ...aim }))}
        />
      ))}
      {children}
    </div>
  );
}

/**
 * What the entity can do. **Every action keeps its place:** one that can't be done now is dimmed and says why. What
 * can be done is the server's to say.
 */
export function ActionGrid({ entity, myTurn, view, options, actions, selected }: ActionGridProps) {
  const { navigation, action, resting, missiles, draughts, rest } = actions;
  const deeds = deedsOf({ ...actions, entity, view, options, selected });
  const own = textList(entity, 'actions');
  const fights = own.includes('strike');
  const rests = own.includes('rest');
  return (
    <>
      <Buttons {...{ entity, deeds, action }} held={resting.resting}>
        <ActionStatus {...{ entity, navigation }} rested={resting.stopped} error={action.error} />
      </Buttons>
      {!rests && own.includes('wait') && (
        <WaitAction {...{ entity, myTurn }} held={navigation.walking} />
      )}
      <ActionSettings
        missiles={fights ? missiles : null}
        draughts={fights ? draughts : null}
        rest={rests ? rest : null}
      />
    </>
  );
}
