import { useEffect, useState } from 'react';
import { getAggregates, type Aggregates, type GameEvent, type Totals } from '../api/aggregates.ts';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import { exactQuantity, formatQuantity } from '../format/units.ts';
import { WallTime } from '../format/WallTime.tsx';
import { eventText, totalFacts } from './aggregateWords.ts';

function useAggregates(gameId: string, version: number) {
  const { authRequest } = useAuth();
  const [aggregates, setAggregates] = useState<Aggregates | null>(null);
  const [error, setError] = useState<string | null>(null);
  // Read again with each version of the game: a new status is an event.
  useEffect(() => {
    const controller = new AbortController();
    getAggregates(authRequest, gameId, controller.signal).then(setAggregates, (err: unknown) => {
      if (!isAbortError(err)) setError(errorMessage(err));
    });
    return () => controller.abort();
  }, [authRequest, gameId, version]);
  return { aggregates, error };
}

function Event({ event }: { event: GameEvent }) {
  return (
    <li>
      {eventText(event)}{' '}
      <span className="game-event-when">
        at{' '}
        <span title={exactQuantity(event.time, 'time')}>{formatQuantity(event.time, 'time')}</span>{' '}
        game time, <WallTime at={event.wallTime} />
      </span>
    </li>
  );
}

function TotalList({ totals }: { totals: Totals }) {
  return (
    <dl>
      {totalFacts(totals).map(({ label, value, exact }) => (
        <div key={label}>
          <dt>{label}</dt>
          <dd title={exact}>{value}</dd>
        </div>
      ))}
    </dl>
  );
}

function EventList({ events }: { events: GameEvent[] }) {
  return (
    <ol className="game-events" aria-label="Notable events">
      {events.map((event) => (
        <Event key={`${event.wallTime} ${event.kind}`} event={event} />
      ))}
    </ol>
  );
}

/** A game's totals and notable events, also once its areas are deleted; nothing of one from before they were counted. */
export function GameRecordPanel({ gameId, version }: { gameId: string; version: number }) {
  const { aggregates, error } = useAggregates(gameId, version);
  if (error) return <p className="form-error">Its totals didn’t load: {error}</p>;
  if (aggregates === null) return null;
  const { totals, events } = aggregates;
  const counted = Object.keys(totals).length > 0;
  if (!counted && events.length === 0) return null;
  return (
    <section className="game-result" aria-label="Totals">
      <h2>{counted ? 'Totals' : 'What happened'}</h2>
      {counted && <TotalList totals={totals} />}
      {events.length > 0 && <EventList events={events} />}
    </section>
  );
}
