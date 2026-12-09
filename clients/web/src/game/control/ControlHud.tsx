import { useState } from 'react';
import type { Resource } from '../../resources/cache.ts';
import type { OwnEntity } from '../turn.ts';
import { ActionBar } from './ActionBar.tsx';
import { ItemsPanel, type ItemsPanelKind } from './ItemsPanel.tsx';
import { UnitFrame } from './UnitFrame.tsx';
import type { MoveMode } from './useMoveMode.ts';

interface Props {
  own: OwnEntity;
  view: ReadonlyMap<string, Resource>;
  /** The map is centred on the own entity. */
  centred: boolean;
  onCentre: () => void;
  move: MoveMode;
}

/** The controls for the entity the signed-in user plays: its frame, its actions, its items. */
export function ControlHud({ own, view, centred, onCentre, move }: Props) {
  const [openPanel, setOpenPanel] = useState<ItemsPanelKind | null>(null);
  function toggle(kind: ItemsPanelKind) {
    setOpenPanel((open) => (open === kind ? null : kind));
  }
  return (
    <div className="control-hud">
      {openPanel && (
        <ItemsPanel kind={openPanel} entity={own.entity} view={view} myTurn={own.myTurn} />
      )}
      <div className="control-hud-row">
        <UnitFrame entity={own.entity} myTurn={own.myTurn} centred={centred} onCentre={onCentre} />
        <ActionBar
          entity={own.entity}
          myTurn={own.myTurn}
          openPanel={openPanel}
          onTogglePanel={toggle}
          move={move}
        />
      </div>
    </div>
  );
}
