// The module's test: manifest, sheets and prototype coverage. Exits 1 on any problem.
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import Ajv from 'ajv';
import { XMLParser } from 'fast-xml-parser';
import { loadAppearances, loadItems, loadManifest, loadMobs, loadSheets, overlayAnchors, readJson, GAME_APPEARANCES, repo, root, contrast, slotsIn, symbolBodies, DARK_GROUND, ITEM_DUMP, MOB_DUMP, MIN_SAMPLE_CONTRAST } from './lib.mjs';
import { elementProblems } from './svg-rules.mjs';

const PROTOTYPE_DIRS = [
  'libs/world-model/src/main/resources/prototypes',
  'libs/world-seed/src/main/resources/seed',
];
const NO_SPRITE = new Set(['placeholder']);
/** The materials catalogue (docs/areas.md, "Materials"): each names the patterns a game may draw it with. */
const MATERIALS = 'libs/world-model/src/main/resources/materials.json';
/** The game's body categories and their equipment slots (docs/items.md, "Equipment"). */
const BODY_CATEGORIES = 'libs/world-model/src/main/resources/categories.json';
/** The entity kinds that are creatures, and so have a body category. */
const CREATURE_KINDS = new Set(['mob', 'npc', 'player']);
const STATE_RULES = {
  idle: [2, 4], moving: [4, 4], acting: [2, 4], 'acted-upon': [2, 4],
};
const REDUCED_STATES = { stone: ['idle', 'moving'] };
/**
 * The remains states, optional on an animated category: `dead` (a corpse, lying) and `bones` (its skeleton),
 * each 2-3 poses the client picks one of and turns (frameMs 0). A bones frame paints only with `bone` and `outline`.
 */
const REMAINS_RULES = { dead: [2, 3], bones: [2, 3] };
const REMAINS_SLOTS = new Set(['bone', 'outline']);
/** A decal (a stain's splats) has one state, `splat`, of 3-4 frames the client picks one of (frameMs 0). */
const SPLAT_FRAMES = [3, 4];
/** A static category has one state, `static`: one frame, or shapes the client picks one of (frameMs 0). */
const STATIC_FRAMES = [1, 4];
/** The game's item qualities: `qualities` has a mark for each, and each equipment overlay a `mark` point for it. */
const QUALITY_WORDS = 'libs/world-model/src/main/java/com/pessimisticit/scarcity/world/model/Quality.java';
/** The game's blood colours: the stains' `bloodColors` covers every one. */
const BLOOD_COLORS = 'libs/world-model/src/main/java/com/pessimisticit/scarcity/world/model/BloodColor.java';
/** What the game's floors are made of: `floors` covers every one. */
const FLOORS = 'libs/world-model/src/main/java/com/pessimisticit/scarcity/world/model/Floor.java';
/** Size caps per symbol: a sprite frame or overlay, and a pattern's one tile. A backstop against pasted-in art, not a style rule. */
const MAX_FRAME_BYTES = 2 * 1024;
const MAX_TILE_BYTES = 12 * 1024;
const SPRITE_BOX = '-16 -16 32 32';
const TILE_BOX = '0 0 64 64';
/** The viewBox a sheet and its symbols use: a pattern's tile, else the sprite grid. */
const boxOf = (file) => (file.startsWith('patterns/') ? TILE_BOX : SPRITE_BOX);

const problems = [];
const fail = (message) => problems.push(message);

const manifest = loadManifest();
const sheets = loadSheets(manifest);
/** What the game draws each prototype as (docs/creatures.md, "Appearance"): the client draws these. */
const appearances = loadAppearances();

/** The slots a pattern tile may paint with: patterns are not recoloured, the generic four name their parts. */
const PATTERN_SLOTS = new Set(['body', 'accent', 'detail', 'outline']);

/** `colours` gives each of `slots` a colour and nothing else (`what` names it in a failure). */
function checkColours(what, colours, slots) {
  const missing = Object.keys(slots).filter((slot) => !colours[slot]);
  const extra = Object.keys(colours).filter((slot) => !slots[slot]);
  if (missing.length) fail(`${what}: no colour for slot ${missing.join(', ')}`);
  if (extra.length) fail(`${what}: ${extra.join(', ')} is not a slot of its category`);
}

