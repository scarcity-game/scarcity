import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { errorMessage, isAbortError } from '../api/client.ts';
import { listScores, type Score } from '../api/scores.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import {
  exactNumber,
  exactQuantity,
  formatLevel,
  formatNumber,
  formatQuantity,
} from '../format/units.ts';
import { WallTime } from '../format/WallTime.tsx';
import { gamePath } from '../resources/routeIds.ts';
import type { Page } from '../resources/worldApi.ts';
import { killerText, madeText } from './gameFacts.ts';

// The high scores (`docs/games.md`, "High scores"): how everyone's descents went, in the server's order. Every value
// that decides the order is a column. A page has its own URL (`?page=2`), so the way back from a game leads to it.

const COLUMNS = [
  'Rank',
  'Character',
  'Player',
  'Race and class',
  'Floor',
  'Level',
  'Kills',
  'Ended by',
  'Time',
  'Ended',
];

function Player({ owner, mine }: { owner: Score['owner']; mine: boolean }) {
  return (
    <td>
      {owner?.username ?? '—'}
      {mine && ' (you)'}
    </td>
  );
}

function ScoreRow({ score, rank, mine }: { score: Score; rank: number; mine: boolean }) {
  const { result } = score;
  return (
    <tr className={mine ? 'own-score' : undefined}>
      <td className="number">{rank}</td>
      <td>
        <Link to={gamePath(score.game)}>{result.character}</Link>
      </td>
      <Player owner={score.owner} mine={mine} />
      <td>{madeText(result)}</td>
      <td className="number">{formatNumber(result.depth)}</td>
      <td className="level" title={exactNumber(result.level)}>
        {formatLevel(result.level)}
      </td>
      <td className="number" title={exactNumber(result.kills)}>
        {formatNumber(result.kills)}
      </td>
      <td>{score.won ? <strong>winning</strong> : killerText(result)}</td>
      <td className="number" title={exactQuantity(result.time, 'time')}>
        {formatQuantity(result.time, 'time')}
      </td>
      <td>
        <WallTime at={score.endedAt} />
      </td>
    </tr>
  );
}

function ScoreTable({ scores }: { scores: Page<Score> }) {
  const { user } = useAuth();
  const first = scores.page * scores.size + 1;
  return (
    <table className="scores">
      <thead>
        <tr>
          {COLUMNS.map((column) => (
            <th key={column} scope="col">
              {column}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {scores.items.map((score, i) => (
          <ScoreRow
            key={score.game}
            score={score}
            rank={first + i}
            mine={user !== null && score.owner?.sub === user.id}
          />
        ))}
      </tbody>
    </table>
  );
}

/** The ways to the pages before and after this one; nothing when there is only one. */
function PageLinks({ scores }: { scores: Page<Score> }) {
  const { page, size, total } = scores;
  const pages = Math.ceil(total / size);
  if (pages <= 1 && page === 0) return null;
  return (
    <nav className="page-links" aria-label="Pages">
      {page > 0 && <Link to={`?page=${Math.min(page, pages)}`}>Previous</Link>}
      <span>
        Page {page + 1} of {pages}
      </span>
      {page + 1 < pages && <Link to={`?page=${page + 2}`}>Next</Link>}
    </nav>
  );
}

function Scores({ scores }: { scores: Page<Score> }) {
  if (scores.total === 0) return <p>No descent has ended yet.</p>;
  return (
    <>
      {scores.items.length > 0 ? <ScoreTable scores={scores} /> : <p>No scores on this page.</p>}
      <PageLinks scores={scores} />
    </>
  );
}

/** The page the URL names, from 0; the first when it names none. */
function usePageNumber(): number {
  const shown = Number(useSearchParams()[0].get('page'));
  return Number.isSafeInteger(shown) && shown > 0 ? shown - 1 : 0;
}

/** The page of scores last read, which stays while the next is on its way. */
function useScores(page: number) {
  const { authRequest } = useAuth();
  const [scores, setScores] = useState<Page<Score> | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    const controller = new AbortController();
    listScores(authRequest, page, controller.signal).then(
      (read) => {
        setScores(read);
        setError(null);
      },
      (err: unknown) => {
        if (!isAbortError(err)) setError(errorMessage(err));
      },
    );
    return () => controller.abort();
  }, [authRequest, page]);
  return { scores, error };
}

export function ScoresView() {
  const { scores, error } = useScores(usePageNumber());
  return (
    <>
      <h1>High scores</h1>
      <p>
        Everyone&apos;s descents that ended: a win first, then the deepest floor, the higher level,
        the more kills and the shorter time.
      </p>
      {error && <p className="form-error">{error}</p>}
      {!error && scores === null && <p>Loading scores…</p>}
      {!error && scores && <Scores scores={scores} />}
    </>
  );
}
