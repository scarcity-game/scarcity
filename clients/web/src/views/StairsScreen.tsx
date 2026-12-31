import { SKIP_ANIMATION } from '../game/animation.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';

/** Over the map while the user's own character is between two areas. */
export function StairsScreen({ words }: { words: string }) {
  const [duration] = usePreference(PREFS.animationDuration);
  return (
    <div
      className="stairs-screen"
      role="status"
      data-still={duration === SKIP_ANIMATION ? 'true' : undefined}
    >
      <p>{words}</p>
    </div>
  );
}
