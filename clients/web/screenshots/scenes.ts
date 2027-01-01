// The scenes. To add one, add an entry: a name and a `show` function that
// brings the page into the state to photograph (the area view is already open).
import type { Page, Locator } from '@playwright/test';
import { socketControl, stuckTurn, wayControl } from './mock.ts';
import { itemFrame, itemLog } from './itemLines.ts';
import { drunkFrame, drunkLog } from './potions.ts';
import {
  chatConversation,
  chatDeleting,
  chatEditDeleted,
  chatEditing,
  chatEmpty,
  chatKeysHeld,
  chatFloating,
  chatRefused,
  chatSpectator,
  chatUnread,
} from './chat.ts';
import { busySheet } from './sheets.ts';
import {
  VAULT_OTHER,
  AREA,
  BEDROCK_WALL,
  DESCENT,
  DESCENT_GIANT,
  DESCENT_GOBLIN,
  DESCENT_PLAYER,
  DUNGEON_STAIRS,
  FLOOR_CELL,
  FOG,
  FOG_JACKAL,
  FOG_KOBOLD,
  FOG_PLAYER,
  QUIET,
  HUMANOID,
  MOUSE,
  ROTTEN_GOBLIN,
  WALL_BLOOD,
  STAIRS,
  WALL,
} from './fixtures.ts';

export interface Scene {
  /** The page to open (default: the test room), and the heading it shows. */
  path?: string;
  title?: string;
  /** A screen without an area: only the heading is waited for. */
  bare?: boolean;
  name: string;
  show: (page: Page) => Promise<void>;
}

export const AREA_PATH = `/games/00000000-0000-4000-8000-000000000001/areas/${AREA.slice('area:'.length)}`;
const DUNGEON_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000300';
const QUIET_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000910';
const FOG_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000900';
const BATTLEFIELD_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000600';
const BESTIARY_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000700';
const GRAVEYARD_PATH =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-000000000500';
const VAULT_BASE =
  '/games/00000000-0000-4000-8000-000000000001/areas/00000000-0000-4000-8000-0000000004';
const VAULT_MOUSE = 'entity:00000000-0000-4000-8000-000000000412';
async function waitForWait(page: Page): Promise<void> {
  page.getByRole('button', { name: 'Wait', exact: true }).waitFor();
}
/** A mob's turn that a bug keeps from being taken; `entity` when the player sees the mob. */
async function turnIsStuck(page: Page, entity?: string): Promise<void> {
  stuckTurn.reply = { stuck: true, ...(entity === undefined ? {} : { entity }) };
  await page.getByText('You found a bug:').waitFor();
}
/** The same of a creature out of sight: the mouse went, so the area names nobody whose turn it is. */
async function unseenTurnIsStuck(page: Page): Promise<void> {
  const changes = [
    {
      id: VAULT_OTHER,
      resourceKind: 'area',
      version: 4,
      unset: ['activeEntity'],
      childrenRemoved: [VAULT_MOUSE],
    },
    { id: VAULT_MOUSE, resourceKind: 'entity', deleted: true },
  ];
  for (const socket of socketControl.sockets)
    socket.send(JSON.stringify({ type: 'changes', area: VAULT_OTHER, changes }));
  await turnIsStuck(page);
}
async function waitRefused(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Wait', exact: true }).click();
  await page.getByRole('alert').waitFor();
}
async function openPanel(page: Page, name: string): Promise<void> {
  await page.getByRole('button', { name, exact: true }).click();
  await page.getByRole('region', { name }).waitFor();
}
/** The pointer `metres` east and north of the character (the map follows it, framed to its 10 m vision). */
async function navigateHover(page: Page, east: number, north: number): Promise<void> {
  const box = (await page.getByRole('img', { name: 'Room' }).boundingBox())!;
  const ppm = Math.min(box.width, box.height) / 20;
  await page.mouse.move(box.x + box.width / 2 + east * ppm, box.y + box.height / 2 - north * ppm);
}
/** The way up to the giant rat in sight, 8 m south, to go to 3 m from it. */
async function navigateChase(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Settings: Go to' }).click();
  await page.getByRole('radio', { name: '3 m' }).click();
  await navigateHover(page, 0, -7.96);
  await page.getByText(/Up to giant rat/).waitFor();
}

/** The goblin beside the player, enchanted, in a window. */
async function enchantedMob(page: Page): Promise<void> {
  const quick = { name: 'quick', level: 1, changes: { speed: 1.35 } };
  const set = { name: 'goblin (quick)', enchantments: [{ enchantment: quick, worth: 1.3 }] };
  const change = { id: DESCENT_GOBLIN, resourceKind: 'entity', version: 2, set };
  for (const socket of socketControl.sockets)
    socket.send(JSON.stringify({ type: 'changes', area: DESCENT, changes: [change] }));
  await page.getByRole('button', { name: 'goblin (quick)', exact: true }).first().waitFor();
  await mark(page, DESCENT_GOBLIN).click();
}

/** A rest to full that a goblin ended by coming into sight. */
async function restDisturbed(page: Page): Promise<void> {
  const over = { more: false, ended: 'mob-in-sight', mob: DESCENT_GOBLIN };
  await page.route('**/api/world/rest', (route) =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ area: DESCENT, time: 121, logSeq: 0, version: 5, ...over }),
    }),
  );
  await page.getByRole('button', { name: 'Rest to full' }).click();
  await page.getByText(/^Stopped: a goblin/).waitFor();
}

/** The way round two corners to the western corridor, 6.2 m west and 2.65 m south. */
async function navigateCorner(page: Page): Promise<void> {
  await navigateHover(page, -6.2, -2.65);
  await page.locator('.way').waitFor();
}
/** With a mob in sight a click there is one step. */
async function navigateOneStep(page: Page): Promise<void> {
  wayControl.oneStep = true;
  await navigateHover(page, -6.2, -2.65);
  await page.getByText(/^One step/).waitFor();
}
/** A metre along the way there. */
const QUIET_STEP = { x: 12.041, y: 12.561 };
/** Right-clicked there: the first step is taken, the second under way. */
async function navigateWalking(page: Page): Promise<void> {
  let posts = 0;
  await page.route('**/api/world/go', async (route) => {
    posts += 1;
    if (posts > 1) return; // never answered: the scene stays as it is
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ area: QUIET, time: 121, logSeq: 0, version: 6, more: true }),
    });
    const moved = {
      id: FOG_PLAYER,
      resourceKind: 'entity',
      version: 6,
      set: { position: QUIET_STEP },
    };
    for (const socket of socketControl.sockets)
      socket.send(JSON.stringify({ type: 'changes', area: QUIET, changes: [moved] }));
  });
  await navigateCorner(page);
  await page.mouse.down({ button: 'right' });
  await page.mouse.up({ button: 'right' });
  await page.getByText(/to go; Esc to stop/).waitFor();
}
function mark(page: Page, id: string): Locator {
  return page.locator(`[data-entity-id="${id}"]`);
}

