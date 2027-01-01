// What the chat window holds: the room of the page's game (docs/chat.md), the newest at the bottom,
// and the field to say something in.
import { useEffect, useState, type MutableRefObject } from 'react';
import { useStickToBottom } from '../useStickToBottom.ts';
import { ChatComposer } from './ChatComposer.tsx';
import { ChatLine } from './ChatLine.tsx';
import { loadChat, useChat, type ChatState } from './chatStore.ts';
import { markSeen } from './seen.ts';

function LoadProblem({ error }: { error: string }) {
  return (
    <p className="form-error chat-load-error" role="alert">
      Chat could not be loaded. {error}{' '}
      <button type="button" onClick={() => void loadChat()}>
        Try again
      </button>
    </p>
  );
}

const EMPTY_TEXT = {
  idle: 'Waiting for the live connection…',
  loading: 'Loading chat…',
  loaded: 'Nobody has said anything in this game yet.',
  failed: null,
};

function ChatLines({ chat }: { chat: ChatState }) {
  const { messages, username, status } = chat;
  if (messages.length === 0) {
    const text = EMPTY_TEXT[status];
    return text && <p className="chat-empty">{text}</p>;
  }
  return (
    <ul className="chat-rows">
      {messages.map((message) => (
        <ChatLine key={message.id} message={message} own={message.speaker === username} />
      ))}
    </ul>
  );
}

/** The newest line is seen only while it is in sight: not while the user reads further up. */
function useChatScroll({ userId, gameId, messages }: ChatState) {
  const newest = messages.at(-1)?.id;
  return useStickToBottom(() => {
    if (userId !== null && gameId !== null && newest !== undefined) {
      markSeen({ userId, gameId }, newest);
    }
  });
}

/** True on the first mount after the window was opened: not when it moves to or from a popup. */
function useFocusOnce(wanted: MutableRefObject<boolean>): boolean {
  const [focus] = useState(() => wanted.current);
  useEffect(() => {
    wanted.current = false;
  }, [wanted]);
  return focus;
}

export function ChatPanel({ focusWanted }: { focusWanted: MutableRefObject<boolean> }) {
  const chat = useChat();
  const { ref, onScroll } = useChatScroll(chat);
  const autoFocus = useFocusOnce(focusWanted);
  return (
    <div className="chat-panel">
      {chat.loadError && <LoadProblem error={chat.loadError} />}
      <div className="chat-scroll" ref={ref} onScroll={onScroll}>
        <ChatLines chat={chat} />
      </div>
      <ChatComposer chat={chat} autoFocus={autoFocus} />
    </div>
  );
}
