import type { ReactNode } from 'react';
import { formatNumber } from '../format/units.ts';

const WIDTH = 380;
const HEIGHT = 190;
const LEFT = 46;
const RIGHT = 10;
const TOP = 16;
const BOTTOM = 22;
const POINTS = 192;

type Range = readonly [from: number, to: number];

/** Where a chart's values are in the picture. */
export interface Axes {
  x: Range;
  y: Range;
}

function xAt({ x: [from, to] }: Axes, value: number): number {
  return LEFT + ((value - from) / (to - from)) * (WIDTH - LEFT - RIGHT);
}

function yAt({ y: [from, to] }: Axes, value: number): number {
  return HEIGHT - BOTTOM - ((value - from) / (to - from)) * (HEIGHT - TOP - BOTTOM);
}

/** Round values, about five of them, over `range`. */
export function ticksOver([from, to]: Range): number[] {
  const rough = (to - from) / 5;
  const power = 10 ** Math.floor(Math.log10(rough));
  const step = power * ([1, 2, 5, 10].find((each) => each * power >= rough) ?? 10);
  const first = Math.ceil(from / step - 1e-9);
  const count = Math.floor(to / step + 1e-9) - first + 1;
  return Array.from({ length: count }, (_, index) => (first + index) * step);
}

/** The line of `f` over `range`. */
function pathOf(axes: Axes, curve: (x: number) => number, [from, to]: Range = axes.x): string {
  const points = Array.from({ length: POINTS + 1 }, (_, index) => {
    const x = from + ((to - from) * index) / POINTS;
    return `${xAt(axes, x).toFixed(1)},${yAt(axes, curve(x)).toFixed(1)}`;
  });
  return `M${points.join('L')}`;
}

function percentText(share: number): string {
  return `${formatNumber(share * 100)}%`;
}

export function XTicks({ axes }: { axes: Axes }) {
  return ticksOver(axes.x).map((tick) => (
    <g key={tick}>
      <line
        className="chart-tick"
        {...{ x1: xAt(axes, tick), x2: xAt(axes, tick) }}
        {...{ y1: HEIGHT - BOTTOM, y2: HEIGHT - BOTTOM + 4 }}
      />
      <text x={xAt(axes, tick)} y={HEIGHT - 6} textAnchor="middle">
        {formatNumber(tick)}
      </text>
    </g>
  ));
}

function YLines({ axes }: { axes: Axes }) {
  return ticksOver(axes.y).map((tick) => (
    <g key={tick}>
      <line
        className="chart-grid"
        {...{ x1: LEFT, x2: WIDTH - RIGHT, y1: yAt(axes, tick), y2: yAt(axes, tick) }}
      />
      <text x={LEFT - 5} y={yAt(axes, tick) + 4} textAnchor="end">
        {percentText(tick)}
      </text>
    </g>
  ));
}

export function Picture({ label, children }: { label: string; children: ReactNode }) {
  return (
    <svg className="chart" viewBox={`0 0 ${WIDTH} ${HEIGHT}`} role="img" aria-label={label}>
      {children}
    </svg>
  );
}

/** The line along the bottom. */
export function AxisLine() {
  const y = HEIGHT - BOTTOM;
  return <line className="chart-axis" {...{ x1: LEFT, x2: WIDTH - RIGHT, y1: y, y2: y }} />;
}

export function LineOf({ axes, curve }: { axes: Axes; curve: (x: number) => number }) {
  return <path className="chart-line" d={pathOf(axes, curve)} />;
}

/** A value on the way along by its name, above the picture; a `low` one is dashed, and named at the bottom. */
export function Mark({
  axes,
  at,
  name,
  low,
}: {
  axes: Axes;
  at: number;
  name: string;
  low?: true;
}) {
  const x = xAt(axes, at);
  return (
    <>
      <path
        className={low ? 'chart-mark' : 'chart-deviation'}
        d={`M${x},${TOP}V${HEIGHT - BOTTOM}`}
      />
      {low ? (
        <text className="chart-mark-text" x={x + 6} y={HEIGHT - BOTTOM - 8}>
          {name}
        </text>
      ) : (
        <text x={x} y={TOP - 5} textAnchor="middle">
          {name}
        </text>
      )}
    </>
  );
}

interface CurveChartProps {
  /** What is on the way along; the way up is a share. */
  name: string;
  curve: (x: number) => number;
  /** Where the creature is on it. */
  at: number;
  /** The way along that the curve is drawn for, at the least. */
  scale: number;
  /** The slope it starts with, for a dashed line: how it would go on without diminishing. */
  slope?: number;
}

