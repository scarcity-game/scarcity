// What the page did while a measurement ran.
import type { CDPSession, Page } from '@playwright/test';
import { hottest, type Profile } from './hottest.ts';

interface Seen {
  /** Ms from each frame to the next. */
  gaps: number[];
  /** Ms of each task over 50 ms. */
  long: number[];
  /** Ms from each click or key to the frame that answers it. */
  inputs: number[];
}

/** Runs in the page: it notes the start of each frame, each long task and each input, until `on` is false. */
const WATCH = `(() => {
  const seen = { frames: [], long: [], inputs: [], on: true };
  window.seen = seen;
  const watch = (type, into, options) =>
    new PerformanceObserver((list) => {
      for (const entry of list.getEntries()) if (seen.on) into.push(entry.duration);
    }).observe({ type, ...options });
  watch('longtask', seen.long);
  watch('event', seen.inputs, { durationThreshold: 16 });
  const frame = (at) => {
    seen.frames.push(at);
    if (seen.on) requestAnimationFrame(frame);
  };
  requestAnimationFrame(frame);
})()`;
const REPORT = `(() => {
  const { frames, long, inputs } = window.seen;
  window.seen.on = false;
  return { gaps: frames.slice(1).map((at, i) => at - frames[i]), long, inputs };
})()`;

async function metricsOf(cdp: CDPSession): Promise<Map<string, number>> {
  const { metrics } = await cdp.send('Performance.getMetrics');
  return new Map(metrics.map(({ name, value }) => [name, value]));
}

export async function heapMb(cdp: CDPSession): Promise<number> {
  await cdp.send('HeapProfiler.collectGarbage');
  return (await metricsOf(cdp)).get('JSHeapUsedSize')! / 1e6;
}

/** The value that all but 5% of them are under. */
function p95(values: readonly number[]): number {
  const sorted = values.toSorted((first, second) => first - second);
  return sorted[Math.floor(0.95 * sorted.length)] ?? 0;
}

export function rounded(value: number): number {
  return Number(value.toFixed(value < 10 ? 1 : 0));
}

function framesPerSecond(gaps: readonly number[]): number {
  let ms = 0;
  for (const gap of gaps) ms += gap;
  return (1000 * gaps.length) / ms;
}

export interface Probe {
  page: Page;
  cdp: CDPSession;
  /** Also print where the script time goes. */
  profiling: boolean;
}

/** Runs `drive`, and says how the page kept up. */
export async function measure(probe: Probe, drive: () => Promise<void>): Promise<object> {
  const { page, cdp } = probe;
  await page.evaluate(WATCH);
  const before = await metricsOf(cdp);
  await driven(probe, drive);
  const after = await metricsOf(cdp);
  const { gaps, long, inputs } = await page.evaluate<Seen>(REPORT);
  function grown(metric: string): number {
    return after.get(metric)! - before.get(metric)!;
  }
  const seconds = grown('Timestamp');
  return {
    fps: rounded(framesPerSecond(gaps)),
    'frame p95 ms': rounded(p95(gaps)),
    'longest task ms': rounded(Math.max(0, ...long)),
    'slowest input ms': rounded(Math.max(0, ...inputs)),
    'main thread %': rounded((100 * grown('TaskDuration')) / seconds),
    'script %': rounded((100 * grown('ScriptDuration')) / seconds),
  };
}

async function driven({ cdp, profiling }: Probe, drive: () => Promise<void>): Promise<void> {
  if (!profiling) return drive();
  await cdp.send('Profiler.enable');
  await cdp.send('Profiler.start');
  await drive();
  const { profile } = await cdp.send('Profiler.stop');
  const taken: Profile = profile;
  console.log(`where the script time goes\n${hottest(taken)}`);
}
