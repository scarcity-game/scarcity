import type { Option } from '../../api/options.ts';
import type { Resource } from '../../resources/cache.ts';
import type { OwnEntity } from '../turn.ts';
import { ActionGrid } from './ActionGrid.tsx';
import { optionOf } from './choices.ts';
import { textList } from './itemRules.ts';
import { TargetCard } from './TargetCard.tsx';
import { UnitFrame } from './UnitFrame.tsx';
import type { OwnActions } from './useOwnActions.ts';

interface OwnControlsProps {
  own: OwnEntity;
  view: ReadonlyMap<string, Resource>;
  /** What it could do now. */
  options: readonly Option[];
  /** The selection on the map: the target, when it can be one. */
  selectedId: string | null;
  /** The area's game time. */
  now: number | undefined;
  actions: OwnActions;
  /** Opens its character sheet. */
  onShow: () => void;
}

/** The entity the signed-in user plays, whom it is aimed at, and what it can do. */
export function OwnControls({ own, now, actions, onShow, ...rest }: OwnControlsProps) {
  const { view, options, selectedId } = rest;
  const { entity, myTurn } = own;
  const { target } = actions;
  const fights = textList(entity, 'actions').includes('strike');
  const { distance } = optionOf(options, 'strike', { target: target?.id }) ?? {};
  const selected = view.get(selectedId ?? '');
  return (
    <>
      <UnitFrame {...{ entity, myTurn, now }} onShow={onShow} />
      {fights && <TargetCard own={entity} {...{ target, distance, now }} />}
      <ActionGrid {...{ entity, myTurn, view, options, actions, selected }} />
    </>
  );
}
