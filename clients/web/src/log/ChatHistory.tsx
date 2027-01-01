// Every text a message has had, for any reader (docs/chat.md, "History").
import { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthProvider.tsx';
import { fetchChatHistory, type ChatHistory as History } from '../chat/chatApi.ts';
import { chatProblem } from '../chat/problems.ts';
import { ChatTime } from './ChatTime.tsx';
import { intoSight } from './intoSight.ts';

interface Loaded {
  history?: History;
  error?: string;
}

/** Asked for when opened, again when the message's `version` changes, and again on `retry`. */
function useHistory(id: number, version: number) {
  const { authRequest } = useAuth();
  const [loaded, setLoaded] = useState<Loaded>({});
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let current = true;
    fetchChatHistory(authRequest, id).then(
      (history) => current && setLoaded({ history }),
      (err: unknown) => current && setLoaded({ error: chatProblem('History not loaded', err) }),
    );
    return () => {
      current = false;
    };
  }, [authRequest, id, version, attempt]);
  function retry() {
    setLoaded({});
    setAttempt((count) => count + 1);
  }
  return { ...loaded, retry };
}

function Texts({ history }: { history: History }) {
  return (
    <ol className="chat-history" aria-label="History of this message" ref={intoSight}>
      {history.texts.map(({ text, writtenAt }) => (
        <li key={writtenAt}>
          <ChatTime at={writtenAt} /> <span className="chat-text">{text}</span>
        </li>
      ))}
      {history.deletedAt && (
        <li className="chat-hint">
          <ChatTime at={history.deletedAt} /> deleted
        </li>
      )}
    </ol>
  );
}

export function ChatHistory({ id, version }: { id: number; version: number }) {
  const { history, error, retry } = useHistory(id, version);
  if (error) {
    return (
      <div className="chat-history form-error" role="alert">
        {error}{' '}
        <button type="button" onClick={retry}>
          Try again
        </button>
      </div>
    );
  }
  if (!history) return <div className="chat-history chat-hint">Loading history…</div>;
  return <Texts history={history} />;
}
