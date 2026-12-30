import type { LogEntry } from '../log/types.ts';
import type { Resource } from '../resources/cache.ts';
import { numberField } from '../resources/fields.ts';
import type { PlayerState, ReplayPlayer } from '../replay/player.ts';

interface Replayed {
  player: ReplayPlayer | null;
  state: PlayerState | null;
}

/** The area's children of one kind: the entities are drawn as marks, the cells give the walls their shape. */
function childrenOf(
  ids: readonly string[] | undefined,
  from: ReadonlyMap<string, Resource>,
  kind: string,
) {
  return (ids ?? [])
    .map((id) => from.get(id))
    .filter(
      (resource): resource is Resource => resource !== undefined && resource.resourceKind === kind,
    );
}

export function shownEntities(
  areaId: string,
  area: Resource | undefined,
  shown: ReadonlyMap<string, Resource>,
) {
  return childrenOf(shown.get(areaId)?.children ?? area?.children, shown, 'entity');
}

// In a replay, the target of the effect entry the replay stands on is being acted upon, by that effect's type.
function replayActedUpon({ player, state }: Replayed): ReadonlyMap<string, string> | undefined {
  const entry = player === null || state === null ? undefined : player.replay.entries[state.index];
  return entry?.kind === 'effect' ? effectTargets(entry) : undefined;
}

function effectTargets(entry: LogEntry): ReadonlyMap<string, string> | undefined {
  const ids = (entry.actedUpon ?? []).map((acted) => acted.resource);
  if (entry.resource !== null) ids.push(entry.resource);
  const type = entry.loggedEffect?.type ?? '';
  return ids.length > 0 ? new Map(ids.map((id) => [id, type])) : undefined;
}

/**
 * The area's cells by id. They never move, so a replay that holds none (its log has no snapshot of
 * them) falls back to the live ones.
 */
function cellsOf(
  area: Resource | undefined,
  view: ReadonlyMap<string, Resource>,
  live: ReadonlyMap<string, Resource>,
): ReadonlyMap<string, Resource> {
  const found = childrenOf(area?.children, view, 'cell');
  const cells =
    found.length > 0 ? found : childrenOf(live.get(area?.id ?? '')?.children, live, 'cell');
  return new Map(cells.map((cell) => [cell.id, cell]));
}

/** The area as it is, or as the replay has it: what the panels and the readout show. The map plays each advance on top. */
export interface AreaScene {
  areaId: string;
  view: ReadonlyMap<string, Resource>;
  area: Resource | undefined;
  /** Not a replay: what the server says of now holds. */
  live: boolean;
  now: number | undefined;
  /** What the replay's entry acts upon, each entity to the effect's type. */
  actedUpon: ReadonlyMap<string, string> | undefined;
  cells: ReadonlyMap<string, Resource>;
}

export function areaScene(
  areaId: string,
  resources: ReadonlyMap<string, Resource>,
  replay: Replayed,
): AreaScene {
  const view = replay.state ? replay.state.resources : resources;
  const area = view.get(areaId);
  return {
    areaId,
    view,
    area,
    live: replay.state === null,
    now: replay.state?.gameTime ?? numberField(area, 'time'),
    actedUpon: replayActedUpon(replay),
    cells: cellsOf(area, view, resources),
  };
}
