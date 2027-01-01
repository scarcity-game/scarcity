import { useEffect } from 'react';
import { loadChat, useChat, type ChatState } from '../chat/chatStore.ts';
import { markSeen } from '../chat/seen.ts';
import { ChatComposer } from './ChatComposer.tsx';
import { ChatLine } from './ChatLine.tsx';
import { useStickToBottom } from './useStickToBottom.ts';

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
    return text && <p className="log-empty">{text}</p>;
  }
  return (
    <ul className="log-rows">
      {messages.map((message) => (
        <ChatLine key={message.id} message={message} own={message.username === username} />
      ))}
    </ul>
  );
}

/** What is shown is seen. */
function useMarkSeen({ userId, gameId, messages }: ChatState): void {
  const newest = messages.at(-1)?.id;
  useEffect(() => {
    if (userId !== null && gameId !== null && newest !== undefined) {
      markSeen({ userId, gameId }, newest);
    }
  }, [userId, gameId, newest]);
}

/** The OOC tab: the game's chat room (docs/chat.md), the newest at the bottom, and the field to say something in. */
export function ChatTab() {
  const chat = useChat();
  useMarkSeen(chat);
  const { ref, onScroll } = useStickToBottom();
  return (
    <>
      {chat.loadError && <LoadProblem error={chat.loadError} />}
      <div className="log-scroll chat-scroll" ref={ref} onScroll={onScroll}>
        <ChatLines chat={chat} />
      </div>
      <ChatComposer chat={chat} />
    </>
  );
}
