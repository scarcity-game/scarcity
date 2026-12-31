// The sheet of a creature (`docs/actions.md` "Sheet"): what its numbers are and do, worked out by the server's own rules.
import type { Request } from '../resources/worldApi.ts';
import type { ProcOdds } from './odds.ts';

export type Operation = 'base' | 'add' | 'subtract' | 'multiply' | 'divide' | 'power' | 'soft';

/** One step of a breakdown: it goes on from the result of the one before. */
export interface Step {
  label: string;
  /** The skill or the item, for a label that stands for many. */
  name?: string;
  operation: Operation;
  value: number;
  /** The result so far. */
  result: number;
  /** What `value` is made of; absent when it is a given. */
  steps?: Step[];
}

/** What one thing adds to a number, in the number's own unit; below 0 when it lessens it. */
export interface Source {
  label: string;
  name?: string;
  /** For one that multiplies or divides: 0.42 is +42%. */
  share?: number;
  adds: number;
  /** Where the share, or what it adds, comes from; absent when it is a given. */
  steps?: Step[];
}

/** A number and what it is made of: as steps, each from the result of the last, and as a sum. */
export interface Breakdown {
  value: number;
  steps: Step[];
  sources: Source[];
}

export interface DamageShares {
  slashing: number;
  piercing: number;
  bludgeoning: number;
}

export interface Health {
  hp: number;
  maxHp: Breakdown;
  /** Its regeneration, whole or not. */
  hpPerSecond: Breakdown;
  /** Null when it is whole. */
  secondsUntilWhole: number | null;
}

export interface Level {
  level: number;
  /** Absent, as `left` is, at the highest level: there is no next. */
  toNext?: Breakdown;
  left?: Breakdown;
}

export interface StatEffect {
  effect: string;
  operation: Operation;
  breakdown: Breakdown;
}

export interface Stat {
  stat: string;
  kind: 'attribute' | 'skill' | 'load';
  /** An attribute's or a skill's level; kilograms for a load. */
  value: number;
  effects: StatEffect[];
}

/** What a number of an action is measured in. */
export type Unit = 'none' | 's' | 'm' | 'm/s' | 'hp';

/** A blow, before the target's evasion and armour. */
export interface Blow {
  /** Absent for a natural weapon. */
  weapon?: string;
  skill: string;
  damageTypes: DamageShares;
  accuracy: Breakdown;
  /** The chance of a crushing hit against an evasion of 1. */
  crushing: number;
  /** Empty for a creature or a weapon without any. */
  procs: ProcOdds[];
  /** The damage draw of a hit that isn't crushing and sets off no proc, before armour, truncated to [min, max). */
  damageDraw: {
    dist: string;
    /** The likeliest damage, and the sd below and above it. */
    mode: number;
    left: number;
    right: number;
    mean: Breakdown;
    min: number;
    max: number;
  };
}

/** What an action is and does for one creature, as the action describes itself. */
export interface Description {
  facts: { fact: string; unit: Unit; breakdown: Breakdown }[];
  needs: string[];
  effects: string[];
  /** Absent for one that strikes none. */
  blow?: Blow;
}

export interface ActionSheet {
  action: string;
  description: Description;
}

export interface Mitigation {
  damageType: string;
  armour: Breakdown;
  /** The hp of the blow it is worked through for. */
  blow: number;
  stopped: Breakdown;
}

export interface Defence {
  evasion: Breakdown;
  /** Absent when it holds none. */
  shield?: Breakdown;
  pieces: { name: string; protection: DamageShares; coverage: number }[];
  mitigation: Mitigation[];
}

export interface Senses {
  hearing: Breakdown;
  /** Absent for one that doesn't say how far it sees. */
  vision?: Breakdown;
}

/** A skill at a level, and what it multiplies then. */
export interface SkillLevel {
  level: number;
  factor: number;
}

/** A discovered skill as it is, and as one point more would make it. */
export interface Skill {
  skill: string;
  now: SkillLevel;
  trained: SkillLevel;
}

export interface CreatureSheet {
  /** The game time all of it is as of. */
  time: number;
  health?: Health;
  level?: Level;
  stats: Stat[];
  /** In the order it found them. */
  skills: Skill[];
  actions: ActionSheet[];
  defence: Defence;
  senses: Senses;
}

export function getSheet(
  request: Request,
  entity: string,
  signal?: AbortSignal,
): Promise<CreatureSheet> {
  return request<CreatureSheet>(`/api/world/sheet?entity=${encodeURIComponent(entity)}`, {
    signal,
  });
}

/** What is previewed: putting a carried item on, or taking it off. */
export interface GearChange {
  type: 'equip' | 'unequip';
  item: string;
}

/** The sheet as it would be right after a change, and the ids of the items that would come off. */
export interface SheetPreview extends CreatureSheet {
  unequipped: string[];
}

export function getSheetPreview(
  request: Request,
  entity: string,
  { type, item }: GearChange,
  signal?: AbortSignal,
): Promise<SheetPreview> {
  const query = `entity=${encodeURIComponent(entity)}&${type}=${encodeURIComponent(item)}`;
  return request<SheetPreview>(`/api/world/sheet?${query}`, { signal });
}