/**
 * Paint slots: a frame paints only with its category's slots, an overlay only with the slots of every
 * category an appearance hangs it on, an effect icon only with its kind's colours, a pattern with the generic
 * four. A sample gives every slot a colour, and a large slot's must stand out from the dark ground, or the
 * sprite vanishes at 16 px.
 */
function checkSlots() {
  const bodies = symbolBodies(sheets);
  const uses = (id, allowed, what) => {
    const stray = [...slotsIn(bodies[id] ?? '')].filter((slot) => !allowed.has(slot));
    if (stray.length) fail(`${id}: paints with ${stray.join(', ')}, not a slot of ${what}`);
  };
  for (const [name, category] of Object.entries(manifest.categories)) {
    const slots = new Set(Object.keys(category.slots));
    for (const [state, { frames }] of Object.entries(category.states)) {
      for (const id of frames) uses(id, state === 'bones' ? REMAINS_SLOTS : slots, state === 'bones' ? 'a bones frame (bone, outline)' : `category ${name}`);
    }
    if (!category.sample) continue;
    checkColours(`category ${name} sample`, category.sample, category.slots);
    for (const [slot, { large }] of Object.entries(category.slots)) {
      const colour = category.sample[slot];
      if (large && colour && contrast(colour, DARK_GROUND) < MIN_SAMPLE_CONTRAST) {
        fail(`category ${name}: sample ${slot} ${colour} (a large slot) has contrast ${contrast(colour, DARK_GROUND).toFixed(2)} with the dark ground, need ${MIN_SAMPLE_CONTRAST}`);
      }
    }
  }
  for (const [proto, appearance] of Object.entries(appearances)) {
    const category = manifest.categories[appearance.category];
    if (!category) continue;
    for (const o of appearance.overlays) {
      const overlay = manifest.overlays[o];
      if (overlay) uses(typeof overlay === 'string' ? overlay : overlay.symbol, new Set(Object.keys(category.slots)), `category ${appearance.category} (appearance ${proto})`);
    }
  }
  for (const [kind, { symbol, colours }] of Object.entries(manifest.effects.kinds)) uses(symbol, new Set(Object.keys(colours)), `effect kind ${kind}'s colours`);
  for (const [quality, { symbol, colours }] of Object.entries(manifest.qualities)) uses(symbol, new Set(['outline', ...Object.keys(colours)]), `quality ${quality}'s colours (and the wearer's outline)`);
  for (const name of Object.keys(manifest.patterns)) uses(`pattern.${name}`, PATTERN_SLOTS, 'a pattern (body, accent, detail, outline)');
}

function checkSchema() {
  const validate = new Ajv({ allErrors: true, strict: true }).compile(readJson(join(root, 'sprites.schema.json')));
  if (!validate(manifest)) {
    for (const e of validate.errors) fail(`sprites.json ${e.instancePath || '/'} ${e.message}`);
  }
}

const parser = new XMLParser({
  preserveOrder: true, ignoreAttributes: false, attributeNamePrefix: '', trimValues: false,
});

/** Parse a sheet; returns the list of `symbol` nodes as {id, node}. */
function parseSheet(file, text) {
  if (/<!DOCTYPE|<!ENTITY|<\?xml-stylesheet/i.test(text)) fail(`${file}: DOCTYPE, ENTITY and stylesheets are not allowed`);
  const cap = file.startsWith('patterns/') ? MAX_TILE_BYTES : MAX_FRAME_BYTES;
  for (const [symbol, id] of text.matchAll(/<symbol id="([^"]*)"[\s\S]*?<\/symbol>/g)) {
    const bytes = Buffer.byteLength(symbol);
    if (bytes > cap) fail(`${file} ${id}: ${bytes} bytes, the limit is ${cap} a symbol`);
  }
  let tree;
  try {
    tree = parser.parse(text);
  } catch (e) {
    fail(`${file}: not XML: ${e.message}`);
    return [];
  }
  const roots = tree.filter((n) => !('#text' in n) || n['#text'].trim());
  const svg = roots[0];
  if (roots.length !== 1 || !svg.svg) {
    fail(`${file}: the root must be a single <svg>`);
    return [];
  }
  const attrs = svg[':@'] ?? {};
  if (attrs.viewBox !== boxOf(file)) fail(`${file}: <svg> viewBox must be "${boxOf(file)}"`);
  const symbols = [];
  for (const child of svg.svg) {
    if ('#text' in child) {
      if (child['#text'].trim()) fail(`${file}: stray text`);
    } else if (child.symbol) {
      symbols.push({ id: child[':@']?.id, node: child });
    } else {
      fail(`${file}: only <symbol> may sit directly in <svg>, found <${Object.keys(child)[0]}>`);
    }
  }
  return symbols;
}