async function enterReplay(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Replay', exact: true }).click();
  await page.getByRole('region', { name: 'Replay controls' }).waitFor();
  await page.getByRole('button', { name: 'Next action' }).click();
  for (let i = 0; i < 4; i += 1) await page.getByRole('button', { name: 'Next entry' }).click();
}

// The replay on the hermit's intent that starts the throw (Messages at every level, the line in view).
async function replayIntent(page: Page): Promise<void> {
  await openGameTab(page);
  await page.getByRole('button', { name: 'Replay', exact: true }).click();
  await page.getByRole('region', { name: 'Replay controls' }).waitFor();
  await page.getByRole('button', { name: 'Next action' }).click();
  await page.getByRole('combobox', { name: 'Minimum level, Game' }).selectOption('0');
  await page.locator('.log-entry[data-kind="intent"]').first().scrollIntoViewIfNeeded();
  await page.mouse.move(4, 700); // off the marks
}

// The replay on the last entry, where the hermit has started to walk (its sprite shows moving).
async function walking(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Replay', exact: true }).click();
  await page.getByRole('region', { name: 'Replay controls' }).waitFor();
  for (let i = 0; i < 16; i += 1) await page.getByRole('button', { name: 'Next entry' }).click();
  await page.mouse.move(4, 700); // off the marks, so no hover card
}

// The replay on the damage effect (seq 18): the pebble strikes the pillar, which shows the effect's icon.
async function struck(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Replay', exact: true }).click();
  await page.getByRole('region', { name: 'Replay controls' }).waitFor();
  for (let i = 0; i < 8; i += 1) await page.getByRole('button', { name: 'Next entry' }).click();
  await page.mouse.move(4, 700);
}

// One entry further: the step has moved on part of the way (an action-progress entry).
async function walkingOn(page: Page): Promise<void> {
  await walking(page);
  await page.getByRole('button', { name: 'Next entry' }).click();
  await page.mouse.move(4, 700);
}

// Zooms in at the middle of the map with the wheel, then drags it to pan.
async function zoomMap(page: Page): Promise<void> {
  const box = await page.locator('.room-svg').boundingBox();
  if (box === null) throw new Error('no map to zoom');
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.wheel(0, -600);
  await page.mouse.down();
  await page.mouse.move(box.x + box.width / 2 - 60, box.y + box.height / 2 - 40, { steps: 5 });
  await page.mouse.up();
  await page.mouse.move(box.x + 4, box.y + box.height - 4); // off the marks, so no hover card
}

// Zooms the vault in with the wheel (it keeps following the own entity); then, optionally, Centre.
async function zoomVault(page: Page, centre: boolean): Promise<void> {
  const box = (await page.getByRole('img', { name: 'Room' }).boundingBox())!;
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.wheel(0, -600);
  if (centre) await page.getByRole('button', { name: 'Centre', exact: true }).click();
  await page.mouse.move(box.x + 4, box.y + box.height - 4);
}

// Zooms in with the wheel at an entity's mark (the zoom keeps the point under the pointer), then moves off the marks.
async function zoomAt(page: Page, id: string): Promise<void> {
  const box = (await mark(page, id).boundingBox())!;
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.wheel(0, -300);
  await page.waitForTimeout(300);
  await page.mouse.move(4, 700);
}

// Selects the hermit and follows it: the map centres on it.
async function follow(page: Page): Promise<void> {
  await mark(page, HUMANOID).click();
  await page.getByRole('button', { name: 'Follow', exact: true }).click();
  await page.mouse.move(4, 700); // off the marks, so no hover card
}

async function areaList(page: Page): Promise<void> {
  await page.getByRole('link', { name: 'Areas', exact: true }).click();
  await page.getByRole('heading', { level: 1, name: 'Areas' }).waitFor();
  await page.getByText('Depth 3 cellar').waitFor();
}

async function areaListAll(page: Page): Promise<void> {
  await areaList(page);
  await page.getByRole('radio', { name: 'All' }).click();
  await page.getByText('Depth 5 cellar').waitFor();
}

// The game page with several areas and nobody found to follow: the filtered list, Active selected.
async function gamePage(page: Page): Promise<void> {
  await page.goto(new URL(AREA_PATH.replace(/\/areas\/.*$/, ''), page.url()).href);
  await page.getByText('Depth 3 cellar').waitFor();
}

// The game page of a game with one area: the list holding it, no redirect.
async function soloGamePage(page: Page): Promise<void> {
  await page.goto(new URL('/games/00000000-0000-4000-8000-000000000002', page.url()).href);
  await page.getByRole('link', { name: 'Test room' }).waitFor();
}

// The owner's "Abandon game", asked to confirm (#572).
async function abandonConfirm(page: Page): Promise<void> {
  await soloGamePage(page);
  await page.getByRole('button', { name: 'Abandon game' }).click();
  await page.getByRole('group', { name: 'Abandon this game' }).waitFor();
}

// The owner's game once abandoned: closed, with no control left.
async function abandoned(page: Page): Promise<void> {
  await abandonConfirm(page);
  await page.getByRole('button', { name: 'Abandon', exact: true }).click();
  await page.getByText('Closed: abandoned by its owner').waitFor();
}

// The log in its window, on one of its tabs: it opens on Narrative.
async function openLogTab(page: Page, name: string): Promise<void> {
  const expand = page.getByRole('button', { name: 'Expand Log', exact: true });
  if (await expand.isVisible()) await expand.click();
  await page.getByRole('tab', { name, exact: true }).click();
}

function openGameTab(page: Page): Promise<void> {
  return openLogTab(page, 'Game');
}

// The narrative in its window, searched.
async function logSearched(page: Page): Promise<void> {
  await openLogTab(page, 'Narrative');
  await page.getByRole('searchbox').fill('goblin');
  await showMessages(page);
}

// The Game tab at the default minimum level.
async function gameLog(page: Page): Promise<void> {
  await openGameTab(page);
  await showMessages(page);
}

