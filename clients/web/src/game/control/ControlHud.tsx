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
  /** The selection on the map, which `strike` aims at. */
  selectedId: string | null;
  onSelect: (entityId: string) => void;
}

/** The controls for the entity the signed-in user plays: its frame, its actions, its items. */
export function ControlHud(props: Props) {
  const { own, view, centred, onCentre, move, selectedId, onSelect } = props;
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
          view={view}
          selectedId={selectedId}
          onSelect={onSelect}
        />
      </div>
    </div>
  );
}
