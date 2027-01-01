// A mocked backend for the browser: REST by route interception, the
// subscriptions WebSocket by routeWebSocket, a session in sessionStorage.
import type { BrowserContext, Page, Route, WebSocketRoute } from '@playwright/test';
import {
  goblinsOdds,
  goblinSheet,
  hurtSheet,
  listenersSheet,
  oddsOnGoblin,
  wholeSheet,
} from './sheets.ts';
import { optionsOf, type Resource } from './options.ts';
import { previewOf } from './previews.ts';
import { field } from '../src/resources/fields.ts';
import {
  DESCENT_GOBLIN,
  DESCENT_PLAYER,
  DEAD_GAME,
  deadGame,
  WON_GAME,
  wonGame,
  ARCHIVED_GAME,
  archivedGame,
  keptEvents,
  keptTotals,
  scores,
  DESCENT,
  descent,
  descentLog,
  descentEntities,
  descentFinds,
  descentItems,
  DESCENT_GIANT,
  area,
  vaultOther,
  bobsGame,
  BATTLEFIELD,
  battlefield,
  battlefieldCells,
  battlefieldEntities,
  battlefieldLog,
  vaultOtherEntities,
  vaultYours,
  vaultYoursEntities,
  vaultYoursItems,
  vaultOtherItems,
  DUNGEON,
  dungeon,
  dungeonCells,
  FOG,
  QUIET,
  QUIET_WAY,
  quiet,
  quietEntities,
  fogView,
  fog,
  fogCells,
  fogEntities,
  fogItems,
  dungeonEntities,
  entities,
  bestiary,
  bestiaryCells,
  bestiaryEntities,
  graveyard,
  graveyardEntities,
  roomCells,
  game,
  log as gameLog,
  SOLO_GAME,
  soloGame,
  USER,
  FOG_KOBOLD,
  FOG_PLAYER,
} from './fixtures.ts';

const character = {
  races: ['human'],
  characterClasses: ['fighter'],
  backgrounds: ['adventurer'],
  defaultChoice: { race: 'human', characterClass: 'fighter', background: 'adventurer' },
  maxNameLength: 32,
};
const profiles = {
  profiles: [{ name: 'descent', options: { character } }],
};

interface Reply {
  status: number;
  body: unknown;
}

function page(items: unknown[]): Reply {
  return { status: 200, body: { items, page: 0, size: 200, total: items.length } };
}
function ok(body: unknown): Reply {
  return { status: 200, body };
}

/** The areas with a log of their own. */
const LOGS: Record<string, typeof gameLog> = {
  [BATTLEFIELD]: battlefieldLog,
  [DESCENT]: descentLog,
};
function logReply(params: URLSearchParams): Reply {
  const after = Number(params.get('after') ?? 0);
  const limit = Number(params.get('limit') ?? 500);
  const kind = params.get('kind');
  // The fog scene's character has perceived nothing that was logged.
  if (params.get('area') === FOG || params.get('area') === QUIET)
    return ok({ entries: [], first: null, last: null });
  const log = LOGS[params.get('area') ?? ''] ?? gameLog;
  const pool = log.filter((entry) => entry.seq > after && (kind === null || entry.kind === kind));
  return ok({ entries: pool.slice(0, limit), first: log[0]!.seq, last: log[log.length - 1]!.seq });
}

const hermit = {
  entity: 'entity:00000000-0000-4000-8000-000000000015',
  controller: { kind: 'service', principal: 'hermit' },
  since: 40,
};
const moreAreas = [2, 3, 4, 5].map((depth) => ({
  ...area,
  id: `area:00000000-0000-4000-8000-0000000001${depth}0`,
  name: `Depth ${depth} cellar`,
  depth,
  time: 40 * depth,
  children: area.children.slice(0, depth),
  ...(depth === 3 ? { activeEntity: hermit } : {}),
}));

type Held = { children: string[] };