// The Game tab with its minimum level at 0: every entry shown (the default, 5, hides most).
async function showEverything(page: Page): Promise<void> {
  await openGameTab(page);
  await page.getByRole('combobox', { name: 'Minimum level, Game' }).selectOption('0');
  await showMessages(page);
}

// The pointer off the marks.
async function showMessages(page: Page): Promise<void> {
  await page.mouse.move(4, 700);
}

// The Client tab: no client messages yet, an empty state.
async function clientTab(page: Page): Promise<void> {
  await openLogTab(page, 'Client');
  await page.getByText('No Client messages yet.').waitFor();
  await showMessages(page);
}

// The socket dropped (1012, a drain) and the retries are refused: one ws-error message, no recovery.
async function lostConnection(page: Page): Promise<void> {
  socketControl.refuse = true;
  // Strict mode in dev opens a first socket that is already stopped; close them all.
  await Promise.all(socketControl.sockets.map((socket) => socket.close({ code: 1012 })));
  await openLogTab(page, 'Client');
  await page.getByText(/subscriptions socket closed/).waitFor();
  await showMessages(page);
}

// A request the server refused (the wait intent: 409), then its message in the Client tab.
async function failedRequest(page: Page): Promise<void> {
  await waitRefused(page);
  await openLogTab(page, 'Client');
  await page.getByText(/POST \/api\/world\/intents/).waitFor();
  await showMessages(page);
}

// Hovers the first log entry that names an entity: its mark gets the dashed ring.
async function hoverLog(page: Page): Promise<void> {
  await showEverything(page);
  await page.locator('.log-entry .log-name').first().hover();
}

// The replay on the entry where the walking hermit was stopped: its sprite stands where it was stopped, the log gives the cause.
async function interrupted(page: Page): Promise<void> {
  await openGameTab(page);
  await walkingOn(page);
  for (let i = 0; i < 2; i += 1) await page.getByRole('button', { name: 'Next entry' }).click();
  await page.mouse.move(4, 700); // off the marks, so no hover card
}

// Ticks a preference on the preferences page and goes back.
async function setPreference(page: Page, label: string): Promise<void> {
  await page.getByRole('link', { name: 'Preferences' }).click();
  await page.getByRole('checkbox', { name: label }).check();
  await page.getByRole('link', { name: 'Back' }).click();
}

// The "Show floor cells" preference on: the floor plan's outline behind the walls.
async function floorCells(page: Page): Promise<void> {
  await setPreference(page, 'Show floor cells');
  await page.mouse.move(4, 700); // off the marks
}

// The jackal last seen in the corridor, hovered: its card says it is remembered.
async function rememberedHover(page: Page): Promise<void> {
  await setPreference(page, 'Show floor cells');
  await mark(page, FOG_JACKAL).hover();
  await page.getByRole('tooltip').waitFor();
}

const HEAR = { listener: FOG_PLAYER, seen: false };
const NOISE_ENTRIES = [
  {
    time: 100.2,
    type: 'noise',
    level: 7,
    loggedEffect: {
      type: 'hear',
      params: { ...HEAR, kind: 'yell', voice: 'howl', loudness: 3.4182739, direction: 'west' },
    },
  },
  {
    time: 100.2,
    type: 'skill',
    level: 8,
    loggedEffect: { type: 'discover-skill', params: { entity: FOG_PLAYER, skill: 'listening' } },
  },
  {
    time: 101.7,
    type: 'noise',
    level: 7,
    loggedEffect: {
      type: 'hear',
      params: { ...HEAR, kind: 'fight', loudness: 1.2094417, direction: 'north-west' },
    },
  },
  {
    time: 102.9,
    type: 'noise',
    level: 7,
    loggedEffect: {
      type: 'hear',
      params: { ...HEAR, kind: 'fight', loudness: 2.4188834, direction: 'north-west' },
    },
  },
  {
    time: 103.8,
    type: 'noise',
    level: 2,
    loggedEffect: {
      type: 'noise',
      params: {
        by: FOG_KOBOLD,
        kind: 'yell',
        voice: 'yap',
        loudness: 255,
        from: { x: 12.8, y: 5 },
      },
    },
  },
  {
    time: 104.1,
    type: 'noise',
    level: 2,
    loggedEffect: {
      type: 'noise',
      params: { by: FOG_PLAYER, kind: 'yell', loudness: 495, from: { x: 12.826, y: 11.941 } },
    },
  },
].map((part, i) => ({
  seq: i + 1,
  area: FOG,
  kind: 'effect',
  cause: null,
  root: 1,
  resource: null,
  draws: [],
  changes: [],
  category: 'game',
  ...part,
}));
const SLEEPING = {
  type: 'sleep',
  params: {},
  start: 88,
  end: 1e12 + 88,
  timing: 'none',
  seq: 0,
};
const NOISE_CHANGES = [
  { id: FOG_KOBOLD, resourceKind: 'entity', version: 2, set: { actionInProgress: SLEEPING } },
  { id: FOG_JACKAL, resourceKind: 'entity', version: 3, set: { actionInProgress: SLEEPING } },
  {
    id: FOG_PLAYER,
    resourceKind: 'entity',
    version: 6,
    set: {
      actions: [
        'step',
        'wait',
        'strike',
        'pick-up',
        'drop',
        'equip',
        'unequip',
        'train',
        'traverse',
        'yell',
      ],
      skills: { swords: 1.04, listening: 0 },
    },
  },
];

// Two darts from out of sight, a hit and a miss: each attack's line says where it came from.
const STRUCK = { source: 'entity:00000000-0000-4000-8000-0000000000ff', target: FOG_PLAYER };
const DART = { thrown: 'dart', point: { x: 12.5, y: 11.9 } };
const FELT = { target: FOG_PLAYER, direction: 'north-west' };
const UNSEEN_ENTRIES = [
  { seq: 1, type: 'line-attack', params: STRUCK, result: { ...DART, hit: FOG_PLAYER } },
  { seq: 2, type: 'feel', params: { ...FELT, hit: true }, cause: 1 },
  {
    seq: 3,
    type: 'damage',
    params: { target: FOG_PLAYER },
    cause: 1,
    result: { hpBefore: 31, hpAfter: 28.6, taken: 2.4 },
  },
  { seq: 4, type: 'line-attack', params: STRUCK, result: { ...DART, hit: null } },
  { seq: 5, type: 'feel', params: { ...FELT, hit: false }, cause: 4 },
].map(({ seq, type, params, result, cause }) => ({
  seq,
  time: seq < 4 ? 100.2 : 101.7,
  area: FOG,
  kind: 'effect',
  cause: cause ?? null,
  root: 1,
  resource: null,
  draws: [],
  changes: [],
  category: 'game',
  type: type === 'damage' ? 'damage' : 'attack',
  level: 7,
  loggedEffect: { type, params },
  result,
}));

