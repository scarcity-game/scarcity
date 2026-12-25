import { exactQuantity, formatNumber, formatQuantity } from '../format/units.ts';
import type { GameResult } from './gameFacts.ts';

/** "alice, human fighter, adventurer". */
function whoText({ character, race, characterClass, background }: GameResult): string {
  const made = [race, characterClass].filter(Boolean).join(' ');
  return [character, made, background].filter(Boolean).join(', ');
}

/** Each a label, its value and, for a rounded one, the exact value. */
function resultFacts(result: GameResult): [string, string, string?][] {
  return [
    ['Character', whoText(result)],
    ['Killed by', result.killedBy?.name ?? 'unknown'],
    ['Deepest floor', formatNumber(result.depth + 1)],
    ['Level', formatNumber(result.level)],
    ['Kills', formatNumber(result.kills)],
    ['Survived', formatQuantity(result.time, 'time'), exactQuantity(result.time, 'time')],
  ];
}

/** How a game that a death ended went. */
export function GameResultPanel({ result }: { result: GameResult }) {
  return (
    <section className="game-result" aria-label="Result">
      <h2>{result.character} died</h2>
      <dl>
        {resultFacts(result).map(([label, value, exact]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd title={exact}>{value}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}
