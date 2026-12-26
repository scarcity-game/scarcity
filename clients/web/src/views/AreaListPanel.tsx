import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { exactQuantity, formatQuantity } from '../format/units.ts';
import { errorMessage, isAbortError } from '../api/client.ts';
import { useAuth } from '../auth/AuthProvider.tsx';
import type { ListedResource } from '../resources/cache.ts';
import { areaPath } from '../resources/routeIds.ts';
import { listGameAreas } from '../resources/worldApi.ts';
import { resourceName } from '../resources/resourceName.ts';

type Filter = 'active' | 'all';

interface AreaPages {
  areas: ListedResource[];
  total: number;
  loading: boolean;
  error: string | null;
  loadMore: () => void;
}

interface Loaded {
  areas: ListedResource[];
  total: number;
  loading: boolean;
  error: string | null;
}

/** Fetches page `wanted` (1-based) of the filter; page 1 replaces the rows, later pages add to them. */
function useFetchedPages(gameId: string, filter: Filter, wanted: number) {
  const { authRequest } = useAuth();
  const [loaded, setLoaded] = useState<Loaded>({ areas: [], total: 0, loading: true, error: null });
  useEffect(() => {
    const controller = new AbortController();
    const activeOnly = filter === 'active';
    listGameAreas(authRequest, gameId, { activeOnly, page: wanted - 1, signal: controller.signal })
      .then((page) => {
        setLoaded((previous) => ({
          areas: wanted === 1 ? page.items : [...previous.areas, ...page.items],
          total: page.total,
          loading: false,
          error: null,
        }));
      })
      .catch((err: unknown) => {
        if (!isAbortError(err))
          setLoaded((previous) => ({ ...previous, loading: false, error: errorMessage(err) }));
      });
    return () => controller.abort();
  }, [authRequest, gameId, filter, wanted]);
  return [loaded, setLoaded] as const;
}

/** The areas of the filter, a page at a time; a new filter or game starts again from page 0. */
function useAreaPages(gameId: string, filter: Filter): AreaPages {
  const [wanted, setWanted] = useState(1);
  const [key, setKey] = useState(`${gameId} ${filter}`);
  const [loaded, setLoaded] = useFetchedPages(gameId, filter, wanted);
  if (key !== `${gameId} ${filter}`) {
    setKey(`${gameId} ${filter}`);
    setWanted(1);
    setLoaded({ areas: [], total: 0, loading: true, error: null });
  }
  const loadMore = useCallback(() => {
    setLoaded((previous) => ({ ...previous, loading: true }));
    setWanted((pages) => pages + 1);
  }, [setLoaded]);
  return { ...loaded, loadMore };
}

function activeText(area: ListedResource): string | null {
  const active = area.activeEntity as Record<string, unknown>;
  if (!active || typeof active !== 'object') return null;
  const controller = active.controller as Record<string, unknown> | undefined;
  const who = controller
    ? `${String(controller.kind)} ${String(controller.principal ?? controller.sub ?? '')}`.trim()
    : 'no controller';
  return `${String(active.entity)} (${who})`;
}

// A listed area has counts in place of `children` (docs/resources.md,
// "Generic resource API").
function entityCount(area: ListedResource): string {
  const count = area.childCounts?.entity ?? 0;
  return `${count} ${count === 1 ? 'entity' : 'entities'}`;
}

function AreaFacts({ area }: { area: ListedResource }) {
  const active = activeText(area);
  const facts = [
    typeof area.depth === 'number' ? `depth ${area.depth}` : null,
    typeof area.time === 'number' ? `time ${formatQuantity(area.time, 'time')}` : null,
    entityCount(area),
  ].filter((fact) => fact !== null);
  return (
    <>
      <span
        className="area-facts"
        title={typeof area.time === 'number' ? exactQuantity(area.time, 'time') : undefined}
      >
        {facts.join(' · ')}
      </span>
      {active && <span className="area-active"> Active: {active}</span>}
    </>
  );
}

function AreaRows({ gameId, areas }: { gameId: string; areas: ListedResource[] }) {
  return (
    <ul className="resource-list area-rows">
      {areas.map((area) => (
        <li key={area.id}>
          <Link to={areaPath(gameId, area.id)}>{resourceName(area)}</Link> <AreaFacts area={area} />
        </li>
      ))}
    </ul>
  );
}

function FilterChoice({
  filter,
  onChange,
}: {
  filter: Filter;
  onChange: (chosen: Filter) => void;
}) {
  return (
    <fieldset className="area-filter">
      <legend>Show</legend>
      {(['active', 'all'] as const).map((choice) => (
        <label key={choice}>
          <input
            type="radio"
            name="area-filter"
            checked={filter === choice}
            onChange={() => onChange(choice)}
          />{' '}
          {choice === 'active' ? 'Active' : 'All'}
        </label>
      ))}
    </fieldset>
  );
}

function EmptyState({ filter, onAll }: { filter: Filter; onAll: () => void }) {
  if (filter === 'all') return <p>This game has no areas.</p>;
  return (
    <p>
      No active areas.{' '}
      <button type="button" className="link-button" onClick={onAll}>
        Show all areas
      </button>
    </p>
  );
}

function Paging({ pages }: { pages: AreaPages }) {
  const { areas, total, loading, loadMore } = pages;
  return (
    <p>
      Showing {areas.length} of {total}.{' '}
      {areas.length < total && (
        <button type="button" disabled={loading} onClick={loadMore}>
          Load more
        </button>
      )}
    </p>
  );
}

function Status({ filter, pages, onAll }: { filter: Filter; pages: AreaPages; onAll: () => void }) {
  const { areas, loading, error } = pages;
  if (error) return <p className="form-error">{error}</p>;
  if (areas.length > 0) return null;
  return loading ? <p>Loading areas…</p> : <EmptyState filter={filter} onAll={onAll} />;
}

function AreaBody({
  gameId,
  filter,
  pages,
  onAll,
}: {
  gameId: string;
  filter: Filter;
  pages: AreaPages;
  onAll: () => void;
}) {
  return (
    <>
      <Status filter={filter} pages={pages} onAll={onAll} />
      <AreaRows gameId={gameId} areas={pages.areas} />
      {pages.areas.length > 0 && <Paging pages={pages} />}
    </>
  );
}

/**
 * The Active/All filter (`?show=all`) and the paged rows of a game's areas. `defaultFilter` is
 * the filter until the URL says otherwise (`?show=active` or `?show=all`).
 */
export function AreaListPanel({
  gameId,
  defaultFilter = 'active',
}: {
  gameId: string;
  defaultFilter?: Filter;
}) {
  const [search, setSearch] = useSearchParams();
  const shown = search.get('show');
  const filter: Filter = shown === 'all' || shown === 'active' ? shown : defaultFilter;
  const pages = useAreaPages(gameId, filter);
  function choose(chosen: Filter) {
    setSearch({ show: chosen }, { replace: true });
  }
  return (
    <>
      <FilterChoice filter={filter} onChange={choose} />
      <AreaBody gameId={gameId} filter={filter} pages={pages} onAll={() => choose('all')} />
    </>
  );
}
