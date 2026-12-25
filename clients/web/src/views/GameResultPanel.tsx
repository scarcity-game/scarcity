import { Link } from 'react-router';
import {
  exactNumber,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatQuantity,
} from '../format/units.ts';
import { WallTime } from '../format/WallTime.tsx';
import { killerText, madeText, type GameResult } from './gameFacts.ts';

/** "alice, human fighter, adventurer". */
function whoText(result: GameResult): string {
  return [result.character, madeText(result), result.background].filter(Boolean).join(', ');
}

/** Each a label, its value and, for a rounded one, the exact value. */
function resultFacts(result: GameResult): [label: string, value: string, title?: string][] {
  return [
    ['Character', whoText(result)],
    ['Killed by', killerText(result)],
    ['Deepest floor', formatNumber(result.depth + 1)],
    ['Level', formatLevel(result.level), exactNumber(result.level)],
    ['Kills', formatNumber(result.kills)],
    ['Survived', formatQuantity(result.time, 'time'), exactQuantity(result.time, 'time')],
  ];
}

function Died({ at }: { at: string }) {
  return (
    <div>
      <dt>Died</dt>
      <dd>
        <WallTime at={at} />
      </dd>
    </div>
  );
}

/** How a game that a death ended went, and when that was if `diedAt` says. */
export function GameResultPanel({
  result,
  diedAt,
}: {
  result: GameResult;
  diedAt?: string | null;
}) {
  return (
    <section className="game-result" aria-label="Result">
      <h2>{result.character} died</h2>
      <dl>
        {resultFacts(result).map(([label, value, title]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd title={title}>{value}</dd>
          </div>
        ))}
        {diedAt && <Died at={diedAt} />}
      </dl>
      <p>
        <Link to="/scores">High scores</Link>
      </p>
    </section>
  );
}