/** A curve that starts from 0, with where the creature is on it. */
export function CurveChart({ name, curve, at, scale, slope }: CurveChartProps) {
  const far = Math.max(scale, at * 1.5);
  const axes: Axes = { x: [0, far], y: [0, curve(far) * 1.05] };
  const [x, y] = [xAt(axes, at), yAt(axes, curve(at))];
  const text = `${name} ${formatNumber(at)}: ${percentText(curve(at))}`;
  const straight = slope && Math.min(far, axes.y[1] / slope);
  return (
    <Picture label={text}>
      <YLines axes={axes} />
      <XTicks axes={axes} />
      {straight && (
        <path className="chart-straight" d={pathOf(axes, (each) => each * slope, [0, straight])} />
      )}
      <path className="chart-line" d={pathOf(axes, curve)} />
      <path className="chart-mark" d={`M${LEFT},${y}H${x}V${HEIGHT - BOTTOM}`} />
      <circle className="chart-point" cx={x} cy={y} r={5} />
      <text
        className="chart-mark-text"
        {...(x > WIDTH * 0.6 ? { x: x - 8, textAnchor: 'end' } : { x: x + 10 })}
        y={y + 20}
      >
        {text}
      </text>
    </Picture>
  );
}

interface BellChartProps {
  label: string;
  mean: number;
  sd: number;
  /** What is above it, a hit, is filled. */
  threshold: number;
  /** What is above it, a crushing hit, is filled more. */
  crushing: number;
}

/** The mean, and one and two standard deviations from it. */
function Deviations({ axes, mean, sd }: { axes: Axes; mean: number; sd: number }) {
  return [-2, -1, 0, 1, 2].map((away) => {
    const x = xAt(axes, mean + away * sd);
    return (
      <g key={away}>
        <line
          className={away === 0 ? 'chart-mean' : 'chart-deviation'}
          {...{ x1: x, x2: x, y1: TOP, y2: HEIGHT - BOTTOM }}
        />
        <text x={x} y={TOP - 5} textAnchor="middle">
          {away === 0 ? 'mean' : `${away > 0 ? '+' : '−'}${Math.abs(away)} sd`}
        </text>
      </g>
    );
  });
}

/** What is above `from`, filled. */
function Above({ axes, curve, from }: { axes: Axes; curve: (x: number) => number; from: number }) {
  if (from >= axes.x[1]) return null;
  return (
    <path
      className="chart-above"
      d={`${pathOf(axes, curve, [from, axes.x[1]])}V${yAt(axes, 0)}H${xAt(axes, from)}Z`}
    />
  );
}

/** Where a crushing hit begins. */
function Crushing({ x, base }: { x: number; base: number }) {
  if (x > WIDTH - RIGHT) return null;
  return (
    <>
      <path className="chart-mark" d={`M${x},${TOP}V${base}`} />
      <text
        className="chart-mark-text"
        {...(x > WIDTH * 0.8 ? { x: x - 6, textAnchor: 'end' } : { x: x + 6 })}
        y={TOP + 14}
      >
        crushing
      </text>
    </>
  );
}

/** Where a miss ends and a hit begins. */
function Threshold({ x, base }: { x: number; base: number }) {
  return (
    <>
      <path className="chart-mark" d={`M${x},${TOP}V${base}`} />
      <text className="chart-mark-text" x={x - 6} y={base - 8} textAnchor="end">
        miss
      </text>
      <text className="chart-mark-text" x={x + 6} y={base - 8}>
        hit
      </text>
    </>
  );
}

/** A gaussian: its mean, one and two standard deviations, and what is above the thresholds. */
export function BellChart({ label, mean, sd, threshold, crushing }: BellChartProps) {
  const from = Math.min(mean - 3.2 * sd, threshold);
  const to = Math.max(mean + 3.2 * sd, threshold);
  const axes: Axes = { x: [from, to], y: [0, 1.04] };
  function density(x: number) {
    return Math.exp(-(((x - mean) / sd) ** 2) / 2);
  }
  const base = yAt(axes, 0);
  return (
    <Picture label={label}>
      <Above axes={axes} curve={density} from={threshold} />
      <Above axes={axes} curve={density} from={crushing} />
      <AxisLine />
      <XTicks axes={axes} />
      <Deviations {...{ axes, mean, sd }} />
      <path className="chart-line" d={pathOf(axes, density)} />
      <Threshold x={xAt(axes, threshold)} base={base} />
      <Crushing x={xAt(axes, crushing)} base={base} />
    </Picture>
  );
}
