import { useId } from 'react';
import { FLAME, HOLDER, NUB, WORDMARK, WORDMARK_BOX } from './marks.ts';

function Glow() {
  const id = useId();
  return (
    <>
      <radialGradient id={id}>
        <stop offset="0" className="logo-glow-stop" />
        <stop offset=".45" className="logo-glow-stop" stopOpacity=".65" />
        <stop offset="1" className="logo-glow-stop" stopOpacity="0" />
      </radialGradient>
      <circle cx="25" cy="27" r="25" fill={`url(#${id})`} />
    </>
  );
}

/** The logo. With a disc for its light, which reads at any size; a large one may have a soft glow instead. */
export function Logo({ size, glowing = false }: { size: number; glowing?: boolean }) {
  return (
    <svg className="logo" viewBox="0 0 64 64" width={size} height={size} aria-hidden="true">
      {glowing ? <Glow /> : <circle className="logo-light" cx="25" cy="27" r="17" />}
      <path className="logo-flame" d={FLAME} />
      <path className="logo-nub" d={NUB} />
      <path className="logo-holder" d={HOLDER} />
    </svg>
  );
}

/** The logo with the name beside it, for the pages outside of the game. */
export function Masthead() {
  return (
    <span className="masthead">
      <Logo size={128} glowing />
      <svg viewBox={WORDMARK_BOX} height="72" role="img" aria-label="Scarcity">
        <path className="logo-word" d={WORDMARK} />
      </svg>
    </span>
  );
}
