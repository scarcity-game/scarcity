// How smooth the area view is on a busy level, in a real browser with the production build, against the
// mocked backend. See README.md. Usage: npm run perf -- [--app dir] [--slow 4] [--only pan,turns] [--profile] [--shot file]
import { chromium, type Browser, type Page } from '@playwright/test';
import path from 'node:path';
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { fileURLToPath } from 'node:url';
import { socketControl } from '../screenshots/mock.ts';
import { Course } from './level.ts';
import { openLevel, serve } from './page.ts';
import { heapMb, measure, rounded, type Probe } from './probe.ts';

const here = path.dirname(fileURLToPath(import.meta.url));
const SIZE = { width: 1680, height: 880 };
// Headless Chromium paints without the graphics card unless told to: a player's doesn't.
const GPU = ['--use-angle=gl-egl', '--ignore-gpu-blocklist', '--enable-gpu-rasterization'];

function option(name: string): string | undefined {
  const at = process.argv.indexOf(`--${name}`);
  return at < 0 ? undefined : process.argv[at + 1];
}

interface Bench extends Probe {
  course: Course;
}

/** The next advance reaches the page. */
function play(course: Course): void {
  const frame = JSON.stringify(course.turn());
  for (const socket of socketControl.sockets) socket.send(frame);
}

async function middle(page: Page): Promise<{ x: number; y: number }> {
  const box = (await page.locator('svg.room-svg').boundingBox())!;
  return { x: box.x + box.width / 2, y: box.y + box.height / 2 };
}

/** The whole level in view, from where each measurement starts. */
async function fit(page: Page): Promise<void> {
  await page.locator('svg.room-svg').press('0');
  await page.waitForTimeout(300);
}

/** What is measured: each drives the page for some seconds. */
const SCENARIOS: Record<string, (bench: Bench) => Promise<void>> = {
  idle: ({ page }) => page.waitForTimeout(3000),
  async pan({ page }) {
    const { x, y } = await middle(page);
    await page.mouse.move(x, y);
    await page.mouse.down();
    for (let i = 1; i <= 120; i++) await page.mouse.move(x + 150 * Math.sin(i / 10), y + i / 2);
    await page.mouse.up();
  },
  async zoom({ page }) {
    const { x, y } = await middle(page);
    await page.mouse.move(x, y);
    for (let i = 0; i < 60; i++) await page.mouse.wheel(0, i % 40 < 20 ? -60 : 60);
  },
  async hover({ page }) {
    const { x, y } = await middle(page);
    for (let i = 1; i <= 120; i++)
      await page.mouse.move(x + 200 * Math.sin(i / 7), y + 200 * Math.cos(i / 11));
  },
  async select({ page }) {
    for (let i = 0; i < 6; i++) {
      await page.locator('[data-kind="mob"]').nth(i).focus();
      await page.keyboard.press('Enter');
      await page.waitForTimeout(150);
      await page.keyboard.press('Escape');
      await page.waitForTimeout(150);
    }
  },
  async turns({ page, course }) {
    for (let i = 0; i < 5; i++) {
      play(course);
      await page.waitForTimeout(900);
    }
  },
};

/** The heap after each fifty turns: level when nothing piles up, once the log is full. */
async function memory({ page, course, cdp }: Bench): Promise<void> {
  const sizes = [await heapMb(cdp)];
  for (let round = 0; round < 4; round++) {
    for (let i = 0; i < 50; i++) {
      play(course);
      await page.waitForTimeout(60);
    }
    await page.waitForTimeout(3000);
    sizes.push(await heapMb(cdp));
  }
  console.log(`heap in MB, each 50 turns: ${sizes.map((size) => rounded(size)).join(', ')}`);
}

async function openBench(browser: Browser, base: string): Promise<Bench> {
  const context = await browser.newContext({ viewport: SIZE });
  const course = new Course();
  const page = await openLevel(context, base, course);
  const cdp = await context.newCDPSession(page);
  await cdp.send('Performance.enable');
  await cdp.send('Emulation.setCPUThrottlingRate', { rate: Number(option('slow') ?? 1) });
  const shot = option('shot');
  if (shot) await page.screenshot({ path: shot });
  return { page, course, cdp, profiling: process.argv.includes('--profile') };
}

async function runAll(bench: Bench): Promise<void> {
  const only = option('only')?.split(',') ?? [...Object.keys(SCENARIOS), 'memory'];
  const table: Record<string, object> = {};
  for (const name of only.filter((each) => each in SCENARIOS)) {
    await fit(bench.page);
    if (bench.profiling) console.log(`\n${name}`);
    table[name] = await measure(bench, () => SCENARIOS[name]!(bench));
  }
  console.table(table);
  if (only.includes('memory')) await memory(bench);
}

async function main(): Promise<void> {
  const app = path.resolve(option('app') ?? path.join(here, '..'));
  const outDir = mkdtempSync(path.join(tmpdir(), 'scarcity-perf-'));
  const server = await serve(app, outDir);
  const browser = await chromium.launch({ channel: 'chromium', args: GPU });
  try {
    await runAll(await openBench(browser, server.base));
  } finally {
    await browser.close();
    await server.close();
    rmSync(outDir, { recursive: true });
  }
}

await main();
