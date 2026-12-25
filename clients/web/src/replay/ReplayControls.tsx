import type { ReplayPlayer, PlayerState } from './player.ts';
import { SPEEDS } from './player.ts';
import { exactLogTime, formatLogTime } from '../log/format.ts';

export function ReplayControls({
  player,
  state,
  onExit,
}: {
  player: ReplayPlayer;
  state: PlayerState;
  onExit: () => void;
}) {
  return (
    <section className="replay-controls" aria-label="Replay controls">
      <p className="replay-banner" role="status" title={exactLogTime(state.gameTime)}>
        REPLAY, game time {formatLogTime(state.gameTime)}, entry {state.seq}
      </p>
      <StepButtons player={player} state={state} />
      <SpeedButtons player={player} current={state.speed} />
      <Scrubber player={player} state={state} />
      <button type="button" className="replay-exit" onClick={onExit}>
        Back to live
      </button>
    </section>
  );
}

function Scrubber({ player, state }: { player: ReplayPlayer; state: PlayerState }) {
  return (
    <label className="replay-scrubber">
      Game time{' '}
      <input
        type="range"
        aria-label="Game time"
        min={state.startTime}
        max={state.endTime}
        step="any"
        value={state.gameTime}
        onChange={(event) => player.seekTime(Number(event.target.value))}
      />
    </label>
  );
}

function StepButtons({ player, state }: { player: ReplayPlayer; state: PlayerState }) {
  return (
    <div className="replay-buttons">
      <BackButtons player={player} state={state} />
      <StepButton onClick={() => (state.playing ? player.pause() : player.play())}>
        {state.playing ? 'Pause' : 'Play'}
      </StepButton>
      <ForwardButtons player={player} state={state} />
    </div>
  );
}

function BackButtons({ player, state }: { player: ReplayPlayer; state: PlayerState }) {
  return (
    <>
      <StepButton
        label="Previous action"
        disabled={!state.hasPrevRoot}
        onClick={() => player.jumpRoot('prev')}
      >
        ⏮ Action
      </StepButton>
      <StepButton
        label="Previous entry"
        disabled={state.index < 0}
        onClick={() => player.stepEntry(-1)}
      >
        ◀ Entry
      </StepButton>
    </>
  );
}

function ForwardButtons({ player, state }: { player: ReplayPlayer; state: PlayerState }) {
  return (
    <>
      <StepButton label="Next entry" disabled={state.atEnd} onClick={() => player.stepEntry(1)}>
        Entry ▶
      </StepButton>
      <StepButton
        label="Next action"
        disabled={!state.hasNextRoot}
        onClick={() => player.jumpRoot('next')}
      >
        Action ⏭
      </StepButton>
    </>
  );
}

function StepButton({
  label,
  disabled,
  onClick,
  children,
}: {
  label?: string;
  disabled?: boolean;
  onClick: () => void;
  children: string;
}) {
  return (
    <button type="button" aria-label={label} disabled={disabled} onClick={onClick}>
      {children}
    </button>
  );
}

function SpeedButtons({
  player,
  current,
}: {
  player: ReplayPlayer;
  current: PlayerState['speed'];
}) {
  return (
    <div className="replay-speed" role="group" aria-label="Speed">
      {SPEEDS.map((speed) => (
        <button
          type="button"
          key={speed}
          aria-pressed={current === speed}
          onClick={() => player.setSpeed(speed)}
        >
          {speed}×
        </button>
      ))}
    </div>
  );
}
