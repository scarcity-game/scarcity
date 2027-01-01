// The text field of the chat, for a new message and for editing one: the same rules for both.
import { useId, useLayoutEffect, useRef, type KeyboardEvent } from 'react';
import { holdKeys } from '../chat/keyHold.ts';
import { textProblem } from '../chat/problems.ts';

/** An IME is composing: the key is its own. Safari says so only by the code 229. */
function isComposing({ nativeEvent, keyCode }: KeyboardEvent): boolean {
  return nativeEvent.isComposing || keyCode === 229;
}

interface ChatFieldProps {
  label: string;
  placeholder?: string;
  autoFocus?: boolean;
  value: string;
  /** On its way: the text can't be changed. */
  busy: boolean;
  /** Can't be changed, though nothing is on its way. */
  locked?: boolean;
  /** Why it wasn't taken. */
  error: string | null;
  onChange: (value: string) => void;
  onEnter: (input: HTMLInputElement) => void;
  onEscape: (input: HTMLInputElement) => void;
}

function handleKey(
  event: KeyboardEvent<HTMLInputElement>,
  { onEnter, onEscape }: ChatFieldProps,
): void {
  // Handled, so that it leaves the field and closes no window.
  if (event.key === 'Escape') event.preventDefault();
  if (isComposing(event)) return;
  if (event.key === 'Escape') onEscape(event.currentTarget);
  if (event.key !== 'Enter') return;
  event.preventDefault();
  onEnter(event.currentTarget);
}

/** Holds the game's keys if the field is removed with the focus in it; closing it blurs it first. */
function useHoldKeysOnRemoval() {
  const ref = useRef<HTMLInputElement>(null);
  useLayoutEffect(() => {
    const input = ref.current!;
    return () => {
      if (input.ownerDocument.activeElement !== input) return;
      queueMicrotask(() => {
        if (!input.isConnected) holdKeys();
      });
    };
  }, []);
  return ref;
}

/** A field with why its text can't be, or wasn't, taken under it. */
export function ChatField(props: ChatFieldProps) {
  const { label, placeholder, autoFocus, value, busy, locked, error, onChange } = props;
  const ref = useHoldKeysOnRemoval();
  const problemId = useId();
  const tooLong = textProblem(value);
  return (
    <>
      <input
        ref={ref}
        type="text"
        aria-label={label}
        aria-invalid={tooLong !== null}
        aria-describedby={problemId}
        aria-busy={busy}
        placeholder={placeholder}
        autoComplete="off"
        autoFocus={autoFocus}
        value={value}
        readOnly={busy || locked}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={(event) => handleKey(event, props)}
      />
      <p id={problemId} className="form-error chat-problem" role="alert">
        {tooLong ?? error}
      </p>
    </>
  );
}