function checkSymbol(file, { id, node }) {
  if (!id) return fail(`${file}: a symbol has no id`);
  if (node[':@'].viewBox !== boxOf(file)) fail(`${file} ${id}: viewBox must be "${boxOf(file)}"`);
  const bounds = boxOf(file) === TILE_BOX ? { min: 0, max: 64 } : { min: -16, max: 16 };
  for (const p of elementProblems(node, bounds)) fail(`${file} ${id}: ${p}`);
}

function parseAll() {
  const found = {};
  for (const [file, text] of Object.entries(sheets)) {
    for (const symbol of parseSheet(file, text)) {
      checkSymbol(file, symbol);
      if (found[symbol.id]) fail(`${file}: duplicate symbol id ${symbol.id}`);
      found[symbol.id] = file;
    }
  }
  return found;
}

function checkStates(name, category) {
  const states = Object.keys(category.states);
  if (category.kind === 'static') {
    const still = category.states.static;
    const [min, max] = STATIC_FRAMES;
    if (states.join() !== 'static' || still.frames.length < min || still.frames.length > max || still.frameMs !== 0) {
      fail(`category ${name}: a static category has one state "static" of ${min}-${max} frames, frameMs 0`);
    }
    return;
  }
  if (category.kind === 'decal') {
    const splat = category.states.splat;
    const [min, max] = SPLAT_FRAMES;
    if (states.join() !== 'splat' || splat.frames.length < min || splat.frames.length > max || splat.frameMs !== 0) {
      fail(`category ${name}: a decal has one state "splat" of ${min}-${max} frames, frameMs 0`);
    }
    return;
  }
  const expected = REDUCED_STATES[name] ?? Object.keys(STATE_RULES);
  const living = states.filter((s) => !REMAINS_RULES[s]);
  if (living.slice().sort().join() !== expected.slice().sort().join()) fail(`category ${name}: states must be ${expected.join(', ')} (and optionally dead, bones), got ${states.join(', ')}`);
  for (const [state, { frames, frameMs }] of Object.entries(category.states)) {
    const remains = REMAINS_RULES[state];
    const [min, max] = remains ?? STATE_RULES[state] ?? [1, 4];
    if (frames.length < min || frames.length > max) fail(`category ${name} ${state}: ${frames.length} frames, need ${min}-${max}`);
    if (remains && frameMs !== 0) fail(`category ${name} ${state}: frameMs must be 0 (its frames are poses, not an animation)`);
    if (!remains && !(frameMs > 0)) fail(`category ${name} ${state}: frameMs must be above 0`);
  }
  checkAnchors(name, category);
}

/** Anchors: one set per frame, inside the box, and an `impact` on every acted-upon frame (the effect icon goes there). */
function checkAnchors(name, category) {
  for (const [state, { frames, anchors }] of Object.entries(category.states)) {
    if (anchors && anchors.length !== frames.length) fail(`category ${name} ${state}: ${anchors.length} anchor sets for ${frames.length} frames`);
    frames.forEach((id, i) => {
      const set = anchors?.[i] ?? {};
      for (const [label, [x, y]] of Object.entries(set)) {
        if (Math.abs(x) > 16 || Math.abs(y) > 16) fail(`${id}: anchor ${label} (${x}, ${y}) is outside the box`);
      }
      if (state === 'acted-upon' && !set.impact) fail(`${id}: an acted-upon frame needs an impact anchor (where the effect icon is drawn)`);
    });
  }
}

