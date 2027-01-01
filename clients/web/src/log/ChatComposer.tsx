import { useId, type KeyboardEvent } from 'react';
import { sendChat, setChatDraft, type ChatState } from '../chat/chatStore.ts';
import { textProblem } from '../chat/problems.ts';

/** An IME is composing: the key is its own. Safari says so only by the code 229. */
function isComposing({ nativeEvent, keyCode }: KeyboardEvent): boolean {
  return nativeEvent.isComposing || keyCode === 229;
}

function onKeyDown(event: KeyboardEvent<HTMLInputElement>): void {
  // Handled, so that it leaves the field and closes no window.
  if (event.key === 'Escape') event.preventDefault();
  if (isComposing(event)) return;
  if (event.key === 'Escape') event.currentTarget.blur();
  if (event.key !== 'Enter') return;
  event.preventDefault();
  void sendChat();
}

/** The field under the messages. Enter sends; what wasn't sent stays, with why beside it. */
export function ChatComposer({ chat }: { chat: ChatState }) {
  const { draft, sending, sendError } = chat;
  const problemId = useId();
  const tooLong = textProblem(draft);
  return (
    <div className="chat-composer">
      <input
        type="text"
        aria-label="Chat message"
        aria-invalid={tooLong !== null}
        aria-describedby={problemId}
        aria-busy={sending}
        placeholder="Say something, Enter sends"
        autoComplete="off"
        value={draft}
        readOnly={sending}
        onChange={(event) => setChatDraft(event.target.value)}
        onKeyDown={onKeyDown}
      />
      <p id={problemId} className="form-error chat-problem" role="alert">
        {tooLong ?? sendError}
      </p>
    </div>
  );
}
