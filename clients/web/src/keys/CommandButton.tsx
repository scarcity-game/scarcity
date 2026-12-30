import { useId, type ReactNode } from 'react';
import { shownKey, useKeyOf } from './bindings.ts';
import { labelOf, type Command } from './commands.ts';
import { useCommandKey } from './useCommandKey.ts';

interface CommandButtonProps {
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

/** The one kind of button on the area page: a name, its key, and what it would do now. The key does the same. */
export function CommandButton(props: CommandButtonProps) {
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