function checkSymbolsMatchManifest(found) {
  const named = new Set();
  for (const [name, category] of Object.entries(manifest.categories)) {
    checkStates(name, category);
    for (const [state, { frames }] of Object.entries(category.states)) {
      frames.forEach((id, i) => {
        named.add(id);
        if (id !== `${name}.${state}.${i}`) fail(`category ${name}: frame ${id} should be ${name}.${state}.${i}`);
        if (found[id] !== category.file) fail(`symbol ${id} is not in ${category.file}`);
      });
    }
  }
  for (const [name, overlay] of Object.entries(manifest.overlays)) {
    const id = typeof overlay === 'string' ? overlay : overlay.symbol;
    named.add(id);
    if (id !== `overlay.${name}`) fail(`overlay ${name}: id should be overlay.${name}`);
    if (found[id] !== 'overlays.svg') fail(`overlay symbol ${id} is not in overlays.svg`);
  }
  for (const [name, { symbol }] of Object.entries(manifest.items)) {
    named.add(symbol);
    if (symbol !== `item.${name}`) fail(`item picture ${name}: symbol should be item.${name}`);
    if (found[symbol] !== 'items.svg') fail(`item symbol ${symbol} is not in items.svg`);
  }
  for (const [quality, { symbol }] of Object.entries(manifest.qualities)) {
    named.add(symbol);
    if (symbol !== `quality.${quality}`) fail(`quality ${quality}: symbol should be quality.${quality}`);
    if (found[symbol] !== 'overlays.svg') fail(`quality symbol ${symbol} is not in overlays.svg`);
  }
  for (const [kind, { symbol }] of Object.entries(manifest.effects.kinds)) {
    named.add(symbol);
    if (symbol !== `effect.${kind}`) fail(`effect ${kind}: symbol should be effect.${kind}`);
    if (found[symbol] !== 'effects.svg') fail(`effect symbol ${symbol} is not in effects.svg`);
  }
  const kinds = manifest.effects.kinds;
  if (!kinds[manifest.effects.default]) fail(`effects: default ${manifest.effects.default} is not a kind`);
  for (const [type, kind] of Object.entries(manifest.effects.types)) {
    if (!kinds[kind]) fail(`effects: type ${type} maps to unknown kind ${kind}`);
  }
  for (const [name, pattern] of Object.entries(manifest.patterns)) {
    const id = `pattern.${name}`;
    named.add(id);
    if (pattern.file !== `patterns/${name}.svg`) fail(`pattern ${name}: file should be patterns/${name}.svg`);
    if (found[id] !== pattern.file) fail(`pattern symbol ${id} is not in ${pattern.file}`);
  }
  for (const [material, pattern] of Object.entries(manifest.materials)) {
    if (!manifest.patterns[pattern]) fail(`material ${material}: unknown pattern ${pattern}`);
  }
  for (const id of Object.keys(found)) {
    if (!named.has(id)) fail(`stray symbol ${id} (not named in sprites.json)`);
  }
}

/** Every appearance of the game names a known category, gives each of its slots a colour, and uses known overlays. */
function checkAppearances() {
  for (const [proto, appearance] of Object.entries(appearances)) {
    const category = manifest.categories[appearance.category];
    if (!category) {
      fail(`appearance ${proto}: unknown category ${appearance.category}`);
      continue;
    }
    checkColours(`appearance ${proto}`, appearance.colours, category.slots);
    for (const o of appearance.overlays) {
      const overlay = manifest.overlays[o];
      if (!overlay) fail(`appearance ${proto}: unknown overlay ${o}`);
      else checkOverlayAnchors(`appearance ${proto}`, category, o, overlay);
    }
  }
}

/**
 * An anchored overlay is drawn only on frames that have its anchor: its appearance's category needs it on every
 * frame but the remains (a corpse is drawn without overlays).
 */
function checkOverlayAnchors(what, category, name, overlay) {
  for (const anchor of overlayAnchors(overlay)) {
    for (const [state, { frames, anchors }] of Object.entries(category.states)) {
      if (REMAINS_RULES[state]) continue;
      frames.forEach((id, i) => {
        if (!anchors?.[i]?.[anchor]) fail(`${what}: overlay ${name} hangs on ${anchor}, which frame ${id} lacks`);
      });
    }
  }
}

/** Item prototypes of the game, by prototype: the item classes of `libs/codex`, from their dump. */
const ITEMS = Object.fromEntries(loadItems().map((item) => [item.prototype, item]));

