// How far a creature sees and attacks, as circles round its centre. The distances are the server's (the sheet), and
// what they are measured between is the rules' (`Sight`, and `Reach` for a blow, in `libs/`).
import type { CreatureSheet, Description } from '../api/sheet.ts';

export type RangeKind = 'sight' | 'attack' | 'throw';

/** One circle round a creature's centre. */
export interface Range {
  kind: RangeKind;
  /** Metres from the centre of the creature. */
  radius: number;
}

function reachOf({ facts }: Description): number | undefined {
  return facts.find(({ fact }) => fact === 'reach')?.breakdown.value;
}

function isThrown({ needs }: Description): boolean {
  return needs.includes('throwable-item');
}

/** The longest reach among the blows that are thrown, or among those that aren't. */
function longestReach({ actions }: CreatureSheet, thrown: boolean): number | undefined {
  const reaches = actions.flatMap(({ description }) => {
    const reach = description.blow && reachOf(description);
    return reach !== undefined && isThrown(description) === thrown ? [reach] : [];
  });
  return reaches.length > 0 ? Math.max(...reaches) : undefined;
}

/**
 * The circles of a creature of `radius` metres, the widest kind first. Sight is measured from its centre to the
 * **centre** of what is seen, so its circle is the sight itself. A blow's and a throw's reach is **edge to edge**, so
 * the circle is its own radius plus the reach: a body that touches it can be hit. Walls are not taken into account.
 */
export function rangesOf(sheet: CreatureSheet, radius: number): Range[] {
  const sight = sheet.senses.vision?.value;
  const attack = longestReach(sheet, false);
  const thrown = longestReach(sheet, true);
  const ranges: Range[] = [];
  if (sight !== undefined) ranges.push({ kind: 'sight', radius: sight });
  if (attack !== undefined) ranges.push({ kind: 'attack', radius: radius + attack });
  if (thrown !== undefined) ranges.push({ kind: 'throw', radius: radius + thrown });
  return ranges;
}