// Serves `entries` as the fog area's log, and tells the open page that they happened.
async function happen(
  page: Page,
  entries: readonly { seq: number }[],
  changes: readonly unknown[],
): Promise<void> {
  await page.route('**/api/world/log?*', (route) => {
    const after = Number(new URL(route.request().url()).searchParams.get('after') ?? 0);
    return route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        entries: entries.filter((entry) => entry.seq > after),
        first: 1,
        last: entries.length,
      }),
    });
  });
  for (const socket of socketControl.sockets)
    socket.send(
      JSON.stringify({
        type: 'changes',
        area: FOG,
        fromLogSeq: 0,
        logSeq: entries.length,
        changes,
      }),
    );
}

async function unseenAttack(page: Page): Promise<void> {
  await happen(page, UNSEEN_ENTRIES, []);
  await page
    .getByText(/misses!|and misses/)
    .first()
    .waitFor();
  await page.mouse.move(4, 700);
}

// Noises out of sight, and who sleeps: the kobold in sight does; the jackal did when it was last seen.
async function noises(page: Page): Promise<void> {
  await happen(page, NOISE_ENTRIES, NOISE_CHANGES);
  await page.getByText(/you hear a (yell|howl) to the west/).waitFor();
  await page.locator(`[data-asleep="${FOG_KOBOLD}"]`).waitFor({ state: 'attached' }); // the map has played the entries
  await page.mouse.move(4, 700);
}
async function noisesHover(page: Page, id: string): Promise<void> {
  await noises(page);
  await mark(page, id).hover();
  await page.getByRole('tooltip').waitFor();
}

// Floor seen before and out of sight now, hovered (the first remembered cell, in the corridor by the stairs).
async function rememberedFloorHover(page: Page): Promise<void> {
  await page.locator('.floor-cell[data-remembered]').first().hover();
  await page.getByRole('tooltip').waitFor();
}

// A floor cell picked on the map: its window shows its kind, neighbours, clearance and widths.
async function floorCellSelected(page: Page): Promise<void> {
  await setPreference(page, 'Show floor cells');
  await page.locator(`[data-cell-id="${FLOOR_CELL}"]`).dispatchEvent('click');
  await page.mouse.move(4, 700);
}

// Stairs picked on the map: their window shows where they lead, with the way there (scrolled into view when it is below the fold).
async function stairsSelected(page: Page, id: string, way: 'link' | 'none'): Promise<void> {
  await mark(page, id).click();
  const target =
    way === 'link'
      ? page.getByRole('link', { name: /^Go to / })
      : page.getByText(/No area there yet/);
  await target.scrollIntoViewIfNeeded();
  await page.mouse.move(4, 700);
}

// A press on the mouse's centre held for half a second, so its sprite changes frame inside the click (#393).
async function pressMouseCentre(page: Page): Promise<void> {
  const box = await mark(page, MOUSE).boundingBox();
  if (box === null) throw new Error('no mouse to press');
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2, { steps: 8 });
  await page.mouse.down();
  await page.waitForTimeout(500);
  await page.mouse.up();
}

// A name the server refuses, and the reason it gives.
async function nameRefused(page: Page): Promise<void> {
  const error = 'name: must have at least one letter or digit';
  await page.route('**/api/world/games', (route) =>
    route.fulfill({ status: 400, json: { error } }),
  );
  await page.getByLabel('Name (optional)').fill('--');
  await page.getByRole('button', { name: 'Create game' }).click();
  await page.getByRole('alert').getByText(error).waitFor();
}

const DESCENT_BASE = '/games/00000000-0000-4000-8000-00000000000';
const DESCENT_AREA = `/areas/${DESCENT.slice('area:'.length)}`;

// The Skills panel, with two unspent points.
/** The descent's player takes the stairs down, and the server is still making the area they lead to. */
async function stairsTaken(page: Page): Promise<void> {
  await page.route(/\/api\/world\/intents$/, () => {});
  await page.getByRole('button', { name: 'Take stairs' }).click();
  await page.locator('.stairs-screen').waitFor();
}

async function skillsPanel(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Skills (2)' }).click();
  await page.getByRole('button', { name: 'Train swords' }).waitFor();
}

// Two windows docked, and one dragged over the map.
async function windowsOpen(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Inventory', exact: true }).click();
  await page.getByRole('button', { name: 'Equipment', exact: true }).click();
  await selectGoblin(page);
  const title = page.getByRole('region', { name: 'Equipment' }).getByRole('heading');
  const map = (await page.locator('.area-map').boundingBox())!;
  await title.hover();
  await page.mouse.down();
  await page.mouse.move(map.x + 60, map.y + map.height - 260, { steps: 4 });
  await page.mouse.up();
  await page.mouse.move(4, 700);
}

// A window expanded over the map by its icon, beside the one that stays in the column.
async function windowExpanded(page: Page): Promise<void> {
  await openPanel(page, 'Inventory');
  await openPanel(page, 'Equipment');
  await page.getByRole('button', { name: 'Expand Equipment' }).click();
  await page.getByRole('button', { name: 'Put Equipment back' }).hover();
}

// What is carried and worn, both windows at once.
async function itemLists(page: Page): Promise<void> {
  await openPanel(page, 'Inventory');
  await openPanel(page, 'Equipment');
}

// The window of one carried item, opened by its name in the Inventory.
async function carriedItem(page: Page, name: string): Promise<void> {
  await openPanel(page, 'Inventory');
  const inventory = page.getByRole('region', { name: 'Inventory' });
  await inventory.getByRole('button', { name, exact: true }).click();
  await inventory.getByRole('button', { name: 'Close Inventory' }).click();
  await page
    .getByRole('region', { name, exact: true })
    .getByRole('heading')
    .scrollIntoViewIfNeeded();
  await page.mouse.move(4, 700);
}

// The Equipment window with what would change for one item.
async function compared(page: Page, compare: string): Promise<void> {
  await openPanel(page, 'Equipment');
  await page.getByRole('button', { name: compare }).first().click();
  await page.getByRole('list', { name: 'What would change' }).waitFor();
  await page.mouse.move(4, 700);
}