/** The paint slots of an equipment overlay: its own colours, and the wearer's outline. */
const EQUIPMENT_SLOTS = new Set(['body', 'accent', 'detail']);

/**
 * How each item looks worn (`appearances.json` `equipment`, docs/creatures.md, "Appearance"): a known item with
 * slots, a known overlay painting only with body, accent, detail (each a colour of the look) and the wearer's
 * outline, and `recolour` over the wearer's. The overlay's anchor is on every frame (but the remains) of every
 * category that can wear it: one whose body slots (`categories.json`) hold all the item's.
 */
function checkEquipment() {
  const looks = readJson(join(repo, GAME_APPEARANCES)).equipment;
  const bodies = readJson(join(repo, BODY_CATEGORIES)).categories;
  const bodiesSymbols = symbolBodies(sheets);
  for (const [item, look] of Object.entries(looks)) {
    if (!ITEMS[item]) {
      fail(`equipment ${item}: no item class has it (${ITEM_DUMP})`);
      continue;
    }
    const slots = ITEMS[item].slots ?? [];
    if (!slots.length) fail(`equipment ${item}: the item has no slots, so is never worn`);
    for (const [slot, colour] of [...Object.entries(look.colours ?? {}), ...Object.entries(look.recolour ?? {})]) {
      if (!/^#[0-9a-f]{6}$/.test(colour)) fail(`equipment ${item}: ${slot} is not #rrggbb: ${colour}`);
    }
    const own = Object.keys(look.colours ?? {});
    const notOwn = own.filter((slot) => !EQUIPMENT_SLOTS.has(slot));
    if (notOwn.length) fail(`equipment ${item}: colours ${notOwn.join(', ')}; an overlay's own are body, accent, detail`);
    const overlay = manifest.overlays[look.overlay];
    if (!overlay) {
      fail(`equipment ${item}: unknown overlay ${look.overlay}`);
      continue;
    }
    const symbol = typeof overlay === 'string' ? overlay : overlay.symbol;
    for (const slot of slotsIn(bodiesSymbols[symbol] ?? '')) {
      if (slot === 'outline') continue;
      if (!EQUIPMENT_SLOTS.has(slot)) fail(`${symbol}: paints with ${slot}; an equipment overlay paints with body, accent, detail, outline`);
      else if (!own.includes(slot)) fail(`equipment ${item}: overlay ${look.overlay} paints ${slot}, which its colours don't give`);
    }
    if (typeof overlay === 'string') continue;
    if (!overlay.mark) fail(`equipment ${item}: overlay ${look.overlay} has no mark, where its quality mark goes`);
    for (const [name, { slots: has }] of Object.entries(bodies)) {
      if (slots.every((slot) => has.includes(slot)) && manifest.categories[name]) {
        checkOverlayAnchors(`equipment ${item} on ${name}`, manifest.categories[name], look.overlay, overlay);
      }
    }
  }
}

/** Every item of the game has a look, with a picture of it lying alone that paints only with the look's colours. */
function checkItems() {
  const { equipment, otherItems } = readJson(join(repo, GAME_APPEARANCES));
  const bodies = symbolBodies(sheets);
  for (const name of Object.keys(otherItems)) {
    if (!ITEMS[name]) fail(`otherItems ${name}: no item class has it (${ITEM_DUMP})`);
    if (equipment[name]) fail(`otherItems ${name}: it is in equipment, so it is drawn on its wearer`);
  }
  for (const name of Object.keys(ITEMS)) {
    const look = equipment[name] ?? otherItems[name];
    const picture = manifest.items[look?.overlay];
    if (!look) fail(`item ${name}: no look in ${GAME_APPEARANCES}`);
    else if (!picture) fail(`item ${name}: no picture ${look.overlay} (scripts/draw/items.mjs)`);
    else {
      const missing = [...slotsIn(bodies[picture.symbol] ?? '')].filter((slot) => slot !== 'outline' && !look.colours[slot]);
      if (missing.length) fail(`item ${name}: its picture paints ${missing.join(', ')}, which its colours don't give`);
    }
  }
}

/**
 * Every prototype of the game, as {dir, file, json}: the JSON prototypes, and the mob classes of
 * `libs/codex` from their dump (one prototype JSON per line, written by its `MobsTest`).
 */
const prototypeFiles = [
  ...PROTOTYPE_DIRS.flatMap((dir) => readdirSync(join(repo, dir))
    .filter((f) => f.endsWith('.json'))
    .map((file) => ({ dir, file, json: JSON.parse(readFileSync(join(repo, dir, file), 'utf8')) }))),
  ...loadMobs().map((json) => ({ dir: MOB_DUMP, file: json.prototype, json })),
];

function prototypesOnDisk() {
  const names = new Set();
  for (const { dir, file, json } of prototypeFiles) {
    const proto = json.prototype;
    // A fixed entity with no radius is a polygon (a wall), drawn with its material's pattern, not a
    // sprite (docs/areas.md, "Walls"; #297); its material comes from the level, not the prototype.
    // A placeholder has no radius either, and is excepted by NO_SPRITE; the remains (corpse, rotten-corpse,
    // bones) take the dead creature's radius and are drawn from its appearance (`remains`).
    if (json.radius === undefined && json.entityKind === 'fixed' && proto !== 'placeholder') continue;
    if (json.material !== undefined && !manifest.materials[json.material]) {
      fail(`${dir}/${file}: material "${json.material}" has no pattern in sprites.json`);
    }
    if (proto) names.add(proto);
    else fail(`${dir}/${file}: no "prototype" key`);
  }
  return names;
}

function checkCoverage() {
  for (const proto of prototypesOnDisk()) {
    if (!NO_SPRITE.has(proto) && !appearances[proto]) {
      fail(`prototype "${proto}" has no appearance in the game (a mob class's colours, or appearances.json)`);
    }
  }
}

/**
 * Body categories (docs/items.md, "Equipment"): each of the game's categories is a sprite category, a
 * prototype's `category` is the one it is drawn as, and a creature drawn as one of them names it.
 */
function checkBodyCategories() {
  const bodies = readJson(join(repo, BODY_CATEGORIES)).categories;
  for (const name of Object.keys(bodies)) {
    if (!manifest.categories[name]) fail(`${BODY_CATEGORIES}: ${name} is not a sprite category`);
  }
  for (const { dir, file, json } of prototypeFiles) {
    const drawn = appearances[json.prototype]?.category;
    if (json.category !== undefined && json.category !== drawn) {
      fail(`${dir}/${file}: category "${json.category}", but it is drawn as "${drawn}"`);
    }
    if (json.category === undefined && CREATURE_KINDS.has(json.entityKind) && bodies[drawn]) {
      fail(`${dir}/${file}: drawn as "${drawn}", so its "category" must say so`);
    }
  }
}

/**
 * Remains: each `remains` entry is a prototype of the game, and a creature with a `body` (it leaves a corpse)
 * is drawn from a category with `dead` poses, and with `bones` poses when it has bones.
 */
function checkRemains() {
  const known = new Set(prototypeFiles.map(({ json }) => json.prototype));
  for (const proto of Object.keys(manifest.remains)) {
    if (!known.has(proto)) fail(`remains ${proto}: no such prototype`);
  }
  for (const { dir, file, json } of prototypeFiles) {
    const appearance = appearances[json.prototype];
    const category = appearance && manifest.categories[appearance.category];
    if (!json.body || !category) continue;
    if (!category.states.dead) fail(`${dir}/${file}: it leaves a corpse, but category ${appearance.category} has no dead poses`);
    if (json.body.bones && !category.states.bones) fail(`${dir}/${file}: it has bones, but category ${appearance.category} has no bones poses`);
  }
}

/**
 * Stains: the category is a decal; every blood colour of the game has a colour; every stage is a prototype; and
 * every fixed prototype others stand on with no radius of its own (a mark, not a thing) is a stage or a remains.
 */
function checkStains() {
  const { category, bloodColors, stages } = manifest.stains;
  if (manifest.categories[category]?.kind !== 'decal') fail(`stains: category ${category} is not a decal category`);
  const colours = [...readFileSync(join(repo, BLOOD_COLORS), 'utf8').matchAll(/@JsonProperty\("([a-z-]+)"\)/g)].map((m) => m[1]);
  if (!colours.length) fail(`${BLOOD_COLORS}: no blood colours found`);
  for (const c of colours) if (!bloodColors[c]) fail(`stains: blood colour ${c} has no colour in bloodColors`);
  for (const c of Object.keys(bloodColors)) if (!colours.includes(c)) fail(`stains: bloodColors ${c} is not a blood colour of the game`);
  const known = new Set(prototypeFiles.map(({ json }) => json.prototype));
  for (const stage of Object.keys(stages)) if (!known.has(stage)) fail(`stains: stage ${stage}: no such prototype`);
  for (const { dir, file, json } of prototypeFiles) {
    const mark = json.entityKind === 'fixed' && json.overlap === true && json.radius === undefined;
    if (mark && !stages[json.prototype] && !manifest.remains[json.prototype]) {
      fail(`${dir}/${file}: a mark with no radius, but neither a stains stage nor a remains`);
    }
  }
}

/** `floors` has a pattern for exactly the floors of the game (`Floor.java`). */
function checkFloors() {
  const names = [...readFileSync(join(repo, FLOORS), 'utf8').matchAll(/@JsonProperty\("([a-z-]+)"\)/g)].map((m) => m[1]);
  if (!names.length) fail(`${FLOORS}: no floors found`);
  for (const name of names) if (!manifest.patterns[manifest.floors[name]]) fail(`floors: ${name} has no pattern`);
  for (const name of Object.keys(manifest.floors)) if (!names.includes(name)) fail(`floors: ${name} is not a floor of the game`);
}

/** `qualities` marks exactly the qualities of the game (`Quality.java`), and every overlay's `mark` is inside the box. */
function checkQualities() {
  const words = [...readFileSync(join(repo, QUALITY_WORDS), 'utf8').matchAll(/@JsonProperty\("([a-z]+)"\)/g)].map((m) => m[1]);
  if (!words.length) fail(`${QUALITY_WORDS}: no qualities found`);
  for (const word of words) if (!manifest.qualities[word]) fail(`qualities: ${word} has no mark`);
  for (const word of Object.keys(manifest.qualities)) if (!words.includes(word)) fail(`qualities: ${word} is not a quality of the game`);
  for (const [name, overlay] of Object.entries(manifest.overlays)) {
    const [x, y] = overlay.mark ?? [0, 0];
    if (Math.abs(x) > 16 || Math.abs(y) > 16) fail(`overlay ${name}: mark (${x}, ${y}) is outside the box`);
  }
}

/**
 * Every pattern a material names exists, and every material has a fallback in `materials` that is
 * one of its own patterns: a game with no `materialPatterns` draws it so.
 */
function checkMaterials() {
  const catalogue = JSON.parse(readFileSync(join(repo, MATERIALS), 'utf8')).materials;
  for (const material of catalogue) {
    for (const p of material.patterns) {
      if (!manifest.patterns[p]) fail(`${MATERIALS}: ${material.name} names pattern "${p}", which sprites.json lacks`);
    }
    const fallback = manifest.materials[material.name];
    if (!fallback) fail(`material ${material.name} has no fallback pattern in sprites.json materials`);
    else if (!material.patterns.includes(fallback)) {
      fail(`material ${material.name}: fallback ${fallback} is not one of its patterns ${material.patterns.join(', ')}`);
    }
  }
  const known = new Set(catalogue.map((m) => m.name));
  for (const name of Object.keys(manifest.materials)) {
    if (!known.has(name)) fail(`sprites.json materials: ${name} is not in ${MATERIALS}`);
  }
}

checkSchema();
checkSymbolsMatchManifest(parseAll());
checkAppearances();
checkEquipment();
checkItems();
checkCoverage();
checkBodyCategories();
checkMaterials();
checkSlots();
checkRemains();
checkStains();
checkFloors();
checkQualities();

if (problems.length) {
  console.error(problems.map((p) => `FAIL ${p}`).join('\n'));
  console.error(`${problems.length} problem(s)`);
  process.exit(1);
}
const frames = Object.values(manifest.categories).flatMap((c) => Object.values(c.states)).reduce((n, s) => n + s.frames.length, 0);
console.log(`sprites ok: ${Object.keys(manifest.categories).length} categories, ${frames} frames, ${Object.keys(manifest.overlays).length} overlays, ${Object.keys(appearances).length} appearances, ${Object.keys(manifest.patterns).length} patterns`);
