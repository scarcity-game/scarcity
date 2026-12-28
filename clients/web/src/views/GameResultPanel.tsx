import { Link } from 'react-router';
import {
  exactNumber,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatQuantity,
} from '../format/units.ts';
import { WallTime } from '../format/WallTime.tsx';
import { killerText, madeText, type EndedGame, type GameResult } from './gameFacts.ts';

/** "alice, human fighter, adventurer". */
function whoText(result: GameResult): string {
  return [result.character, madeText(result), result.background].filter(Boolean).join(', ');
}

/** Each a label, its value and, for a rounded one, the exact value. */
function resultFacts(result: EndedGame): [label: string, value: string, title?: string][] {
  return [
    ['Character', whoText(result)],
    result.won ? ['Holds', 'the quintessence of scarcity'] : ['Killed by', killerText(result)],
    ['Deepest floor', formatNumber(result.depth)],
    ['Level', formatLevel(result.level), exactNumber(result.level)],
    ['Kills', formatNumber(result.kills)],
    [
      result.won ? 'Took' : 'Survived',
      formatQuantity(result.time, 'time'),
      exactQuantity(result.time, 'time'),
    ],
  ];
}

function When({ label, at }: { label: string; at: string }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>
        <WallTime at={at} />
      </dd>
    </div>
  );
}

/** How a game that a win or a death ended went, and when that was if `at` says. */
export function GameResultPanel({ result, at }: { result: EndedGame; at?: string | null }) {
  return (
    <section className="game-result" aria-label="Result">
      <h2>
        {result.character} {result.won ? 'won' : 'died'}
      </h2>
      <dl>
        {resultFacts(result).map(([label, value, title]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd title={title}>{value}</dd>
          </div>
        ))}
        {at && <When label={result.won ? 'Won' : 'Died'} at={at} />}
      </dl>
      <p>
        <Link to="/scores">High scores</Link>
      </p>
    </section>
  );
}