// The window of an item that lies in the vault's stash, opened from the stash's.
async function stashedItem(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'stash', exact: true }).first().click();
  await page.getByRole('button', { name: 'Keep' }).click();
  await page.getByRole('button', { name: 'cloak', exact: true }).first().click();
  await page.mouse.move(4, 700);
}

// The window of a stash with a single thing in it.
async function singleStash(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'dart (6)', exact: true }).first().click();
  await page.mouse.move(4, 700);
}

async function loginPage(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Log out' }).click();
  await page.getByRole('link', { name: 'Log in' }).first().click();
  await page.getByRole('heading', { name: 'Log in' }).waitFor();
}

// What two of the buttons go by, each in its window.
async function buttonSettings(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Settings: Throw' }).click();
  await page.getByRole('button', { name: 'Settings: Collect' }).click();
  await page.mouse.move(4, 700);
}

// The character's sheet, from its picture in the unit frame.
async function characterSheet(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Character sheet of alice' }).click();
  await page.getByRole('region', { name: 'Health' }).waitFor();
  await page.mouse.move(4, 700);
}

// The sheet, and a window opened from it by its link; then from that one, and so on.
async function openParts(page: Page, ...links: [link: string, title: string][]): Promise<void> {
  await characterSheet(page);
  let from = page.getByRole('region', { name: 'Character', exact: true });
  for (const [link, title] of links) {
    await from.getByRole('button', { name: link, exact: true }).first().click();
    from = page.getByRole('region', { name: title, exact: true });
    await from.locator('.window-body > *').first().waitFor();
  }
  await page.mouse.move(4, 700);
}

// What a strike at the target would draw, from the button's corner.
async function strikeOdds(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Odds: Strike' }).click();
  await page.getByRole('img', { name: 'The hit draw' }).waitFor();
  await page.mouse.move(4, 700);
}

// The sheet scrolled to one of its sections.
async function sheetSection(page: Page, name: string): Promise<void> {
  await characterSheet(page);
  await scrollTo(page, name);
}

async function scrollTo(page: Page, name: string): Promise<void> {
  await page
    .getByRole('region', { name, exact: true })
    .evaluate((section) => section.scrollIntoView());
}

// The goblin's sheet: its numbers, and what it and the player would do to each other.
async function goblinSheet(page: Page, section?: string): Promise<void> {
  await selectGoblin(page);
  await page.getByRole('region', { name: 'Against each other' }).waitFor();
  if (section !== undefined) await scrollTo(page, section);
}

// The jackal it saw before and doesn't see now: only what is remembered.
async function rememberedJackal(page: Page): Promise<void> {
  await mark(page, FOG_JACKAL).dispatchEvent('click');
  await page.getByText('Last seen here; out of sight now').first().waitFor();
  await page.mouse.move(4, 700);
}

// The player's character is killed: it leaves the area, and the game is over.
async function playerDies(page: Page): Promise<void> {
  await page.getByRole('region', { name: 'Your entity' }).waitFor();
  const changes = [
    { id: DESCENT, resourceKind: 'area', version: 4, childrenRemoved: [DESCENT_PLAYER] },
    { id: DESCENT_PLAYER, resourceKind: 'entity', deleted: true },
  ];
  for (const socket of socketControl.sockets)
    socket.send(JSON.stringify({ type: 'changes', area: DESCENT, changes }));
  await page.getByRole('region', { name: 'Result' }).waitFor();
}

// Lines about items, and a click on the name of one dropped: it lies in the stash now.
async function itemLines(page: Page): Promise<void> {
  await page.route('**/api/world/log?*', (route) => {
    const after = Number(new URL(route.request().url()).searchParams.get('after') ?? 0);
    return route.fulfill({ json: itemLog(after) });
  });
  for (const socket of socketControl.sockets) socket.send(JSON.stringify(itemFrame));
  await page.getByText('potion of speed').waitFor();
  await page.mouse.move(4, 700);
}

async function itemClicked(page: Page): Promise<void> {
  await itemLines(page);
  await page.locator('.log-scroll').getByRole('button', { name: 'hand axe' }).click();
  await page.mouse.move(4, 700);
}

// Potions drunk: what they did in the narrative, and what works on the player, in its frame and its sheet.
async function potionsDrunk(page: Page): Promise<void> {
  await page.route('**/api/world/log?*', (route) => {
    const after = Number(new URL(route.request().url()).searchParams.get('after') ?? 0);
    return route.fulfill({ json: drunkLog(after) });
  });
  await page.route('**/api/world/sheet?*', (route) => route.fulfill({ json: busySheet }));
  for (const socket of socketControl.sockets) socket.send(JSON.stringify(drunkFrame));
  await page.getByRole('list', { name: 'Working on it' }).waitFor();
  await page.getByText('works on you for').first().waitFor();
  await page.mouse.move(4, 700);
}

async function busySheetShown(page: Page): Promise<void> {
  await potionsDrunk(page);
  await openParts(page, ['accuracy', 'alice: accuracy, strike'], ['dexterity', 'alice: dexterity']);
}

// The goblin selected: what it is doing, and its numbers.
async function selectGoblin(page: Page): Promise<void> {
  await mark(page, DESCENT_GOBLIN).click();
  await page.mouse.move(4, 700);
}

// A creature selected among walls, its ranges on the map: as followed, the whole floor, zoomed in.
async function selectKobold(page: Page): Promise<void> {
  await mark(page, FOG_KOBOLD).click();
  await page.mouse.move(4, 700);
}

async function selectKoboldFitted(page: Page): Promise<void> {
  await selectKobold(page);
  await page.getByRole('button', { name: 'Fit', exact: true }).click();
  await page.mouse.move(4, 700);
}

async function selectKoboldZoomed(page: Page): Promise<void> {
  await selectKobold(page);
  await zoomAt(page, FOG_KOBOLD);
}

// The user's own character selected: it throws too, farther than it sees.
async function selectSelf(page: Page): Promise<void> {
  await mark(page, DESCENT_PLAYER).click();
  await page.mouse.move(4, 700);
}

// The dagger to be thrown at the giant, which is out of its range.
async function throwTooFar(page: Page): Promise<void> {
  await mark(page, DESCENT_GIANT).click();
  await page.getByRole('button', { name: 'Settings: Throw' }).click();
  await page.getByRole('radio', { name: 'dagger' }).click();
  await page.getByText('it flies').waitFor();
  await page.mouse.move(4, 700);
}

