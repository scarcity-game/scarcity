// A game's totals and notable events in words (`docs/games.md`, "Totals and notable events").
import type { GameEvent, Totals } from '../api/aggregates.ts';
import { exactNumber, exactQuantity, formatNumber, formatQuantity } from '../format/units.ts';
import { statusText } from './gameFacts.ts';

export interface Fact {
  label: string;
  value: string;
  exact: string;
}

function count(label: string, value: number): Fact {
  return { label, value: formatNumber(value), exact: exactNumber(value) };
}

/** The totals; one the server doesn't say is 0. */
export function totalFacts(totals: Totals): Fact[] {
  const { mobsKilled = 0, damageDealt = 0, damageTaken = 0, metresTravelled = 0 } = totals;
  return [
    count('Kills', mobsKilled),
    count('Damage dealt', damageDealt),
    count('Damage taken', damageTaken),
    {
      label: 'Travelled',
      value: formatQuantity(metresTravelled, 'length'),
      exact: exactQuantity(metresTravelled, 'length'),
    },
    count('Areas made', totals.areasGenerated ?? 0),
  ];
}

function counted(value: number, one: string, many: string): string {
  return `${formatNumber(value)} ${value === 1 ? one : many}`;
}

/** The totals on one line: "5 kills, 3 areas, 312.4 m travelled". */
export function totalsText(totals: Totals): string {
  const { mobsKilled = 0, areasGenerated = 0, metresTravelled = 0 } = totals;
  return [
    counted(mobsKilled, 'kill', 'kills'),
    counted(areasGenerated, 'area', 'areas'),
    `${formatQuantity(metresTravelled, 'length')} travelled`,
  ].join(', ');
}

/** What happened: "Reached Dungeon 2", "Closed: abandoned by its owner"; of a kind it doesn't know, its name. */
export function eventText({ kind, body }: GameEvent): string {
  if (kind === 'depth') return `Reached ${body.area}`;
  if (kind === 'bottom') return `Reached the bottom: ${body.area}`;
  if (kind === 'status') return statusText(body);
  return kind;
}