/** A game or an area as a listing gives it: how many children of each kind, not their ids. */
function listed<T extends Held>({
  children,
  ...rest
}: T): Omit<T, 'children'> & { childCounts: Record<string, number> } {
  const childCounts: Record<string, number> = {};
  for (const id of children) {
    const kind = id.slice(0, id.indexOf(':'));
    childCounts[kind] = (childCounts[kind] ?? 0) + 1;
  }
  return { ...rest, childCounts };
}

function listedPage(items: Held[]): Reply {
  return ok({
    items: items.map((resource) => listed(resource)),
    page: 0,
    size: 50,
    total: items.length,
  });
}

/** The game's areas: the first is active too, so "Active" shows two of five. */
function areaList(params: URLSearchParams): Reply {
  const child = params.get('child');
  if (child !== null)
    return listedPage(
      [area, ...moreAreas, dungeon, vaultYours, vaultOther, graveyard, battlefield, bestiary]
        .filter((candidate) => candidate.children.includes(child))
        .slice(0, 1),
    );
  if (params.get('game') === SOLO_GAME) return listedPage([area]);
  if (params.get('game') === DEAD_GAME) return listedPage([descent]);
  const all = [{ ...area, activeEntity: { ...hermit, entity: area.children[0] } }, ...moreAreas];
  return listedPage(
    params.getAll('has').includes('activeEntity')
      ? all.filter((candidate) => 'activeEntity' in candidate)
      : all,
  );
}

function soloReply(id: string): Reply | null {
  if (id === game.id) return ok(game);
  if (id === SOLO_GAME) return ok(soloGame);
  if (id === DEAD_GAME) return ok(deadGame);
  if (id === WON_GAME) return ok(wonGame);
  if (id === ARCHIVED_GAME) return ok(archivedGame);
  return id === `${SOLO_GAME}/children` ? listedPage([area]) : null;
}

/** The dungeon area and its entities. */
function dungeonReply(id: string): Reply | null {
  if (id === area.id) return ok(area);
  if (id === `${area.id}/children`) return page([...entities, ...roomCells]);
  if (id === dungeon.id) return ok(dungeon);
  return id === `${DUNGEON}/children` ? page([...dungeonEntities, ...dungeonCells]) : null;
}

const HELD = [
  ...vaultYoursItems.carried,
  ...vaultYoursItems.stashed,
  ...vaultOtherItems.carried,
  ...vaultOtherItems.stashed,
  ...fogItems.carried,
  ...descentItems,
  ...Object.values(descentFinds).flat(),
].map((each): Resource => ({ children: [], ...each }));
/** The entities of the areas in which something is carried or lies about. */
const PEOPLED: readonly (readonly Resource[])[] = [
  vaultYoursEntities,
  vaultOtherEntities,
  fogEntities,
  descentEntities,
];

function itemsOf(holder: Resource): Resource[] {
  return holder.children.map((child) => HELD.find((each) => each.id === child)!);
}

/** The items of a vault's creatures and stashes: a page of the entity's children. */
function itemsReply(id: string): Reply | null {
  const holder = PEOPLED.flat().find((candidate) => id === `${candidate.id}/children`);
  return holder ? page(itemsOf(holder)) : null;
}

/** What `id` could do; nothing in an area without items. */
function optionsReply(id: string | null): Reply {
  const around = PEOPLED.find((entities) => entities.some((each) => each.id === id)) ?? [];
  const self = around.find((each) => each.id === id);
  return ok({ time: 0, options: self ? optionsOf(self, around, itemsOf) : [] });
}

/** The vault areas (one where it is the user's turn, one where it is not), the graveyard of remains and the battlefield of blood. */
function vaultReply(id: string): Reply | null {
  const areas = [
    [vaultYours, vaultYoursEntities],
    [vaultOther, vaultOtherEntities],
    [graveyard, graveyardEntities],
    [battlefield, [...battlefieldEntities, ...battlefieldCells]],
    [bestiary, [...bestiaryEntities, ...bestiaryCells]],
    [descent, descentEntities],
    [fog, [...fogEntities, ...fogCells]],
    [quiet, [...quietEntities, ...fogCells]],
  ] as const;
  for (const [vaultArea, entities] of areas) {
    if (id === vaultArea.id) return ok(vaultArea);
    if (id === `${vaultArea.id}/children`) return page([...entities]);
  }
  return itemsReply(id);
}

