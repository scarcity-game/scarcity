// The question before a message of one's own is deleted.
import { useState } from 'react';
import { removeChat } from '../chat/chatStore.ts';
import { chatProblem } from '../chat/problems.ts';

interface DeleteQuestionProps {
  id: number;
  onCancel: () => void;
}

export function DeleteQuestion({ id, onCancel }: DeleteQuestionProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  function confirm() {
    setBusy(true);
    setError(null);
    removeChat(id).catch((err: unknown) => {
      setBusy(false);
      setError(chatProblem('Not deleted', err));
    });
  }
  return (
    <span className="chat-confirm" role="group" aria-label="Delete this message">
      Delete this message? Its text stays readable in the message's history, for everyone who enters
      this game.{' '}
      <button type="button" className="danger" disabled={busy} onClick={confirm}>
        {busy ? 'Deleting…' : 'Delete'}
      </button>{' '}
      {/* Focused so that it is scrolled into sight, and so that Enter does no harm. */}
      <button type="button" autoFocus disabled={busy} onClick={onCancel}>
        Cancel
      </button>
      {error && (
        <span className="form-error" role="alert">
          {error}
        </span>
      )}
    </span>
  );
}
