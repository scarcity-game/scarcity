import { useMemo, type ComponentProps } from 'react';
import { RoomSvg } from '../components/RoomSvg.tsx';
import { useAnimationFrame, type AreaAnimation } from '../game/useAreaAnimation.ts';
import { shownEntities, type AreaScene } from './areaScene.ts';

type Drawn = 'entities' | 'resources' | 'cells' | 'actedUpon' | 'now' | 'floor';

interface AnimatedRoomProps extends Omit<ComponentProps<typeof RoomSvg>, Drawn> {
  scene: AreaScene;
  animation: AreaAnimation;
}

/** The map, on which each advance plays. Only it is drawn anew for a frame, never the panels beside it. */
export function AnimatedRoom({ scene, animation, ...room }: AnimatedRoomProps) {
  const { areaId, area, view, live } = scene;
  const frame = useAnimationFrame(animation, view);
  const { resources, actedUpon } = live ? frame : { resources: view, actedUpon: scene.actedUpon };
  const entities = useMemo(() => shownEntities(areaId, area, resources), [areaId, area, resources]);
  return (
    <RoomSvg
      {...room}
      entities={entities}
      resources={view}
      cells={scene.cells}
      floor={area?.floor}
      now={scene.now}
      actedUpon={actedUpon}
    />
  );
}
