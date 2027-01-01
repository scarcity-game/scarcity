// One message of the room, with what its reader can do about it.
import { memo, useState } from 'react';
import type { ChatMessage } from '../chat/chatApi.ts';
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

/** What is being done to one's own message, and which control to give the focus back to. */
function useAction({ message, own }: LineProps) {
  const [action, setAction] = useState<Action | null>(null);
  const [back, setBack] = useState<Action | null>(null);
  // A deletion takes the controls and the question with it, but not the field: only the user closes that.
  const mine = own && !message.deletedAt;
  return {
    controls: mine && action === null,
    editing: own && action === 'edit',
    asking: mine && action === 'delete',
    back,
    start: setAction,
    stop(focused: boolean) {
      setBack(focused ? action : null);
      setAction(null);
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
  editing: boolean;
  onDone: (focused: boolean) => void;
  open: boolean;
  toggle: () => void;
}

/** What was said, or the field that changes it. */
function Body({ message, editing, onDone, open, toggle }: BodyProps) {
  return (
    <>
      {!editing && <span className="chat-text">{message.text}</span>}{' '}
      {/* A deleted line says so above the field too. */}
      {(!editing || message.deletedAt) && <Mark message={message} open={open} toggle={toggle} />}
      {editing && <ChatEditor message={message} onDone={onDone} />}
    </>
  );
}

export const ChatLine = memo(function ChatLine({ message, own }: LineProps) {
  const [open, setOpen] = useState(false);
  const { controls, editing, asking, back, start, stop } = useAction({ message, own });
  return (
    <li
      className="log-entry chat-line"
      data-own={own ? true : undefined}
      style={messageStyle('ooc', 'chat')}
    >
      {controls && <OwnControls focus={back} onStart={start} />}
      <Said message={message} own={own} />{' '}
      <Body
        message={message}
        editing={editing}
        onDone={stop}
        open={open}
        toggle={() => setOpen(!open)}
      />
      {asking && <DeleteQuestion id={message.id} onCancel={() => stop(true)} />}
      {open && <ChatHistory id={message.id} version={message.version} />}
    </li>
  );
});
