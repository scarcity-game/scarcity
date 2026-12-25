import { dismissNewBuild, useNewBuild } from './newBuild.ts';

/** Says that a newer client is live. It never reloads by itself: that could interrupt a turn. */
export function NewBuildNotice() {
  if (!useNewBuild()) return null;
  return (
    <div className="new-build" role="status">
      <span>A new version is out.</span>
      <button type="button" onClick={() => window.location.reload()}>
        Reload
      </button>
      <button type="button" onClick={dismissNewBuild}>
        Dismiss
      </button>
    </div>
  );
}

/** The git sha this client was built from, short; the whole of it on hover. */
export function RunningVersion() {
  return (
    <span className="running-version" title={`Client version ${__SCARCITY_VERSION__}`}>
      {__SCARCITY_VERSION__.slice(0, 7)}
    </span>
  );
}
