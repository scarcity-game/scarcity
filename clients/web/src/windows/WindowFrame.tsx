import { useRef, type CSSProperties, type PointerEvent, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { WindowActions } from './WindowActions.tsx';
import type { Place, Windows } from './useWindows.ts';

const DRAG_THRESHOLD_PX = 4; // less is a click on the title
/** How much of a window stays on the screen, so that it can be dragged back. */
const KEPT_PX = 60;
/** Where an expanded one goes: beside its column, each a little lower than the one before. */
const EXPANDED = { width: 424, top: 8, lower: 28, steps: 8 };

export interface WindowFrameProps {
  /** Its key among the `windows`. */
  name: string;
  title: string;
  icon?: ReactNode;
  /** What it is called to a screen reader, when not by its title. */
  label?: string;
  windows: Pick<Windows, 'placeOf' | 'move' | 'layerOf' | 'raise' | 'popupOf' | 'popOut'>;
  onClose: () => void;
  /** Puts it back where it came from, when that isn't its column. */
  onDock?: () => void;
  /** Gives it a browser window, when that takes more than the window itself. */
  onPopOut?: () => void;
  /** Buttons beside the title. */
  extra?: ReactNode;
  children: ReactNode;
}

interface Drag {
  pointerId: number;
  /** Where the pointer took the title, and the frame's corner then, on the page. */
  from: Place;
  corner: Place;
  moved: boolean;
}

/** The screen the windows float over. */
function screenOf(frame: Element): DOMRect {
  return (frame.closest('.app-main') ?? document.body).getBoundingClientRect();
}

function clamp(value: number, max: number): number {
  return Math.round(Math.max(0, Math.min(value, max)));
}

/** Where the frame goes with the pointer at `now`. */
function draggedTo({ from, corner }: Drag, now: Place, screen: DOMRect): Place {
  return {
    x: clamp(corner.x + now.x - from.x - screen.left, screen.width - KEPT_PX),
    y: clamp(corner.y + now.y - from.y - screen.top, screen.height - KEPT_PX),
  };
}

function pointerOf(event: PointerEvent): Place {
  return { x: event.clientX, y: event.clientY };
}

/** Dragging by the title; the first move undocks. */
function useDrag(move: (place: Place) => void) {
  const frame = useRef<HTMLElement>(null);
  const drag = useRef<Drag | null>(null);
  function onPointerDown(event: PointerEvent<HTMLElement>) {
    if (event.button !== 0 || !frame.current) return;
    const { left, top } = frame.current.getBoundingClientRect();
    const { pointerId } = event;
    const from = pointerOf(event);
    drag.current = { pointerId, from, corner: { x: left, y: top }, moved: false };
    event.currentTarget.setPointerCapture?.(pointerId);
  }
  function onPointerMove(event: PointerEvent<HTMLElement>) {
    const held = drag.current;
    if (held?.pointerId !== event.pointerId || !frame.current) return;
    const now = pointerOf(event);
    held.moved ||= Math.hypot(now.x - held.from.x, now.y - held.from.y) >= DRAG_THRESHOLD_PX;
    if (held.moved) move(draggedTo(held, now, screenOf(frame.current)));
  }
  function end() {
    drag.current = null;
  }
  return {
    frame,
    handle: { onPointerDown, onPointerMove, onPointerUp: end, onPointerCancel: end },
  };
}

/** Where the frame goes when it is expanded. */
function expandedTo(frame: Element, layer: number): Place {
  const screen = screenOf(frame);
  const left = frame.getBoundingClientRect().left - screen.left - EXPANDED.width;
  return {
    x: clamp(left, screen.width - KEPT_PX),
    y: EXPANDED.top + EXPANDED.lower * (layer % EXPANDED.steps),
  };
}

function placed(place: Place | undefined, layer: number): CSSProperties | undefined {
  if (!place) return undefined;
  // A smaller window than the one it was left in still shows some of it.
  return {
    left: `min(${place.x}px, 100% - ${KEPT_PX}px)`,
    top: `min(${place.y}px, 100% - ${KEPT_PX}px)`,
    zIndex: 10 + layer,
    // For a window whose height makes room for what is under its top (the chat's).
    ['--window-top' as string]: `${place.y}px`,
  };
}

type BarProps = Omit<WindowFrameProps, 'children'> & {
  onExpand: () => void;
  handle: ReturnType<typeof useDrag>['handle'];
};

/** The title, to drag by, and the buttons. */
function WindowBar(props: BarProps) {
  const { name, title, icon, label = title, windows, onClose, extra, handle } = props;
  const { onDock = () => windows.move(name, null), onPopOut, onExpand } = props;
  const floats = windows.placeOf(name) !== undefined;
  return (
    <header className="window-bar">
      <h3
        className="window-title"
        title={`Drag to move, double click to ${floats ? 'put back' : 'expand'}`}
        onDoubleClick={floats ? onDock : onExpand}
        {...handle}
      >
        {icon}
        {title}
      </h3>
      {extra}
      <WindowActions
        {...{ label, onClose }}
        {...(floats ? { onDock } : { onExpand })}
        onPopOut={onPopOut ?? (() => windows.popOut(name, title))}
      />
    </header>
  );
}

/**
 * A window: docked in its column until it is expanded or dragged off by its title, then floating over the page, the map
 * too, until it is put back. In a browser window of its own there is nothing of it here.
 */
export function WindowFrame({ children, ...props }: WindowFrameProps) {
  const { name, title, label = title, windows } = props;
  const { frame, handle } = useDrag((place) => windows.move(name, place));
  const popup = windows.popupOf(name);
  if (popup) return createPortal(<div className="window-body">{children}</div>, popup);
  const place = windows.placeOf(name);
  const layer = windows.layerOf(name);
  function expand() {
    if (frame.current) windows.move(name, expandedTo(frame.current, layer));
  }
  return (
    <section
      ref={frame}
      className={place ? 'window floating' : 'window'}
      aria-label={label}
      data-window={name.split(' ')[0]}
      style={placed(place, layer)}
      onPointerDownCapture={() => windows.raise(name)}
    >
      <WindowBar {...props} handle={handle} onExpand={expand} />
      <div className="window-body">{children}</div>
    </section>
  );
}
