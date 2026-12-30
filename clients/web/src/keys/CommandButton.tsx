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
  /** Opens the numbers behind it: a button of its own in the corner, there while it can't be done too. */
  onExplain?: () => void;
  pressed?: boolean;
  expanded?: boolean;
}

function ExplainButton({ label, onExplain }: { label: string; onExplain: () => void }) {
  return (
    <button
      type="button"
      className="command-explain"
      aria-label={`Odds: ${label}`}
      title="Where the odds come from"
      onClick={onExplain}
    >
      i
    </button>
  );
}

/** The one kind of button on the area page: a name, its key, and what it would do now. The key does the same. */
export function CommandButton({ onExplain, ...props }: CommandButtonProps) {
  if (!onExplain) return <PlainButton {...props} />;
  return (
    <div className="command-explained">
      <PlainButton {...props} />
      <ExplainButton label={props.label ?? labelOf(props.command)} onExplain={onExplain} />
    </div>
  );
}

function PlainButton(props: Omit<CommandButtonProps, 'onExplain'>) {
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
