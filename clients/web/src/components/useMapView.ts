import { useRef, useState, type KeyboardEvent, type PointerEvent, type WheelEvent } from 'react';
import {
  FOLLOW_ZOOM,
  boxString,
  centreBox,
  centreOf,
  panBox,
  pixelsPerUnit,
  unitAt,
  zoomBox,
  type Box,
  type Point,
  type Rect,
} from './viewport.ts';

const DRAG_THRESHOLD_PX = 4; // a pointer that moves less than this is a click
const KEY_STEP = 0.1; // of the view's size, per arrow key
const ZOOM_STEP = 1.25;
const NO_RECT: Rect = { left: 0, top: 0, width: 0, height: 0 };

interface Drag {
  pointerId: number;
  x: number;
  y: number;
  moved: boolean;
}

/** Pans by what the pointer moved since the last step; takes the pointer once a drag begins. */
function dragStep(
  drag: Drag | null,
  event: PointerEvent<SVGSVGElement>,
  panByPixels: (dx: number, dy: number) => void,
) {
  if (!drag || drag.pointerId !== event.pointerId) return;
  if (!drag.moved && Math.hypot(event.clientX - drag.x, event.clientY - drag.y) < DRAG_THRESHOLD_PX)
    return;
  if (!drag.moved) event.currentTarget.setPointerCapture?.(event.pointerId);
  drag.moved = true;
  panByPixels(event.clientX - drag.x, event.clientY - drag.y);
  drag.x = event.clientX;
  drag.y = event.clientY;
}

/** Drag-to-pan. A drag that moved swallows the click that ends it, so it never selects or clears. */
function useDragPan(panByPixels: (dx: number, dy: number) => void) {
  const drag = useRef<Drag | null>(null);
  const swallowClick = useRef(false);
  function onPointerDown(event: PointerEvent<SVGSVGElement>) {
    if (event.button !== 0) return;
    swallowClick.current = false;
    drag.current = { pointerId: event.pointerId, x: event.clientX, y: event.clientY, moved: false };
  }
  function onPointerMove(event: PointerEvent<SVGSVGElement>) {
    dragStep(drag.current, event, panByPixels);
  }
  function onPointerEnd() {
    if (drag.current?.moved) swallowClick.current = true;
    drag.current = null;
  }
  function onClickCapture(event: { stopPropagation: () => void }) {
    if (!swallowClick.current) return;
    swallowClick.current = false;
    event.stopPropagation();
  }
  return {
    onPointerDown,
    onPointerMove,
    onPointerUp: onPointerEnd,
    onPointerCancel: onPointerEnd,
    onClickCapture,
  };
}

const ARROWS: Record<string, [number, number]> = {
  ArrowLeft: [-1, 0],
  ArrowRight: [1, 0],
  ArrowUp: [0, -1],
  ArrowDown: [0, 1],
};

interface ViewActions {
  panByUnits: (dx: number, dy: number) => void;
  zoomAround: (factor: number, focus?: Point) => void;
  fit: () => void;
}

/**
 * Arrow keys pan (unless `arrows` is off), `+`/`-` zoom, `0` fits; returns whether the key was
 * one of them.
 */
function viewKey(key: string, box: Box, actions: ViewActions, arrows: boolean): boolean {
  const arrow = arrows ? ARROWS[key] : undefined;
  if (arrow) actions.panByUnits(arrow[0] * box.w * KEY_STEP, arrow[1] * box.h * KEY_STEP);
  else if (key === '+' || key === '=') actions.zoomAround(ZOOM_STEP);
  else if (key === '-') actions.zoomAround(1 / ZOOM_STEP);
  else if (key === '0') actions.fit();
  else return false;
  return true;
}

/** What the view centres on: the followed entity's point, and how to stop following it. */
export interface MapFollow {
  point: Point;
  /** How far round the point to show, in user units (the entity's `vision`); absent: `FOLLOW_ZOOM`. */
  radius?: number;
  /** Changes when following (re)starts, as a Centre press does: the user's zoom is dropped then. */
  framing?: string;
  stop: () => void;
}

/** The size following starts at: the radius framed on the view's shorter side, else magnified. */
function followSize(base: Box, follow: MapFollow): Box {
  const radius = follow.radius;
  if (radius !== undefined && radius > 0) return { x: 0, y: 0, w: 2 * radius, h: 2 * radius };
  return zoomBox(base, base, FOLLOW_ZOOM, centreOf(base));
}

/** The user's box, dropped when following (re)starts so the view frames the entity afresh. */
function useCustomBox(follow: MapFollow | null) {
  const [custom, setCustom] = useState<Box | null>(null);
  const framing = follow?.framing;
  const [framed, setFramed] = useState(framing);
  if (framing !== framed) {
    setFramed(framing);
    if (framing !== undefined) setCustom(null);
  }
  return [framing !== framed && framing !== undefined ? null : custom, setCustom] as const;
}

function useViewState(base: Box, follow: MapFollow | null) {
  const [custom, setCustom] = useCustomBox(follow);
  // Following centres the view on the entity at the user's zoom (framed to its vision, or
  // magnified, when it was fitted).
  const sized = custom ?? (follow ? followSize(base, follow) : base);
  const box = follow ? centreBox(sized, follow.point) : sized;
  function edit(updateFn: (b: Box) => Box) {
    setCustom(updateFn(box));
  }
  const actions: ViewActions = {
    // A manual pan ends following; zooming keeps it.
    panByUnits: (dx, dy) => {
      follow?.stop();
      edit((box) => panBox(box, base, dx, dy));
    },
    zoomAround: (factor, focus) =>
      edit((box) => zoomBox(box, base, factor, focus ?? centreOf(box))),
    fit: () => {
      follow?.stop();
      setCustom(null);
    },
  };
  return { box, isFitted: custom === null && follow === null, actions };
}

/**
 * The map's view: a viewBox the user pans (drag, arrow keys) and zooms (wheel and trackpad pinch,
 * plus and minus keys, the buttons). No custom box means fitted: the whole room, following its size.
 * `arrowKeys: false` leaves the arrows to someone else (the user's character steps with them).
 */
export function useMapView(base: Box, follow: MapFollow | null = null, arrowKeys = true) {
  const { box, isFitted, actions } = useViewState(base, follow);
  const svgRef = useRef<SVGSVGElement>(null);
  function rectOf() {
    return svgRef.current?.getBoundingClientRect() ?? NO_RECT;
  }
  const drag = useDragPan((dx, dy) => {
    const ppu = pixelsPerUnit(rectOf(), box);
    actions.panByUnits(-dx / ppu, -dy / ppu);
  });
  function onWheel(event: WheelEvent<SVGSVGElement>) {
    const focus = unitAt(rectOf(), box, { x: event.clientX, y: event.clientY });
    actions.zoomAround(Math.exp(-event.deltaY * 0.002), focus);
  }
  function onKeyDown(event: KeyboardEvent<SVGSVGElement>) {
    if (viewKey(event.key, box, actions, arrowKeys)) event.preventDefault();
  }
  return {
    viewBox: boxString(box),
    /** The point under a client (screen) position, in the SVG's user units. */
    unitAt: (client: Point) => unitAt(rectOf(), box, client),
    svgProps: { ref: svgRef, ...drag, onWheel, onKeyDown },
    zoomIn: () => actions.zoomAround(ZOOM_STEP),
    zoomOut: () => actions.zoomAround(1 / ZOOM_STEP),
    fit: actions.fit,
    isFitted,
  };
}
