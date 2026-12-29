// Test support: the appearances the game writes on entities (docs/creatures.md, "Appearance"), so a test entity
// is drawn as the game's would be. A mob class's from libs/world-model's dump, every other prototype's from its
// appearances.json. Read at test time, not imported: the client's Docker build has no libs/ to type-check against.
import { readFileSync } from 'node:fs';

/**
 * An appearance as the game writes it. Not `manifest.ts`'s `Appearance`: importing that would pull the Vite-only
 * sprite imports into `screenshots/`, which uses this file too. It is assignable to it.
 */
export interface GameAppearance {
  category: string;
  colours: Record<string, string>;
  overlays: string[];
  equipment: GameWorn[];
}

/** An item drawn on its wearer, as the game writes it. */
export interface GameWorn {
  overlay: string;
  colours: Record<string, string>;
  quality?: string;
}

/** How an item looks (`appearances.json` `equipment` and `otherItems`). */
interface Look {
  overlay: string;
  colours?: Record<string, string>;
  recolour?: Record<string, string>;
}

const CODEX = '../../libs/codex/src';

/** The words of the item qualities (`Quality.java`). */
const QUALITIES = ['crude', 'fine', 'masterwork'];

/** A line of the dump: a mob class's prototype, of which a test needs only these. */
interface MobLine {
  prototype: string;
  appearance: GameAppearance;
}

/** `appearances.json`: the appearances of the prototypes that are data. */
interface AppearancesFile {
  appearances: Record<string, GameAppearance>;
  equipment: Record<string, Look>;
  otherItems: Record<string, Look>;
}

const appearancesFile = JSON.parse(
  readFileSync(`${CODEX}/main/resources/appearances.json`, 'utf8'),
) as AppearancesFile;

const mobs = readFileSync(`${CODEX}/test/resources/golden/mobs.jsonl`, 'utf8')
  .split('\n')
  .filter((line) => line.trim() !== '')
  .map((line) => JSON.parse(line) as MobLine);

/** What the game writes as `look` on an item of `prototype`. */
export function lookOfItem(prototype: string): GameWorn | undefined {
  const look = appearancesFile.equipment[prototype] ?? appearancesFile.otherItems[prototype];
  return look && { overlay: look.overlay, colours: look.colours ?? {} };
}

/** The game's appearance of each prototype, by prototype. */
export const gameAppearances: Readonly<Record<string, GameAppearance>> = {
  ...appearancesFile.appearances,
  ...Object.fromEntries(mobs.map((mob) => [mob.prototype, mob.appearance])),
};

/** The game's appearance of `prototype`; throws when it has none, so a test can't draw a disc by mistake. */
export function appearanceFor(prototype: string): GameAppearance {
  const appearance = gameAppearances[prototype];
  if (appearance === undefined) throw new Error(`no game appearance for ${prototype}`);
  return appearance;
}

/** An entity's fields for `prototype`, with the appearance the game writes on it. */
export function drawnAs(prototype: string) {
  return { prototype, appearance: appearanceFor(prototype) };
}

/** The look of a `wearing` entry's item, and the quality its word names (`Quality.ofWorn`), if any. */
function codexLook(entry: string): { look: Look; quality: string | undefined } {
  const quality = QUALITIES.find((word) => entry.startsWith(`${word}-`));
  const item = quality === undefined ? entry : entry.slice(quality.length + 1);
  const look = appearancesFile.equipment[item];
  if (look === undefined) throw new Error(`no look for ${item}`);
  return { look, quality };
}

/**
 * The game's appearance of `prototype` wearing `items` (a creature's `wearing`: item prototypes in slot order, each
 * with its quality's word in front when it has one, `fine-longsword`), dressed as the game dresses it
 * (`Appearance.dressed`): each look's `recolour` over the slots it has, its overlay in its own colours, and its
 * quality. For screenshots of equipped creatures; the game's own tests pin the dressing.
 */
export function dressedAs(prototype: string, items: string[]) {
  const appearance = appearanceFor(prototype);
  const colours = { ...appearance.colours };
  const equipment: GameWorn[] = [];
  for (const entry of items) {
    const { look, quality } = codexLook(entry);
    for (const [slot, colour] of Object.entries(look.recolour ?? {}))
      if (slot in colours) colours[slot] = colour;
    equipment.push({
      overlay: look.overlay,
      colours: look.colours ?? {},
      ...(quality === undefined ? {} : { quality }),
    });
  }
  return { prototype, wearing: items, appearance: { ...appearance, colours, equipment } };
}
