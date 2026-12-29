import { useEffect, useState } from 'react';
import { formatQuantity } from '../../format/units.ts';
import type { Resource } from '../../resources/cache.ts';
import { numberField } from '../../resources/fields.ts';
import { ActionError } from './ActionError.tsx';
import { useActionKey } from './useActionKey.ts';
import { useActionPost } from './useActionPost.ts';

const REST_KEY = 'r';
const FULL_KEY = 'f';

/** The choice of how long to rest, in game seconds; the server takes at most the last. */
const DURATIONS = [1, 5, 15, 60] as const;
const DEFAULT_DURATION = 5;

/** The longest one rest may take (`docs/action-types.md`, `rest`): resting to full is as many of them as it takes. */
const LONGEST = 60;

/** Game seconds by which a rest may seem to end early. */
const ROUNDING = 1e-6;

function isWhole(entity: Resource): boolean {
  const [hp, maxHp] = [numberField(entity, 'hp'), numberField(entity, 'maxHp')];
  return hp === undefined || maxHp === undefined || hp >= maxHp;
}

interface Props {
  entity: Resource;
  myTurn: boolean;
  /** The turns are taken: it walks. */
  held: boolean;
  /** The area's game time. */
  now: number | undefined;
}

/** Resting, once or, `full`, again and again until it is whole or something cuts a rest short. */
function useRest({ entity, myTurn, held, now }: Props) {
  const action = useActionPost(entity, myTurn && !held);
  const [full, setFull] = useState(false);
  const { ready, post, error } = action;
  const next = full && ready && now !== undefined;
  useEffect(() => {
    if (!next) return;
    const until = now + LONGEST - ROUNDING;
    post({ type: 'rest', params: { duration: LONGEST, untilWhole: true } }, (result) => {
      if (result === null || result.time < until) setFull(false);
    });
  }, [next, now, post]);
  function rest(duration: number) {
    if (ready && !full) post({ type: 'rest', params: { duration } });
  }
  function toggle() {
    if (full) setFull(false);
    else if (ready && !isWhole(entity)) setFull(true);
  }
  return { usable: ready && !full, full, error, rest, toggle };
}

/**
 * The action bar's `rest`: for a while, or to full. A noise, a blow or a mob that comes into sight ends either, by the
 * server's rule.
 */
export function RestAction(props: Props) {
  const { entity } = props;
  const [duration, setDuration] = useState<number>(DEFAULT_DURATION);
  const { usable, full, error, rest, toggle } = useRest(props);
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
      <ActionError entity={entity} error={error} />
    </div>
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
