import { useId, type ReactNode } from 'react';
import { shownKey, useKeyOf } from './bindings.ts';
import { labelOf, type Command } from './commands.ts';
import { useCommandKey } from './useCommandKey.ts';

interface CornerProps {
  /** Opens the numbers behind it. */
  onExplain?: () => void;
  /** Opens what it goes by, to change it. */
  onSettings?: () => void;
}

interface CommandButtonProps extends CornerProps {
  command: Command;
  /** What it does; null when it can't be done now: the button stays in its place, dimmed. */
  onAct: (() => void) | null;
  /** The command's own by default. */
  label?: string;
  /** What it would do now, or why it can't: a second line. */
  hint?: ReactNode;
  title?: string;
  pressed?: boolean;
  expanded?: boolean;
}

const GEAR =
  'M6.8 1h2.4l.4 2 1.6.9 1.9-.7 1.2 2.1-1.5 1.3v1.8l1.5 1.3-1.2 2.1-1.9-.7-1.6.9-.4 2H6.8l-.4-2-1.6-.9-1.9.7-1.2-2.1 1.5-1.3V6.6L1.7 5.3l1.2-2.1 1.9.7 1.6-.9zM8 5.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z';

/** The small buttons in its corner; there while it can't be done too. */
function Corner({ label, onExplain, onSettings }: CornerProps & { label: string }) {
  return (
    <span className="command-corner">
      {onExplain && (
        <button
          type="button"
          aria-label={`Odds: ${label}`}
          title="Where the odds come from"
          onClick={onExplain}
        >
          <span className="command-explain">i</span>
        </button>
      )}
      {onSettings && (
        <button
          type="button"
          aria-label={`Settings: ${label}`}
          title="What it goes by"
          onClick={onSettings}
        >
          <svg viewBox="0 0 16 16" aria-hidden="true">
            <path d={GEAR} fillRule="evenodd" />
          </svg>
        </button>
      )}
    </span>
  );
}

/** The one kind of button on the area page: a name, its key, and what it would do now. The key does the same. */
export function CommandButton({ onExplain, onSettings, ...props }: CommandButtonProps) {
  const corners = [onExplain, onSettings].filter((each) => each !== undefined).length;
  if (corners === 0) return <PlainButton {...props} />;
  return (
    <div className="command-cornered" data-corners={corners}>
      <PlainButton {...props} />
      <Corner label={props.label ?? labelOf(props.command)} {...{ onExplain, onSettings }} />
    </div>
  );
}

function PlainButton(props: Omit<CommandButtonProps, keyof CornerProps>) {
  const { command, onAct, label = labelOf(command), hint, title, pressed, expanded } = props;
  const key = useKeyOf(command);
  const hintId = useId();
  useCommandKey(command, onAct);
  return (
    <button
      type="button"
      className="command"
      aria-label={label}
      aria-describedby={hint === undefined ? undefined : hintId}
      aria-keyshortcuts={key ?? undefined}
      aria-pressed={pressed}
      aria-expanded={expanded}
      disabled={onAct === null}
      title={title}
      onClick={onAct ?? undefined}
    >
      <span className="command-name">{label}</span>
      {key !== null && <kbd aria-hidden="true">{shownKey(key)}</kbd>}
      {hint !== undefined && (
        <span id={hintId} className="command-hint">
          {hint}
        </span>
      )}
    </button>
  );
}