function resourceReply(path: string, params: URLSearchParams): Reply | null {
  if (path === '/api/world/resources' && params.get('type') === 'area') return areaList(params);
  if (path === '/api/world/resources') return listedPage([game, soloGame, bobsGame]);
  const id = decodeURIComponent(path.slice('/api/world/resources/'.length));
  const solo = soloReply(id) ?? dungeonReply(id) ?? vaultReply(id);
  if (solo) return solo;
  if (id === `${game.id}/children`) return listedPage([area, ...moreAreas, dungeon]);
  return null;
}

/** A refused intent, or the solo game abandoned (#572). */
function postReply(pathname: string): Reply | null {
  if (pathname === '/api/world/intents') {
    return {
      status: 409,
      body: { error: 'the entity changed since the intent was made (ifVersion)' },
    };
  }
  if (pathname === `/api/world/games/${encodeURIComponent(SOLO_GAME)}/abandon`) {
    return ok({
      ...soloGame,
      version: 2,
      status: 'closed',
      statusAt: '2026-11-29T21:00:00Z',
      closedBecause: 'abandoned',
    });
  }
  return null;
}

/** The draw of a throw's damage: its likeliest is `mode`. */
function thrownDamage(mode: number) {
  const [left, right] = [0.075 * mode, 0.14 * mode];
  return { mode, left, right, mean: mode + Math.sqrt(2 / Math.PI) * (right - left) };
}

/** The odds of a throw that hits by `mean`, with `chance`, and takes about `damage`, or as a `crit` twice that. */
function thrownOdds(
  mean: number,
  [chance = 0, crushes = 0]: number[],
  damage: number,
  crit?: number,
) {
  const [plain, crushing] = [thrownDamage(damage), thrownDamage(1.5 * damage)];
  const above = mean + ((Math.LN2 - mean) * 0.7) / 0.33;
  return {
    hit: { mean, sd: 0.7, chance, crushing: { above, chance: crushes } },
    damage: {
      mean: plain.mean * (1 + (0.5 * crushes) / chance) * (1 + (crit ?? 0)),
      ...{ plain, crushing },
      procs: crit === undefined ? [] : [{ name: 'crit', chance: crit, damage: 2 }],
    },
  };
}

/** A pebble flies further than the mocked dagger, which can't reach the giant. */
function throwOdds(params: URLSearchParams): Reply {
  const distance = params.get('target') === DESCENT_GIANT ? 4.18 : 0.72;
  const drawn = params.get('item')?.endsWith('80a')
    ? { ...thrownOdds(0.4417, [0.736, 0.223], 1.482), range: 13.42 }
    : { ...thrownOdds(0.5371, [0.7785, 0.3182], 5.873, 0.0527), range: 4 };
  return ok({ ...drawn, duration: 2, distance });
}

/** Whether a way is the one step a walk takes, for a mob in sight: a scene sets it. */
export const wayControl = { oneStep: false };

interface Point {
  x: number;
  y: number;
}

/** The point `share` of the way from the fog area's player to `end`. */
function onTheWay(end: Point, share: number): Point {
  const { x, y } = fogView.position;
  return { x: x + (end.x - x) * share, y: y + (end.y - y) * share };
}

function distanceTo(end: Point): number {
  return Math.hypot(end.x - fogView.position.x, end.y - fogView.position.y);
}

/** Straight up to the creature `id` of the fog area, to `gap` metres from it. */
function wayUpTo(id: string, gap: number): Point[] {
  const creature = fogView.entities.find((each) => each.id === id)!;
  const centre = creature.position as Point;
  const bodies = Number(creature.radius) + 0.3;
  return [onTheWay(centre, 1 - (gap + bodies) / distanceTo(centre))];
}

