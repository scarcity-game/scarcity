import { useCallback, useState } from 'react';
import type { IntentResult } from '../api/intents.ts';
import { numberField } from '../resources/fields.ts';
import { holds, type Where } from './useFollowing.ts';

/** The user's own character sent to take stairs, which the server has yet to say it left by. */
export interface SetOut {
  id: string;
  from: string;
  stairs: string;
  /** The version of it the server answered with; null until it has. */
  settled: number | null;
}

/** Says that `id` was sent to take `stairs` in the area `from`; returns what to tell of the answer, null: refused. */
export type OnSetOut = (
  id: string,
  from: string,
  stairs: string,
) => (result: IntentResult | null) => void;

/** The last time the user's own character was sent to take stairs. */
export function useSetOut(): { setOut: SetOut | null; onSetOut: OnSetOut } {
  const [setOut, setSetOut] = useState<SetOut | null>(null);
  const onSetOut = useCallback<OnSetOut>((id, from, stairs) => {
    const sent = { id, from, stairs, settled: null };
    setSetOut(sent);
    return (result) =>
      setSetOut((now) => (now === sent ? result && { ...sent, settled: result.version } : now));
  }, []);
  return { setOut, onSetOut };
}

/** Whether it is on the stairs of the area shown: the view doesn't hold yet what became of it. */
export function onStairs(setOut: SetOut | null, { resources, areaId }: Where): setOut is SetOut {
  if (setOut === null || setOut.from !== areaId || !holds(resources, areaId, setOut.id)) {
    return false;
  }
  const version = numberField(resources.get(setOut.id), 'version') ?? 0;
  return setOut.settled === null || version < setOut.settled;
}
