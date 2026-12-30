import type { DamageCurve } from '../api/odds.ts';
import { AxisLine, LineOf, Mark, Picture, XTicks, type Axes } from './Chart.tsx';
import { quantityOf } from './facts.ts';
import { SumRow } from './SumTable.tsx';

/** One way a hit can turn out: how often of all hits, and its damage. */
interface Way {
  name: string;
  curve: DamageCurve;
  share: number;
}

/** How likely `x` is: the two halves of a split gaussian meet at its mode. */
export function splitDensity({ mode, left, right }: DamageCurve, x: number): number {
  const sd = x < mode ? left : right;
  return (Math.sqrt(2 / Math.PI) / (left + right)) * Math.exp(-(((x - mode) / sd) ** 2) / 2);
}

interface DamageChartProps {
  label: string;
  /** The average of all of it. */
  mean: number;
  curves: readonly Way[];
}

/** How likely each damage is, over all the ways a hit can turn out, with the likeliest of each and the average. */
export function DamageChart({ label, mean, curves }: DamageChartProps) {
  function density(x: number) {
    return curves.reduce((sum, { curve, share }) => sum + share * splitDensity(curve, x), 0);
  }
  const from = Math.min(...curves.map(({ curve }) => curve.mode - 3.5 * curve.left));
  const to = Math.max(...curves.map(({ curve }) => curve.mode + 3.5 * curve.right));
  const peak = Math.max(...curves.map(({ curve }) => density(curve.mode)));
  const axes: Axes = { x: [Math.max(0, from), to], y: [0, peak * 1.04] };
  return (
    <Picture label={label}>
      <AxisLine />
      <XTicks axes={axes} />
      {curves.map(({ name, curve }) => (
        <Mark key={name} axes={axes} at={curve.mode} name={name} />
      ))}
      <Mark axes={axes} at={mean} name="mean" low />
      <LineOf axes={axes} curve={density} />
    </Picture>
  );
}

/** The likeliest damage, and how far it spreads from there. */
export function SpreadRows({ curve: { mode, left, right } }: { curve: DamageCurve }) {
  return (
    <>
      <SumRow shown={quantityOf(mode, 'hp')}>its likeliest damage</SumRow>
      <SumRow shown={quantityOf(left, 'hp')}>spread below that (sd)</SumRow>
      <SumRow shown={quantityOf(right, 'hp')}>spread above that (sd)</SumRow>
    </>
  );
}