function legsTo(to: Point): Point[] {
  const legs = to.x < 8 ? [...QUIET_WAY.slice(0, -1), to] : [to];
  return wayControl.oneStep ? [onTheWay(legs[0]!, 1 / distanceTo(legs[0]!))] : legs;
}

/** The way on the fog area: round the corners into the west, else straight. None on the others. */
function wayReply(params: URLSearchParams): Reply {
  const creature = params.get('to');
  if (params.get('entity') !== FOG_PLAYER) return ok({ way: null });
  const legs = creature
    ? wayUpTo(creature, Number(params.get('distance')) || 0.3)
    : legsTo({ x: Number(params.get('x')), y: Number(params.get('y')) });
  const points = [fogView.position, ...legs];
  let length = 0;
  for (const [i, leg] of legs.entries())
    length += Math.hypot(leg.x - points[i]!.x, leg.y - points[i]!.y);
  return ok({ way: { legs, length, oneStep: wayControl.oneStep } });
}

/** The creatures whose sheet is known: the descent's player just after a blow, its goblin, and the vault's player, whole. */
const SHEETS = new Map<string, unknown>([
  [DESCENT_PLAYER, hurtSheet],
  [DESCENT_GOBLIN, goblinSheet],
  [vaultYoursEntities[0]!.id, wholeSheet],
  [FOG_PLAYER, listenersSheet],
  [FOG_KOBOLD, goblinSheet],
]);

/** What the server says of a stuck turn: a scene sets it. */
export const stuckTurn: { reply: { stuck: boolean; entity?: string } } = {
  reply: { stuck: false },
};

function strikeOdds(params: URLSearchParams): Reply {
  return ok(params.get('striker') === DESCENT_GOBLIN ? goblinsOdds : oddsOnGoblin);
}

function sheetReply(params: URLSearchParams): Reply {
  const sheet = SHEETS.get(params.get('entity') ?? '');
  if (sheet === undefined) return { status: 404, body: { error: 'unknown entity' } };
  const picked = params.get('equip') ?? params.get('unequip');
  if (picked === null) return ok(sheet);
  const { carried } = vaultYoursItems;
  const name = carried.find((each) => each.id === picked)!.name as string;
  return ok(previewOf(sheet, name, (worn) => carried.find((each) => each.name === worn)!.id));
}

/** What a fight with each creature of the descent would be like for its player. */
const THREATS = ['fair', 'deadly', 'easy', 'hard'];

function threatsReply(params: URLSearchParams): Reply {
  if (params.get('entity') !== DESCENT_PLAYER) return ok({ time: 0, threats: [] });
  const mobs = (descentEntities as unknown as { id: string; entityKind: string }[]).filter(
    ({ entityKind }) => entityKind === 'mob',
  );
  const threats = mobs.map(({ id }, i) => ({ entity: id, threat: THREATS[i % THREATS.length] }));
  return ok({ time: 0, threats });
}

/** What the server's rules work out. */
const RULES = new Map<string, (params: URLSearchParams) => Reply>([
  ['/api/world/way', wayReply],
  ['/api/world/options', (params) => optionsReply(params.get('entity'))],
  ['/api/world/odds/throw', throwOdds],
  ['/api/world/odds/strike', strikeOdds],
  ['/api/world/odds/threats', threatsReply],
  ['/api/world/sheet', sheetReply],
]);

function rulesReply(pathname: string, params: URLSearchParams): Reply | null {
  return RULES.get(pathname)?.(params) ?? null;
}

function scoresReply(params: URLSearchParams): Reply {
  const at = Number(params.get('page') ?? 0);
  return ok({
    items: scores.slice(at * 50, at * 50 + 50),
    page: at,
    size: 50,
    total: scores.length,
  });
}

