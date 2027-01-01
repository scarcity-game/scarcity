// A message of one's own, being edited in its line.
import { useState } from 'react';
import type { ChatMessage } from '../chat/chatApi.ts';
import { editChat } from '../chat/chatStore.ts';
import { chatProblem, sendable } from '../chat/problems.ts';
import { ChatField } from './ChatField.tsx';
import { intoSight } from './intoSight.ts';

interface ChatEditorProps {
  message: ChatMessage;
  /** The field is done with; `focused`: the user was still in it. */
  onDone: (focused: boolean) => void;
}

function useEdit({ message, onDone }: ChatEditorProps) {
  const [draft, setDraft] = useState(message.text ?? '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  function save(input: HTMLInputElement) {
    if (saving || !sendable(draft)) return;
    function done() {
      onDone(input.ownerDocument.activeElement === input);
    }
    if (draft.trim() === message.text) return done();
    setSaving(true);
    setError(null);
    editChat(message.id, draft).then(done, (err: unknown) => {
      setSaving(false);
      setError(chatProblem('Not saved', err));
    });
  }
  // What is on its way can't be taken back.
  function cancel() {
    if (!saving) onDone(true);
  }
  return { value: draft, busy: saving, error, onChange: setDraft, onEnter: save, onEscape: cancel };
}

export function ChatEditor(props: ChatEditorProps) {
  const edit = useEdit(props);
  return (
    // On every render, not only the first: why it wasn't saved appears under the field.
    <div className="chat-editor" ref={(element) => intoSight(element)}>
      <ChatField label="Edit message" autoFocus {...edit} />
      <span className="chat-hint">Enter saves, Escape cancels</span>
    </div>
  );
}
