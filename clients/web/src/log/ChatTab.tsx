import { memo, useEffect, useState } from 'react';
import { errorMessage } from '../api/client.ts';
import type { ChatMessage } from '../chat/chatApi.ts';
import { loadChat, removeChat, useChat, type ChatState } from '../chat/chatStore.ts';
import { markSeen } from '../chat/seen.ts';
import { messageStyle } from '../prefs/messages.ts';
import { ChatComposer } from './ChatComposer.tsx';
import { useStickToBottom } from './useStickToBottom.ts';

interface Deletion {
  asking: boolean;
  busy: boolean;
  error: string | null;
  ask: () => void;
  cancel: () => void;
  confirm: () => void;
}

function useDelete(id: number): Deletion {
  const [asking, setAsking] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  function confirm() {
    setBusy(true);
    setError(null);
    removeChat(id).catch((err: unknown) => {
      setBusy(false);
      setError(errorMessage(err));
    });
  }
  function cancel() {
    setAsking(false);
    setError(null);
  }
  return { asking, busy, error, ask: () => setAsking(true), cancel, confirm };
}

function DeleteQuestion({ busy, error, cancel, confirm }: Deletion) {
  return (
    <span className="chat-confirm" role="group" aria-label="Delete this message">
      Delete this message?{' '}
      <button type="button" className="danger" disabled={busy} onClick={confirm}>
        {busy ? 'Deleting…' : 'Delete'}
      </button>{' '}
      {/* Focused so that it is scrolled into sight, and so that Enter does no harm. */}
      <button type="button" autoFocus disabled={busy} onClick={cancel}>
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

/** The button on a line, and the question before it does anything. */
function DeleteControl({ message }: { message: ChatMessage }) {
  const deletion = useDelete(message.id);
  if (deletion.asking) return <DeleteQuestion {...deletion} />;
  return (
    <button
      type="button"
      className="chat-delete"
      aria-label={`Delete message from ${message.username}`}
      title="Delete this message"
      onClick={deletion.ask}
    >
      ✕
    </button>
  );
}

interface LineProps {
  message: ChatMessage;
  own: boolean;
  mayDelete: boolean;
}

const ChatLine = memo(function ChatLine({ message, own, mayDelete }: LineProps) {
  const sent = new Date(message.sentAt);
  return (
    <li
      className="log-entry chat-line"
      data-own={own || undefined}
      style={messageStyle('ooc', 'chat')}
    >
      <time className="log-time" dateTime={message.sentAt} title={sent.toLocaleString()}>
        {sent.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: false })}
      </time>{' '}
      <span className="chat-user">{own ? `${message.username} (you)` : message.username}</span>{' '}
      <span className="chat-text">{message.text}</span>
      {mayDelete && <DeleteControl message={message} />}
    </li>
  );
});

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
  loaded: 'No chat messages yet.',
  failed: null,
};

function ChatLines({ chat }: { chat: ChatState }) {
  const { messages, username, mayDelete, status } = chat;
  if (messages.length === 0) {
    const text = EMPTY_TEXT[status];
    return text && <p className="log-empty">{text}</p>;
  }
  return (
    <ul className="log-rows">
      {messages.map((message) => (
        <ChatLine
          key={message.id}
          message={message}
          own={message.username === username}
          mayDelete={mayDelete}
        />
      ))}
    </ul>
  );
}

/** What is shown is seen. */
function useMarkSeen({ userId, messages }: ChatState): void {
  const newest = messages.at(-1)?.id;
  useEffect(() => {
    if (userId !== null && newest !== undefined) markSeen(userId, newest);
  }, [userId, newest]);
}

/** The OOC tab: the chat room (docs/chat.md), the newest at the bottom, and the field to say something in. */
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
