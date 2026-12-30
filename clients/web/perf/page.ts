// The production build, served, and the area page of the busy level in it.
import type { BrowserContext, Page, Route } from '@playwright/test';
import { build, preview } from 'vite';
import { mockBackend } from '../screenshots/mock.ts';
import { AREA_PATH } from '../screenshots/scenes.ts';
import { AREA, type Course } from './level.ts';

/** Builds the client in `app` into `outDir` and serves it. */
export async function serve(
  app: string,
  outDir: string,
): Promise<{ base: string; close: () => Promise<void> }> {
  process.env.SCARCITY_TRACING = 'off';
  process.chdir(app);
  await build({
    root: app,
    logLevel: 'error',
    build: { outDir, emptyOutDir: true, minify: false },
  });
  const server = await preview({
    root: app,
    logLevel: 'error',
    build: { outDir },
    preview: { port: 5299, strictPort: false, proxy: {} },
  });
  return {
    base: server.resolvedUrls!.local[0]!.replace(/\/$/, ''),
    close: () => new Promise((done) => server.httpServer.close(() => done())),
  };
}

function json(route: Route, body: unknown): Promise<void> {
  return route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify(body),
  });
}

function logPage(course: Course, params: URLSearchParams): object {
  const after = Number(params.get('after') ?? 0);
  const limit = Number(params.get('limit') ?? 500);
  const entries = course.log.slice(after, after + limit);
  return { entries, first: course.log.length > 0 ? 1 : null, last: course.log.at(-1)?.seq ?? null };
}

/** Straight to the point asked for; none to a creature. */
function straightWay(params: URLSearchParams): object {
  if (params.has('to')) return { way: null };
  const end = { x: Number(params.get('x')), y: Number(params.get('y')) };
  return { way: { legs: [end], length: 5, oneStep: false } };
}

/** The busy level's own answers, before the mock's. */
async function serveLevel(context: BrowserContext, course: Course): Promise<void> {
  const area = `/api/world/resources/${AREA}`;
  await context.route(
    (url) => url.pathname.startsWith('/api/world/'),
    (route) => {
      const url = new URL(route.request().url());
      const asked = decodeURIComponent(url.pathname);
      if (asked === area) return json(route, course.area());
      if (asked === `${area}/children`) {
        const items = course.children();
        return json(route, { items, page: 0, size: 200, total: items.length });
      }
      if (asked === '/api/world/log') return json(route, logPage(course, url.searchParams));
      if (asked === '/api/world/options') return json(route, { time: 0, options: [] });
      if (asked === '/api/world/way') return json(route, straightWay(url.searchParams));
      return route.fallback();
    },
  );
}

export async function openLevel(
  context: BrowserContext,
  base: string,
  course: Course,
): Promise<Page> {
  const page = await context.newPage();
  await mockBackend(context, page);
  await serveLevel(context, course);
  page.on('pageerror', (error) => console.error(`page error: ${error.message}`));
  await page.goto(base + AREA_PATH.replace(/[^/]*$/, AREA.slice('area:'.length)));
  await page.locator('[data-entity-id]').first().waitFor();
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(1000);
  return page;
}
