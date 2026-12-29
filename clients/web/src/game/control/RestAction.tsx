import { useCallback, useEffect, useState } from 'react';
import { postRest, type RestResult } from '../../api/rest.ts';
import { formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { useClearAfter } from '../useWait.ts';
import { ActionError } from './ActionError.tsx';
import { useActionKey } from './useActionKey.ts';
import { useActionPost, type ActionPost } from './useActionPost.ts';
import { whyRestOver } from './whyOver.ts';

const REST_KEY = 'r';
const FULL_KEY = 'f';

/** The choice of how long to rest, in game seconds; the server takes at most the last. */
const DURATIONS = [1, 5, 15, 60] as const;
const DEFAULT_DURATION = 5;

function isWhole(entity: Resource): boolean {
  const [hp, maxHp] = [numberField(entity, 'hp'), numberField(entity, 'maxHp')];
  return hp === undefined || maxHp === undefined || hp >= maxHp;
}

interface Props {
  entity: Resource;
  myTurn: boolean;
  /** The turns are taken: it walks. */
  held: boolean;
  view: ReadonlyMap<string, Resource>;
}

/** Whether it rests to full, and the answer that ended the last time, for a while. */
interface Resting {
  full: boolean;
  over: RestResult | null;
}

/** What `answer` makes of `was`: null for a refusal, which is shown as the action's own error. */
function restedOn(was: Resting, answer: RestResult | null): Resting {
  return !was.full || answer?.more ? was : { full: false, over: answer };
}

/** Resting to full: asked for again for as long as the server says that there is more. */
function useRestToFull({ ready, send }: ActionPost) {
  const [{ full, over }, setResting] = useState<Resting>({ full: false, over: null });
  const next = full && ready;
  useEffect(() => {
    if (next) send(postRest, (answer) => setResting((was) => restedOn(was, answer)));
  }, [next, send]);
  const forget = useCallback(() => setResting((was) => ({ ...was, over: null })), []);
  useClearAfter(over?.ended ?? null, forget);
  return { full, over, setFull: (on: boolean) => setResting({ full: on, over: null }) };
}

/** Resting, for a while or to full. */
function useRest({ entity, myTurn, held, view }: Props) {
  const action = useActionPost(entity, myTurn && !held);
  const { ready, post, error } = action;
  const { full, over, setFull } = useRestToFull(action);
  function rest(duration: number) {
    if (ready && !full) post({ type: 'rest', params: { duration } });
  }
  function toggle() {
    if (full) setFull(false);
    else if (ready && !isWhole(entity)) setFull(true);
  }
  const stopped = over && whyRestOver(over, view);
  return { usable: ready && !full, full, stopped, error, rest, toggle };
}

/**
 * The action bar's `rest`: for a while, or to full. A noise, a blow or a mob that comes into sight ends either, by the
 * server's rule.
 */
export function RestAction(props: Props) {
  const { entity } = props;
  const [duration, setDuration] = useState<number>(DEFAULT_DURATION);
  const { usable, full, stopped, error, rest, toggle } = useRest(props);
  useActionKey(REST_KEY, () => rest(duration));
  useActionKey(FULL_KEY, toggle);
  return (
    <div className="wait-control" role="group" aria-label="Rest">
      <KeyButton
        letter={REST_KEY}
        disabled={!usable}
        title="Until something happens: a noise, a blow, or a mob that comes into sight"
        onClick={() => rest(duration)}
      >
        Rest
      </KeyButton>
      <DurationSelect duration={duration} onChange={setDuration} />
      <KeyButton
        letter={FULL_KEY}
        disabled={!full && (!usable || isWhole(entity))}
        title="Until all hp is back, or something happens"
        onClick={toggle}
      >
        {full ? 'Stop resting' : 'Rest to full'}
      </KeyButton>
      <StoppedHint why={stopped} />
      <ActionError entity={entity} error={error} />
    </div>
  );
}

function StoppedHint({ why }: { why: string | null }) {
  if (why === null) return null;
  return (
    <span className="rest-hint" role="status">
      Stopped: {why}
    </span>
  );
}

function KeyButton(props: {
  letter: string;
  disabled: boolean;
  title: string;
  onClick: () => void;
  children: string;
}) {
  const { letter, children, ...button } = props;
  return (
    <button type="button" aria-keyshortcuts={letter} {...button}>
      {children} <kbd aria-hidden="true">{letter.toUpperCase()}</kbd>
    </button>
  );
}

function DurationSelect(props: { duration: number; onChange: (duration: number) => void }) {
  return (
    <label>
      for{' '}
      <select
        value={props.duration}
        onChange={(event) => props.onChange(Number(event.target.value))}
      >
        {DURATIONS.map((seconds) => (
          <option key={seconds} value={seconds}>
            {formatQuantity(seconds, 'time')}
          </option>
        ))}
      </select>
    </label>
  );
}
