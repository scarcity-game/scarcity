import { useEffect } from 'react';
import { SKIP_ANIMATION } from '../game/animation.ts';
import { PREFS } from '../prefs/catalogue.ts';
import { usePreference } from '../prefs/store.ts';
import { stairsArtShown } from './stairsArt.ts';

/** Over the map while the user's own character is between two areas. */
export function StairsScreen({ words, art }: { words: string; art: string }) {
  const [duration] = usePreference(PREFS.animationDuration);
  // the next crossing takes another scene than the one last on the screen
  useEffect(() => stairsArtShown(art), [art]);
  return (
    <div
      className="stairs-screen"
      role="status"
      data-still={duration === SKIP_ANIMATION ? 'true' : undefined}
    >
      <img key={art} src={art} alt="" decoding="sync" />
      <p>{words}</p>
    </div>
  );
}
