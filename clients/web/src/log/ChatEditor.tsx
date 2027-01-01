// A message of one's own, being edited in its line.
import { useRef, useState } from 'react';
import type { ChatMessage } from '../chat/chatApi.ts';
import { editChat } from '../chat/chatStore.ts';
import { chatProblem, sendable } from '../chat/problems.ts';
import { ChatField } from './ChatField.tsx';
import { intoSight } from './intoSight.ts';

interface ChatEditorProps {
  /** Deleted meanwhile, maybe: the text stays in the field until the user closes it. */
  message: ChatMessage;
  /** The user is done with the field; `focused`: they were still in it. */
  onDone: (focused: boolean) => void;
}

/** For the user, who may be in the field: it is left first, so that no key is held back. */
function leave(input: HTMLInputElement, onDone: ChatEditorProps['onDone']): void {
  const focused = input.ownerDocument.activeElement === input;
  input.blur();
  onDone(focused);
}

function useEdit({ message, onDone }: ChatEditorProps) {
  const [draft, setDraft] = useState(message.text ?? '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const deleted = message.deletedAt !== undefined;
  // Asked again when the answer comes: the message may have been deleted while it was on its way.
  const gone = useRef(deleted);
  gone.current = deleted;
  function save(input: HTMLInputElement) {
    if (deleted || saving || !sendable(draft)) return;
    if (draft.trim() === message.text) return leave(input, onDone);
    function finish() {
      setSaving(false);
      if (!gone.current) leave(input, onDone);
    }
    setSaving(true);
    setError(null);
    editChat(message.id, draft).then(finish, (err: unknown) => {
      setSaving(false);
      setError(chatProblem('Not saved', err));
    });
  }
  // What is on its way can't be taken back.
  function cancel(input: HTMLInputElement) {
    if (deleted || !saving) leave(input, onDone);
  }
  const shown = { value: draft, busy: saving, locked: deleted, error: deleted ? null : error };
  return { ...shown, onChange: setDraft, onEnter: save, onEscape: cancel };
}

function DeletedNotice({ close }: { close: () => void }) {
  return (
    <span className="form-error" role="alert">
      This message was deleted: your text can't be saved.{' '}
      <button type="button" onClick={close}>
        Close
      </button>
    </span>
  );
}

export function ChatEditor(props: ChatEditorProps) {
  const edit = useEdit(props);
  return (
    // On every render, not only the first: why it wasn't saved appears under the field.
    <div className="chat-editor" ref={(element) => intoSight(element)}>
      <ChatField label="Edit message" autoFocus {...edit} />
      {props.message.deletedAt ? (
        <DeletedNotice close={() => props.onDone(false)} />
      ) : (
        <span className="chat-hint">Enter saves, Escape cancels</span>
      )}
    </div>
  );
}
