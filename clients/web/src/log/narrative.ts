// The log as the player lives it: `narrate` walks the entries, keeping where everything is, and tells what the user's
// own entity does, suffers and sees.
import { levelText } from '../resources/creatureLevel.ts';
import { userEntityIds } from '../game/turn.ts';
import { isRemembered, type Resource } from '../resources/cache.ts';
import { field } from '../resources/fields.ts';
import { say, tell, type Cast, type Part } from './narrativeText.ts';
import type { LogChange, LogEntry } from './types.ts';

/** One line of the narrative, and the entry it tells of. */
export interface Line {
  id: string;
  entry: LogEntry;
  parts: Part[];
}

export interface Scene {
  /** The area's resources, for what the loaded entries never mention. */
  resources: ReadonlyMap<string, Resource>;
  /** The signed-in user (`sub`). */
  userId: string | undefined;
}

type World = Map<string, Resource>;

const CREATURES: readonly unknown[] = ['mob', 'npc', 'player'];

/** Something alive: a thrown pebble is a `mob` too, but has no hp. */
function isCreature(entity: Resource | undefined): entity is Resource {
  return entity?.damageable === true && CREATURES.includes(entity.entityKind);
}

function resourceOf(change: LogChange): Resource {
  return { ...change.state, id: change.id, resourceKind: change.type, version: 0, children: [] };
}

function apply(world: World, change: LogChange): void {
  if (change.op === 'destroyed') world.delete(change.id);
  else if (change.state) world.set(change.id, resourceOf(change));
}

function withArticle(entity: Resource, article: string): Part[] {
  const name = String(entity.name ?? entity.prototype ?? 'something');
  const named = { entity: entity.id, name };
  return entity.entityKind === 'player' ? [named] : [`${article} `, named];
}

/** "a" or "an", as the name wants. */
export function indefinite(entity: Resource): string {
  return /^[aeiou]/i.test(String(entity.name ?? entity.prototype)) ? 'an' : 'a';
}

class Narrator {
  private readonly scene: Scene;
  private readonly entries: readonly LogEntry[];
  private readonly bySeq: ReadonlyMap<number, LogEntry>;
  /** The direction of each attack the user's entity felt, by the seq of the entry that made it. */
  private readonly felt: ReadonlyMap<number, string>;
  private readonly you: ReadonlySet<string>;
  /** Everything as it is after the entry being told; `before` it, for what the entry removes. */
  private readonly world: World;
  private before: World = new Map();
  /** The log is the whole one of a game that is over, not only what the character perceived. */
  private readonly whole: boolean;
  /** Creatures already told of. */
  private readonly met = new Set<string>();
  /** The first look round has been had. */
  private looked = false;

  constructor(entries: readonly LogEntry[], scene: Scene) {
    this.scene = scene;
    this.entries = entries;
    this.whole = entries.some((entry) => entry.perceived === false);
    this.bySeq = new Map(entries.map((entry) => [entry.seq, entry]));
    const changes = entries.flatMap((entry) => entry.changes ?? []);
    const changed = new Set(changes.map((change) => change.id));
    this.world = new Map([...scene.resources].filter(([id]) => !changed.has(id)));
    const known = [...scene.resources.values(), ...changes.map((change) => resourceOf(change))];
    this.you = userEntityIds(known, scene.userId);
    this.felt = new Map(entries.flatMap((entry) => this.feltBy(entry)));
  }

  /** `feel` follows the attack it is of, so it is read ahead. */
  private feltBy(entry: LogEntry): [number, string][] {
    const params = entry.loggedEffect?.params;
    const direction = field<unknown>(params, 'direction');
    if (entry.loggedEffect?.type !== 'feel' || entry.cause === null) return [];
    if (!this.you.has(String(field<unknown>(params, 'target')))) return [];
    return typeof direction === 'string' ? [[entry.cause, direction]] : [];
  }

  lines(): Line[] {
    return this.entries.flatMap((entry) => this.linesOf(entry));
  }

