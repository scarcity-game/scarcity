import { releaseKeys, useKeysHeld } from '../chat/keyHold.ts';

/** Says why the keys do nothing. */
export function KeysHeldNotice() {
  if (!useKeysHeld()) return null;
  return (
    <div className="keys-held" role="alert">
      The chat field closed while you were typing in it. Keys are off until you click or press
      Escape.{' '}
      <button type="button" onClick={releaseKeys}>
        Close
      </button>
    </div>
  );
}