// The windows of a stash in reach and of a giant that is not, with what can be done with each.
async function thingActs(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'stash', exact: true }).first().click();
  await page.getByRole('button', { name: 'Keep' }).click();
  await page.getByRole('button', { name: 'hill giant', exact: true }).first().click();
  await page.getByRole('button', { name: /^Approach/ }).waitFor();
  await page.mouse.move(4, 700);
}

// A pebble to be thrown at the giant, beyond the sword's reach.
async function throwPebble(page: Page): Promise<void> {
  await mark(page, DESCENT_GIANT).click();
  await page.getByRole('button', { name: 'Throw', exact: true }).getByText('%').waitFor();
  await page.mouse.move(4, 700);
}

// The Narrative tab: the same fight, told to the player.
async function narrative(page: Page): Promise<void> {
  await showMessages(page);
}

// The narrative's beginning: who is in view.
async function narrativeStart(page: Page): Promise<void> {
  await narrative(page);
  await page.locator('.log-scroll').evaluate((log) => {
    log.scrollTop = 0;
  });
}

// The Game tab at the line of what the rat's death gave.
async function experienceLine(page: Page): Promise<void> {
  await gameLog(page);
  await page.locator('.log-entry', { hasText: 'experience ->' }).scrollIntoViewIfNeeded();
}

// The dead rat's name clicked in the narrative: its corpse is selected.
async function selectDeadRat(page: Page): Promise<void> {
  await narrative(page);
  await page.locator('.log-entry', { hasText: 'the giant rat dies!' }).locator('.log-name').click();
  await page.mouse.move(4, 700);
}

// Keyboard focus (#565): a key press first, so the browser matches :focus-visible.
async function focusMark(page: Page, id: string, select: boolean): Promise<void> {
  const target = mark(page, id);
  if (select) await target.click();
  await page.keyboard.press('Shift');
  await target.focus();
}

async function scoresShown(page: Page): Promise<void> {
  await page.getByRole('table').waitFor();
}

// The last page of them, scrolled to the links to the other pages.
async function scoresEnd(page: Page): Promise<void> {
  await page.getByRole('navigation', { name: 'Pages' }).scrollIntoViewIfNeeded();
}

/** The descent's player, who has the View toolbar. */
const PLAYER = { path: `${DESCENT_BASE}1${DESCENT_AREA}`, title: 'Dungeon 2' };

