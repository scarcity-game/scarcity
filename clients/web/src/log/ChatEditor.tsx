// A message of one's own, being edited in its line.
import type { ChatMessage } from '../chat/chatApi.ts';
import { saveEdit, setEditDraft, type ChatEdit } from '../chat/chatStore.ts';
import { sendable } from '../chat/problems.ts';
import { ChatField } from './ChatField.tsx';
import { intoSight } from './intoSight.ts';

interface ChatEditorProps {
  /** Deleted meanwhile, maybe: the text stays in the field until the user closes it. */
  message: ChatMessage;
  edit: ChatEdit;
  /** The user has just asked for the field, so it takes the focus. */
  autoFocus: boolean;
  /** The user is done with the field; `focused`: they were still in it. */
  onDone: (focused: boolean) => void;
}

/** For the user, who may be in the field: it is left first, so that no key is held back. */
function leave(input: HTMLInputElement, onDone: ChatEditorProps['onDone']): void {
  const focused = input.ownerDocument.activeElement === input;
  input.blur();
  onDone(focused);
}

function useEdit({ message, edit, onDone }: ChatEditorProps) {
  const { draft, saving, error } = edit;
  const deleted = message.deletedAt !== undefined;
  function save(input: HTMLInputElement) {
    if (deleted || saving || !sendable(draft)) return;
    if (draft.trim() === message.text) return leave(input, onDone);
    void saveEdit(message.id).then((done) => done && leave(input, onDone));
  }
  // What is on its way can't be taken back.
  function cancel(input: HTMLInputElement) {
    if (deleted || !saving) leave(input, onDone);
  }
  const shown = { value: draft, busy: saving, locked: deleted, error: deleted ? null : error };
  function change(value: string) {
    setEditDraft(message.id, value);
  }
  return { ...shown, onChange: change, onEnter: save, onEscape: cancel };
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
  const field = useEdit(props);
  return (
    // On every render, not only the first: why it wasn't saved appears under the field.
    <div className="chat-editor" ref={(element) => intoSight(element)}>
      <ChatField label="Edit message" autoFocus={props.autoFocus} {...field} />
      {props.message.deletedAt ? (
        <DeletedNotice close={() => props.onDone(false)} />
      ) : (
        <span className="chat-hint">Enter saves, Escape cancels</span>
      )}
    </div>
  );
}