/** What is kept of games: totals for the list, and one game's totals and events. */
function keptReply(pathname: string, params: URLSearchParams): Reply | null {
  if (pathname === '/api/world/games/totals') {
    const items = params
      .getAll('game')
      .slice(1)
      .map((game) => ({ game, totals: keptTotals }));
    return ok({ items });
  }
  if (!pathname.endsWith('/aggregates')) return null;
  return ok({ totals: keptTotals, events: keptEvents });
}

/** The lists beside the resources: the scores, what is kept of games, and the log. */
function listReply(pathname: string, params: URLSearchParams): Reply | null {
  if (pathname === '/api/world/scores') return scoresReply(params);
  if (pathname === '/api/world/log') return logReply(params);
  if (/^\/api\/chat\/games\/[^/]+\/messages$/.test(pathname)) return ok({ messages: [] });
  return keptReply(pathname, params);
}

/** The reply to a request, or null for a path the mock does not know. */
export function reply(url: URL, method = 'GET'): Reply | null {
  const { pathname, searchParams } = url;
  if (method === 'POST') return postReply(pathname);
  if (pathname === '/api/auth/me') return ok(USER);
  if (pathname === '/api/world/games/profiles') return ok(profiles);
  const lists = listReply(pathname, searchParams);
  if (lists !== null) return lists;
  const rules = rulesReply(pathname, searchParams);
  if (rules !== null) return rules;
  if (pathname.startsWith('/api/world/resources')) return resourceReply(pathname, searchParams);
  return null;
}

async function fulfil(route: Route, unmatched: string[]): Promise<void> {
  const url = new URL(route.request().url());
  const found = url.pathname.endsWith('/stuck-turn')
    ? ok(stuckTurn.reply)
    : reply(url, route.request().method());
  if (found === null) {
    unmatched.push(`${route.request().method()} ${url.pathname}${url.search}`);
    await route.fulfill({
      status: 404,
      contentType: 'application/problem+json',
      body: '{"status":404}',
    });
    return;
  }
  await route.fulfill({
    status: found.status,
    contentType: 'application/json',
    body: JSON.stringify(found.body),
  });
}

function session(): string {
  const expiresAt = new Date(Date.now() + 3_600_000).toISOString();
  return JSON.stringify({ token: 'screenshot-token', expiresAt, user: USER });
}

function onSocketFrame(frameData: string | Buffer, send: (frame: unknown) => void): void {
  const frame: unknown = JSON.parse(String(frameData));
  const type = field<string>(frame, 'type');
  if (type === 'auth') send({ type: 'ready', user: USER.id, username: USER.username });
  if (type === 'subscribe') send({ type: 'subscribed', area: field<string>(frame, 'area') });
}

/** The sockets the page opened, and whether a new one is refused: a scene drops the connection with these. */
export const socketControl: { sockets: WebSocketRoute[]; refuse: boolean } = {
  sockets: [],
  refuse: false,
};

/** Mocks REST under /api/, the session and the subscriptions socket. Returns the requests it could not answer. */
export async function mockBackend(context: BrowserContext, target: Page): Promise<string[]> {
  const unmatched: string[] = [];
  socketControl.sockets = [];
  socketControl.refuse = false;
  stuckTurn.reply = { stuck: false };
  wayControl.oneStep = false;
  await context.addInitScript({
    content: `sessionStorage.setItem('scarcity.session', ${JSON.stringify(session())});`,
  });
  await context.route(
    (url) => url.pathname.startsWith('/api/'),
    (route) => fulfil(route, unmatched),
  );
  await target.routeWebSocket(/\/api\/subscriptions\/ws/, (socket) => {
    if (socketControl.refuse) {
      void socket.close({ code: 1006 });
      return;
    }
    socketControl.sockets.push(socket);
    socket.onMessage((frameData) =>
      onSocketFrame(frameData, (frame) => socket.send(JSON.stringify(frame))),
    );
  });
  return unmatched;
}
