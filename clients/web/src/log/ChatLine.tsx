// One message of the room, with what its reader can do about it.
import { memo, useState } from 'react';
import type { ChatMessage } from '../chat/chatApi.ts';
import { closeEdit, startEdit, useChatEdit } from '../chat/chatStore.ts';
import { messageStyle } from '../prefs/messages.ts';
import { DeleteQuestion } from './ChatDelete.tsx';
import { ChatEditor } from './ChatEditor.tsx';
import { ChatHistory } from './ChatHistory.tsx';
import { ChatTime } from './ChatTime.tsx';

type Action = 'edit' | 'delete';

interface LineProps {
  message: ChatMessage;
  own: boolean;
}

/** The edit of one's own message: it is the chat's, and outlasts this line. */
function useEditing({ message, own }: LineProps) {
  const edit = useChatEdit(message.id);
  // Only a field just asked for takes the focus: one found open again leaves the keys to the game.
  const [asked, setAsked] = useState(false);
  return {
    edit: own ? edit : undefined,
    asked,
    start() {
      setAsked(true);
      startEdit(message.id, message.text ?? '');
    },
    stop() {
      setAsked(false);
      closeEdit(message.id);
    },
  };
}

/** What is being done to one's own message, and which control to give the focus back to. */
function useAction(props: LineProps) {
  const editing = useEditing(props);
  const [asking, setAsking] = useState(false);
  const [back, setBack] = useState<Action | null>(null);
  // A deletion takes the controls and the question with it, but not the field: only the user closes that.
  const mine = props.own && !props.message.deletedAt;
  return {
    controls: mine && !asking && !editing.edit,
    edit: editing.edit,
    autoFocus: editing.asked,
    asking: mine && asking,
    back,
    start(action: Action) {
      if (action === 'edit') editing.start();
      else setAsking(true);
    },
    stopEditing(focused: boolean) {
      editing.stop();
      setBack(focused ? 'edit' : null);
    },
    stopAsking() {
      setAsking(false);
      setBack('delete');
    },
  };
}

interface ControlsProps {
  focus: Action | null;
  onStart: (action: Action) => void;
}

function OwnControls({ focus, onStart }: ControlsProps) {
  return (
    <span className="chat-actions">
      <button type="button" autoFocus={focus === 'edit'} onClick={() => onStart('edit')}>
        Edit
      </button>
      <button type="button" autoFocus={focus === 'delete'} onClick={() => onStart('delete')}>
        Delete
      </button>
    </span>
  );
}

/** `edited` or `message deleted`: says so, and opens the history. */
function Mark({ message, open, toggle }: { message: ChatMessage; open: boolean; toggle(): void }) {
  if (!message.editedAt && !message.deletedAt) return null;
  return (
    <button
      type="button"
      className="chat-mark"
      data-deleted={message.deletedAt ? true : undefined}
      aria-expanded={open}
      title={open ? 'Hide its history' : 'Show its history'}
      onClick={toggle}
    >
      {message.deletedAt ? 'message deleted' : 'edited'}
    </button>
  );
}

/** When and who. */
function Said({ message, own }: LineProps) {
  return (
    <>
      <ChatTime at={message.sentAt} />{' '}
      <span className="chat-user">{own ? `${message.username} (you)` : message.username}</span>
    </>
  );
}

interface BodyProps {
  message: ChatMessage;
  action: ReturnType<typeof useAction>;
  open: boolean;
  toggle: () => void;
}

/** What was said, or the field that changes it. */
function Body({ message, action, open, toggle }: BodyProps) {
  const { edit, autoFocus, stopEditing } = action;
  return (
    <>
      {!edit && <span className="chat-text">{message.text}</span>}{' '}
      {/* A deleted line says so above the field too. */}
      {(!edit || message.deletedAt) && <Mark message={message} open={open} toggle={toggle} />}
      {edit && <ChatEditor {...{ message, edit, autoFocus }} onDone={stopEditing} />}
    </>
  );
}

export const ChatLine = memo(function ChatLine({ message, own }: LineProps) {
  const [open, setOpen] = useState(false);
  const action = useAction({ message, own });
  return (
    <li
      className="log-entry chat-line"
      data-own={own ? true : undefined}
      style={messageStyle('ooc', 'chat')}
    >
      {action.controls && <OwnControls focus={action.back} onStart={action.start} />}
      <Said message={message} own={own} />{' '}
      <Body message={message} action={action} open={open} toggle={() => setOpen(!open)} />
      {action.asking && <DeleteQuestion id={message.id} onCancel={action.stopAsking} />}
      {open && <ChatHistory id={message.id} version={message.version} />}
    </li>
  );
});
