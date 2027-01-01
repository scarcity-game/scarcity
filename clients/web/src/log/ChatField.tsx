// The text field of the chat, for a new message and for editing one: the same rules for both.
import { useId, type KeyboardEvent } from 'react';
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

/** A field with why its text can't be, or wasn't, taken under it. */
export function ChatField(props: ChatFieldProps) {
  const { label, placeholder, autoFocus, value, busy, error, onChange } = props;
  const problemId = useId();
  const tooLong = textProblem(value);
  return (
    <>
      <input
        type="text"
        aria-label={label}
        aria-invalid={tooLong !== null}
        aria-describedby={problemId}
        aria-busy={busy}
        placeholder={placeholder}
        autoComplete="off"
        autoFocus={autoFocus}
        value={value}
        readOnly={busy}
        onChange={(event) => onChange(event.target.value)}
        onKeyDown={(event) => handleKey(event, props)}
      />
      <p id={problemId} className="form-error chat-problem" role="alert">
        {tooLong ?? error}
      </p>
    </>
  );
}