export const scenes: Scene[] = [
  {
    name: 'preferences-general',
    path: '/preferences',
    title: 'Preferences',
    bare: true,
    show: async () => {},
  },
  {
    name: 'preferences-keys',
    path: '/preferences?tab=keys',
    title: 'Preferences',
    bare: true,
    show: async () => {},
  },
  {
    name: 'preferences-messages',
    path: '/preferences?tab=messages',
    title: 'Preferences',
    bare: true,
    show: async () => {},
  },
  { name: 'home', path: '/', title: 'Scarcity', bare: true, show: async () => {} },
  { name: 'login', path: '/', title: 'Scarcity', bare: true, show: loginPage },
  { name: 'games', path: '/games', title: 'Games', bare: true, show: async () => {} },
  {
    name: 'new-game',
    path: '/games/new',
    title: 'New game',
    bare: true,
    show: async (page) => {
      await page.getByLabel('Race').waitFor();
    },
  },
  {
    name: 'new-game-named',
    path: '/games/new',
    title: 'New game',
    bare: true,
    show: async (page) => {
      await page.getByLabel('Name (optional)').fill('Zoë the Bold');
    },
  },
  {
    name: 'descent',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async () => {},
  },
  {
    name: 'rest-disturbed',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: restDisturbed,
  },
  {
    name: 'enchanted-mob',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: enchantedMob,
  },
  {
    name: 'descent-skills',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: skillsPanel,
  },
  {
    name: 'sheet-hurt',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => characterSheet(page),
  },
  {
    name: 'sheet-whole',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => characterSheet(page),
  },
  {
    name: 'number-hp',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) =>
      openParts(
        page,
        ['hp', 'alice: max hp'],
        ['dexterity', 'alice: dexterity'],
        ['+32.93%', 'alice: diminishing returns'],
      ),
  },
  {
    name: 'number-regeneration',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openParts(page, ['regen', 'alice: regeneration']),
  },
  {
    name: 'number-armour',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openParts(page, ['armour against slashing', 'alice: armour against slashing']),
  },
  {
    name: 'number-evasion',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openParts(page, ['evasion', 'alice: evasion']),
  },
  {
    name: 'number-damage',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openParts(page, ['damage', 'alice: damage, strike']),
  },
  {
    name: 'number-damage-curve',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async (page) => {
      await openParts(page, ['damage', 'alice: damage, strike']);
      const chart = page.getByRole('img', { name: 'The damage draw' });
      await chart.evaluate((picture) => picture.scrollIntoView());
    },
  },
  {
    name: 'number-level',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) =>
      openParts(page, ['4.664 experience to the next', 'alice: experience to the next level']),
  },
  {
    name: 'strike-odds',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: strikeOdds,
  },
  {
    name: 'strike-odds-damage',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async (page) => {
      await strikeOdds(page);
      const chart = page.getByRole('img', { name: 'The damage of a hit' });
      await chart.evaluate((picture) => picture.scrollIntoView());
    },
  },
  {
    name: 'sheet-highest',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async (page) => {
      await page.route('**/api/world/sheet?*', (route) =>
        route.fulfill({ json: { ...(busySheet as object), level: { level: 64 } } }),
      );
      await characterSheet(page);
      await scrollTo(page, 'Health');
    },
  },
  {
    name: 'sheet-offence',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => sheetSection(page, 'Strike: short sword'),
  },
  {
    name: 'sheet-actions',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => sheetSection(page, 'Actions'),
  },
  {
    name: 'action-step',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openParts(page, ['Step', 'alice: step']),
  },
  {
    name: 'sheet-mob',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => goblinSheet(page),
  },
  {
    name: 'sheet-mob-against',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => goblinSheet(page, 'Against each other'),
  },
  { name: 'sheet-remembered', path: FOG_PATH, title: 'Dungeon 3', show: rememberedJackal },
  {
    name: 'own-selected',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async (page) => {
      await mark(page, DESCENT_PLAYER).click();
      await page.mouse.move(4, 700);
    },
  },
  {
    name: 'potions',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => openPanel(page, 'Inventory'),
  },
  { name: 'item-lists', path: `${VAULT_BASE}00`, title: 'Vault', show: itemLists },
  {
    name: 'item-weapon',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => carriedItem(page, 'fine short sword of cleaving (3)'),
  },
  {
    name: 'item-shield',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => carriedItem(page, 'buckler'),
  },
  {
    name: 'equipment',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => openPanel(page, 'Equipment'),
  },
  {
    name: 'equip-preview',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => compared(page, 'Compare with greatsword'),
  },
  {
    name: 'unequip-preview',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => compared(page, 'Compare without buckler'),
  },
  { name: 'item-stashed', path: `${VAULT_BASE}00`, title: 'Vault', show: stashedItem },
  {
    name: 'item-single-stash',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: singleStash,
  },
  {
    name: 'potions-drunk',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: potionsDrunk,
  },
  {
    name: 'potions-sheet',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: async (page) => {
      await potionsDrunk(page);
      await characterSheet(page);
    },
  },
  {
    name: 'potions-sheet-offence',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: busySheetShown,
  },
  {
    name: 'descent-mob',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: selectGoblin,
  },
  {
    name: 'ranges-mob',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: selectKobold,
  },
  {
    name: 'ranges-mob-floor',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: selectKoboldFitted,
  },
  {
    name: 'ranges-mob-zoomed',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: selectKoboldZoomed,
  },
  {
    name: 'ranges-own',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: selectSelf,
  },
  {
    name: 'log-expanded',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: logSearched,
  },
  {
    name: 'button-settings',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: buttonSettings,
  },
  {
    name: 'thing-acts',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: thingActs,
  },
  {
    name: 'windows',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: windowsOpen,
  },
  {
    name: 'window-expanded',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: windowExpanded,
  },
  {
    name: 'log-items',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: itemLines,
  },
  {
    name: 'log-item-clicked',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: itemClicked,
  },
  {
    name: 'descent-stairs-hover',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => page.locator('[data-entity-id][aria-label="stairs down"]').hover(),
  },
  {
    name: 'descent-mob-hover',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: (page) => mark(page, DESCENT_GOBLIN).hover(),
  },
  {
    name: 'descent-throw',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: throwPebble,
  },
  {
    name: 'descent-throw-far',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: throwTooFar,
  },
  {
    name: 'descent-log',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: gameLog,
  },
  {
    name: 'descent-narrative',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: narrative,
  },
  {
    name: 'descent-narrative-start',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: narrativeStart,
  },
  {
    name: 'descent-log-experience',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: experienceLine,
  },
  {
    name: 'descent-corpse',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: selectDeadRat,
  },
  {
    name: 'descent-stairs-taken',
    path: `${DESCENT_BASE}1${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: stairsTaken,
  },
  {
    name: 'descent-died',
    path: `${DESCENT_BASE}8${DESCENT_AREA}`,
    title: 'Dungeon 2',
    show: playerDies,
  },
  {
    name: 'game-died',
    path: `${DESCENT_BASE}8`,
    title: 'Descent',
    bare: true,
    show: async (page) => {
      await page.getByRole('region', { name: 'Result' }).waitFor();
    },
  },
  {
    name: 'game-won',
    path: `${DESCENT_BASE}a`,
    title: 'Descent',
    bare: true,
    show: async (page) => {
      await page.getByRole('region', { name: 'Result' }).waitFor();
    },
  },
  {
    name: 'game-archived',
    path: `${DESCENT_BASE}9`,
    title: 'Descent',
    bare: true,
    show: async (page) => {
      await page.getByText(/This game is archived/).waitFor();
    },
  },
  { name: 'scores', path: '/scores', title: 'High scores', bare: true, show: scoresShown },
  { name: 'scores-end', path: '/scores?page=2', title: 'High scores', bare: true, show: scoresEnd },
  { name: 'new-game-error', path: '/games/new', title: 'New game', bare: true, show: nameRefused },
  { name: 'area', show: async () => {} },
  { name: 'area-list', show: areaList },
  { name: 'game-areas', show: gamePage },
  { name: 'game-one-area', show: soloGamePage },
  { name: 'game-abandon-confirm', show: abandonConfirm },
  { name: 'game-abandoned', show: abandoned },
  { name: 'area-list-all', show: areaListAll },
  { name: 'hover', show: (page) => mark(page, HUMANOID).hover() },
  { name: 'log-hover', show: hoverLog },
  { name: 'messages', show: gameLog },
  { name: 'messages-all', show: showEverything },
  { name: 'replay-intent', show: replayIntent },
  { name: 'messages-client', show: clientTab },
  { name: 'messages-client-lost', show: lostConnection },
  {
    name: 'messages-client-failed',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: failedRequest,
  },
  { name: 'focused', show: (page) => focusMark(page, MOUSE, false) },
  { name: 'focused-selected', show: (page) => focusMark(page, MOUSE, true) },
  { name: 'selected', show: (page) => mark(page, MOUSE).click() },
  { name: 'select-mouse-centre', show: pressMouseCentre },
  { name: 'stairs-selected', show: (page) => stairsSelected(page, STAIRS, 'link') },
  {
    name: 'stairs-no-area',
    path: DUNGEON_PATH,
    title: 'Dungeon 3',
    show: (page) => stairsSelected(page, DUNGEON_STAIRS, 'none'),
  },
  { name: 'wall-selected', show: (page) => mark(page, WALL).click() },
  { name: 'bedrock-wall-selected', show: (page) => mark(page, BEDROCK_WALL).click() },
  { name: 'floor-cells', show: floorCells },
  { name: 'floor-cell-selected', show: floorCellSelected },
  { name: 'fog', path: FOG_PATH, title: 'Dungeon 3', show: async () => {} },
  {
    name: 'fog-in-sight',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: (page) => page.getByLabel('In sight only').check(),
  },
  { name: 'fog-floor-cells', path: FOG_PATH, title: 'Dungeon 3', show: floorCells },
  { name: 'fog-floor-hover', path: FOG_PATH, title: 'Dungeon 3', show: rememberedFloorHover },
  { name: 'fog-remembered-hover', path: FOG_PATH, title: 'Dungeon 3', show: rememberedHover },
  { name: 'noises', path: FOG_PATH, title: 'Dungeon 3', show: noises },
  { name: 'unseen-attack', path: FOG_PATH, title: 'Dungeon 3', show: unseenAttack },
  {
    name: 'noises-log',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: async (page) => {
      await noises(page);
      await gameLog(page);
    },
  },
  {
    name: 'noises-skills',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: async (page) => {
      await noises(page);
      await openPanel(page, 'Skills');
    },
  },
  {
    name: 'asleep-zoomed',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: async (page) => {
      await noises(page);
      await zoomAt(page, FOG_KOBOLD);
      await zoomAt(page, FOG_KOBOLD);
    },
  },
  {
    name: 'asleep-hover',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: (page) => noisesHover(page, FOG_KOBOLD),
  },
  {
    name: 'asleep-remembered-hover',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: (page) => noisesHover(page, FOG_JACKAL),
  },
  { name: 'vault', path: `${VAULT_BASE}00`, title: 'Vault', show: async () => {} },
  { name: 'bestiary', path: BESTIARY_PATH, title: 'Bestiary', show: async () => {} },
  {
    name: 'bestiary-zoomed',
    path: BESTIARY_PATH,
    title: 'Bestiary',
    show: async (page) => {
      const kobold = 'entity:00000000-0000-4000-8000-000000000722';
      await zoomAt(page, kobold);
      await zoomAt(page, kobold);
    },
  },
  {
    name: 'creatures-animals',
    path: BESTIARY_PATH,
    title: 'Bestiary',
    show: async (page) => {
      const ant = 'entity:00000000-0000-4000-8000-000000000732';
      await zoomAt(page, ant);
    },
  },
  {
    name: 'creatures-people',
    path: BESTIARY_PATH,
    title: 'Bestiary',
    show: async (page) => {
      const zombie = 'entity:00000000-0000-4000-8000-000000000736';
      await zoomAt(page, zombie);
    },
  },
  {
    name: 'gear-goblin',
    path: BESTIARY_PATH,
    title: 'Bestiary',
    show: async (page) => {
      const goblin = 'entity:00000000-0000-4000-8000-000000000710';
      for (let i = 0; i < 3; i += 1) await zoomAt(page, goblin);
    },
  },
  {
    name: 'gear-row',
    path: BESTIARY_PATH,
    title: 'Bestiary',
    show: async (page) => {
      const ogre = 'entity:00000000-0000-4000-8000-000000000723';
      await zoomAt(page, ogre);
      await zoomAt(page, ogre);
    },
  },
  { name: 'remains', path: GRAVEYARD_PATH, title: 'Graveyard', show: async () => {} },
  {
    name: 'remains-selected',
    path: GRAVEYARD_PATH,
    title: 'Graveyard',
    show: (page) => mark(page, ROTTEN_GOBLIN).click(),
  },
  { name: 'blood', path: BATTLEFIELD_PATH, title: 'Battlefield', show: async () => {} },
  { name: 'blood-log', path: BATTLEFIELD_PATH, title: 'Battlefield', show: showEverything },
  {
    name: 'blood-zoomed',
    path: BATTLEFIELD_PATH,
    title: 'Battlefield',
    show: (page) => zoomAt(page, WALL_BLOOD),
  },
  // Splats lie on each other, so the one on the wall is sent its click: a click at its place lands on the top one.
  {
    name: 'blood-selected',
    path: BATTLEFIELD_PATH,
    title: 'Battlefield',
    show: (page) => mark(page, WALL_BLOOD).dispatchEvent('click'),
  },
  {
    name: 'preferences',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: async (page) => {
      await page.getByRole('link', { name: 'Preferences' }).click();
      await page.getByRole('checkbox', { name: 'Show floor cells' }).check();
    },
  },
  { name: 'wait-your-turn', path: `${VAULT_BASE}00`, title: 'Vault', show: waitForWait },
  {
    name: 'wait-not-your-turn',
    path: `${VAULT_BASE}10`,
    title: 'Vault (mouse to act)',
    show: waitForWait,
  },
  {
    name: 'stuck-turn',
    path: `${VAULT_BASE}10`,
    title: 'Vault (mouse to act)',
    show: (page) => turnIsStuck(page, VAULT_MOUSE),
  },
  {
    name: 'stuck-turn-unseen',
    path: `${VAULT_BASE}10`,
    title: 'Vault (mouse to act)',
    show: unseenTurnIsStuck,
  },
  { name: 'wait-error', path: `${VAULT_BASE}00`, title: 'Vault', show: waitRefused },
  {
    name: 'inventory',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => openPanel(page, 'Inventory'),
  },
  {
    name: 'equipment',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => openPanel(page, 'Equipment'),
  },
  { name: 'navigate-corner', path: QUIET_PATH, title: 'Dungeon 3', show: navigateCorner },
  { name: 'navigate-walking', path: QUIET_PATH, title: 'Dungeon 3', show: navigateWalking },
  {
    name: 'navigate-mob',
    path: FOG_PATH,
    title: 'Dungeon 3',
    show: navigateOneStep,
  },
  { name: 'navigate-chase', path: FOG_PATH, title: 'Dungeon 3', show: navigateChase },
  {
    name: 'vault-zoomed',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => zoomVault(page, false),
  },
  {
    name: 'vault-recentred',
    path: `${VAULT_BASE}00`,
    title: 'Vault',
    show: (page) => zoomVault(page, true),
  },
  { name: 'dungeon', path: DUNGEON_PATH, title: 'Dungeon 3', show: async () => {} },
  { name: 'following', show: follow },
  { name: 'zoomed', show: zoomMap },
  { name: 'struck', show: struck },
  { name: 'replay', show: enterReplay },
  { name: 'moving', show: walking },
  { name: 'moving-on', show: walkingOn },
  { name: 'interrupted', show: interrupted },
  { name: 'chat', ...PLAYER, show: chatConversation },
  { name: 'chat-empty', ...PLAYER, show: chatEmpty },
  { name: 'chat-refused', ...PLAYER, show: chatRefused },
  { name: 'chat-unread', ...PLAYER, show: chatUnread },
  { name: 'chat-spectator', show: chatSpectator },
  { name: 'chat-floating', ...PLAYER, show: chatFloating },
  { name: 'chat-edit', ...PLAYER, show: chatEditing },
  { name: 'chat-delete', ...PLAYER, show: chatDeleting },
  { name: 'chat-edit-deleted', ...PLAYER, show: chatEditDeleted },
  { name: 'chat-keys-held', ...PLAYER, show: chatKeysHeld },
];
