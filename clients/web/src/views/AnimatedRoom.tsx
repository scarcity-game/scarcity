import { useMemo, type ComponentProps } from 'react';
import { rangesOf } from '../components/ranges.ts';
import type { ShownRanges } from '../components/RangeRings.tsx';
import { RoomSvg } from '../components/RoomSvg.tsx';
import { useAnimationFrame, type AreaAnimation } from '../game/useAreaAnimation.ts';
import { isCreature } from '../inspector/Inspector.tsx';
import { useSheet } from '../inspector/useSheet.ts';
import { isRemembered } from '../resources/cache.ts';
import { numberField } from '../resources/fields.ts';
import { shownEntities, type AreaScene } from './areaScene.ts';

type Drawn = 'entities' | 'resources' | 'cells' | 'actedUpon' | 'now' | 'floor' | 'ranges';

interface AnimatedRoomProps extends Omit<ComponentProps<typeof RoomSvg>, Drawn> {
  scene: AreaScene;
  animation: AreaAnimation;
}

/**
 * The circles of the selected creature, from the sheet the panel beside the map reads. None for one out of sight, nor
 * in a replay: a sheet is of now.
 */
function useRanges({ view, live }: AreaScene, selectedId?: string | null): ShownRanges | undefined {
  const selected = selectedId ? view.get(selectedId) : undefined;
  const creature =
    live && selected && isCreature(selected) && !isRemembered(selected) ? selected : undefined;
  const sheet = useSheet(creature);
  const radius = numberField(creature, 'radius');
  const id = creature?.id;
  return useMemo(() => {
    if (!sheet || id === undefined || radius === undefined) return undefined;
    const ranges = rangesOf(sheet, radius);
    return ranges.length > 0 ? { id, ranges } : undefined;
  }, [sheet, id, radius]);
}

/** The map, on which each advance plays. Only it is drawn anew for a frame, never the panels beside it. */
export function AnimatedRoom({ scene, animation, ...room }: AnimatedRoomProps) {
  const { areaId, area, view, live } = scene;
  const frame = useAnimationFrame(animation, view);
  const { resources, actedUpon } = live ? frame : { resources: view, actedUpon: scene.actedUpon };
  const entities = useMemo(() => shownEntities(areaId, area, resources), [areaId, area, resources]);
  const ranges = useRanges(scene, room.selectedId);
  return (
    <RoomSvg
      {...room}
      ranges={ranges}
      entities={entities}
      resources={view}
      cells={scene.cells}
      floor={area?.floor}
      now={scene.now}
      actedUpon={actedUpon}
    />
  );
}