  private linesOf(entry: LogEntry): Line[] {
    const changes = entry.changes ?? [];
    this.before = new Map(
      changes.flatMap(({ id }) => {
        const was = this.world.get(id);
        return was ? [[id, was] as const] : [];
      }),
    );
    for (const change of changes) apply(this.world, change);
    if (entry.perceived === false) return [];
    const told = tell(entry, this.cast());
    const sentences = [...(told ? [told] : []), ...this.sightings(entry)];
    return sentences.map((parts, i) => ({ id: `${entry.seq}.${i}`, entry, parts }));
  }

  private cast(): Cast {
    const isYou = (id: unknown) => typeof id === 'string' && this.you.has(id);
    return {
      isYou,
      watching: this.you.size === 0,
      isSeen: (id) => this.isSeen(this.find(id)),
      the: (id) => (isYou(id) ? ['you'] : this.name(id, () => 'the')),
      a: (id) => (isYou(id) ? ['you'] : this.name(id, indefinite)),
      causeOf: ({ cause }) => (cause === null ? undefined : this.bySeq.get(cause)),
      cameFrom: ({ seq }) => this.felt.get(seq),
    };
  }

  private find(id: unknown): Resource | undefined {
    if (typeof id !== 'string') return undefined;
    return this.world.get(id) ?? this.before.get(id) ?? this.scene.resources.get(id);
  }

  private name(id: unknown, article: (entity: Resource) => string): Part[] {
    const found = this.find(id);
    if (!found || (isCreature(found) && !this.isSeen(found))) return ['something'];
    return withArticle(found, article(found));
  }

  /** The server marks what is out of the character's sight. */
  private isSeen(entity: Resource | undefined): boolean {
    return entity !== undefined && !isRemembered(entity);
  }

  /** "you see a jackal", the first time each creature comes into view. */
  private sightings(entry: LogEntry): Part[][] {
    const ids = (entry.changes ?? []).map((change) => change.id);
    const self = [...this.you].map((id) => this.world.get(id)).find((each) => each !== undefined);
    if (!self || ids.length === 0) return [];
    const seen = this.shownBy(ids, self).filter((each) => this.isNewInView(each));
    for (const { id } of seen) this.met.add(id);
    return this.isMidway(entry, self.id) ? [] : this.greet(entry, seen);
  }

  /**
   * Whom an entry with changes of `ids` may bring into view: a move of the user's own shows new places, anyone else's
   * only shows them. The whole log marks nobody as out of sight, so there it is only who takes part.
   */
  private shownBy(ids: string[], self: Resource): Resource[] {
    const all = !this.whole && (ids.includes(self.id) || !this.looked);
    return all ? [...this.world.values()] : this.changed(ids);
  }

  private changed(ids: string[]): Resource[] {
    return ids.flatMap((id) => this.world.get(id) ?? []);
  }

  private isNewInView(entity: Resource): boolean {
    if (this.you.has(entity.id) || this.met.has(entity.id) || !isCreature(entity)) return false;
    return this.isSeen(entity);
  }

  /**
   * Whether this is the first look round of a log that starts in the middle: the oldest entries are not loaded, so
   * who is in view then was met before.
   */
  private isMidway(entry: LogEntry, selfId: string): boolean {
    if (this.looked) return false;
    this.looked = true;
    const change = entry.changes.find((each) => each.id === selfId);
    return change?.op !== 'snapshot' && change?.op !== 'created';
  }

  /** Someone who arrives by the stairs has just been told of. */
  private greet(entry: LogEntry, seen: Resource[]): Part[][] {
    const arrived =
      entry.loggedEffect?.type === 'appear' && !entry.changes.some((each) => this.you.has(each.id));
    if (arrived) return [];
    return seen.map(
      (entity) => say`you see ${withArticle(entity, indefinite(entity))}${levelNote(entity)}`,
    );
  }
}

/** " (level 2)", of a mob: a player's own level is no news. */
function levelNote(entity: Resource): string {
  const level = entity.entityKind === 'mob' ? levelText(entity) : '';
  return level && ` (${level})`;
}

/** The lines of `entries` (in seq order): what happens to the user's entity and in its sight; everything for a spectator. */
export function narrate(entries: readonly LogEntry[], scene: Scene): Line[] {
  return new Narrator(entries, scene).lines();
}
